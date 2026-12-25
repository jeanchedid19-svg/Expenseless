package com.expenseless.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import com.expenseless.app.domain.BankNotificationParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class NotificationAppItem(
    val packageName: String,
    val label: String,
    val isInstalled: Boolean,
    val isSelected: Boolean,
    val isGoogleWallet: Boolean,
    val isSuggestedFinance: Boolean
)

/**
 * Privacy-minimal launcher-app discovery helper backed by `<queries>` in
 * `AndroidManifest.xml` (avoids restricted `QUERY_ALL_PACKAGES` permission).
 */
object InstalledAppsHelper {

    private val PACKAGE_NAME_REGEX = Regex("""^[a-z][a-z0-9_]*(\.[a-z0-9_]+)+$""")

    fun isValidPackageName(raw: String): Boolean {
        return PACKAGE_NAME_REGEX.matches(BankNotificationParser.normalizePackageName(raw))
    }

    suspend fun loadLaunchableApps(
        context: Context,
        selectedPackages: Set<String>
    ): List<NotificationAppItem> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val selfPkg = BankNotificationParser.normalizePackageName(context.packageName)
        val normalizedSelected = selectedPackages
            .map(BankNotificationParser::normalizePackageName)
            .filter(String::isNotBlank)
            .toSet()
        val knownByPkg = BankNotificationParser.KNOWN_FINANCE_APPS.associateBy { it.packageName }

        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }
        }.getOrDefault(emptyList())

        val itemsByPkg = LinkedHashMap<String, NotificationAppItem>()
        for (info in resolveInfos) {
            val rawPkg = info.activityInfo?.packageName ?: continue
            val pkg = BankNotificationParser.normalizePackageName(rawPkg)
            if (pkg.isBlank() || pkg == selfPkg || itemsByPkg.containsKey(pkg)) continue

            val known = knownByPkg[pkg]
            val resolvedLabel = runCatching {
                info.loadLabel(pm).toString().trim()
            }.getOrNull().orEmpty().ifBlank { known?.displayLabel ?: rawPkg }

            itemsByPkg[pkg] = NotificationAppItem(
                packageName = pkg,
                label = resolvedLabel,
                isInstalled = true,
                isSelected = pkg in normalizedSelected,
                isGoogleWallet = BankNotificationParser.isGoogleWalletPackage(pkg),
                isSuggestedFinance = known != null
            )
        }

        // Always keep Google Wallet and any currently selected package visible (even if uninstalled or launcher-hidden)
        val requiredPackages = buildSet {
            add(BankNotificationParser.GOOGLE_WALLET_PACKAGE)
            addAll(normalizedSelected)
        }
        for (pkg in requiredPackages) {
            if (pkg == selfPkg || itemsByPkg.containsKey(pkg)) continue
            val known = knownByPkg[pkg]
            val appInfo = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(pkg, 0)
                }
            }.getOrNull()
            val resolvedLabel = appInfo?.let {
                runCatching { pm.getApplicationLabel(it).toString().trim() }.getOrNull()
            }.orEmpty().ifBlank { known?.displayLabel ?: pkg }

            itemsByPkg[pkg] = NotificationAppItem(
                packageName = pkg,
                label = resolvedLabel,
                isInstalled = appInfo != null,
                isSelected = pkg in normalizedSelected,
                isGoogleWallet = BankNotificationParser.isGoogleWalletPackage(pkg),
                isSuggestedFinance = known != null
            )
        }

        itemsByPkg.values.sortedWith(
            compareByDescending<NotificationAppItem> { it.isSelected }
                .thenByDescending { it.isGoogleWallet }
                .thenByDescending { it.isSuggestedFinance }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
        )
    }

    suspend fun loadAppIcon(context: Context, packageName: String): Drawable? =
        withContext(Dispatchers.IO) {
            runCatching {
                context.packageManager.getApplicationIcon(packageName)
            }.getOrNull()
        }
}
