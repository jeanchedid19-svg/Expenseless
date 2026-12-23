package com.expenseless.app.domain

import com.expenseless.app.data.CategoryEnvelopeEntity
import com.expenseless.app.data.SavingsGoalEntity
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.zip.CRC32
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class SharedEnvelopePayload(
    val id: String,
    val categoryId: String,
    val monthlyCap: Double,
    val rolloverMode: String,
    val rolloverCap: Double?,
    val sinkingTargetAmount: Double?,
    val sinkingTargetDateEpochDay: Long?,
    val currentBalanceCarryover: Double,
    val isActive: Boolean,
    val sortOrder: Int,
    val updatedAtEpochMs: Long,
    val originDeviceId: String,
    val isDeleted: Boolean
) {
    fun toEntity(spaceId: String): CategoryEnvelopeEntity = CategoryEnvelopeEntity(
        id = id,
        categoryId = categoryId,
        monthlyCap = monthlyCap,
        rolloverMode = rolloverMode,
        rolloverCap = rolloverCap,
        sinkingTargetAmount = sinkingTargetAmount,
        sinkingTargetDateEpochDay = sinkingTargetDateEpochDay,
        currentBalanceCarryover = currentBalanceCarryover,
        isActive = isActive,
        sortOrder = sortOrder,
        syncSpaceId = spaceId,
        updatedAtEpochMs = updatedAtEpochMs,
        originDeviceId = originDeviceId,
        isDeleted = isDeleted
    )

    companion object {
        fun fromEntity(e: CategoryEnvelopeEntity): SharedEnvelopePayload = SharedEnvelopePayload(
            id = e.id,
            categoryId = e.categoryId,
            monthlyCap = e.monthlyCap,
            rolloverMode = e.rolloverMode,
            rolloverCap = e.rolloverCap,
            sinkingTargetAmount = e.sinkingTargetAmount,
            sinkingTargetDateEpochDay = e.sinkingTargetDateEpochDay,
            currentBalanceCarryover = e.currentBalanceCarryover,
            isActive = e.isActive,
            sortOrder = e.sortOrder,
            updatedAtEpochMs = e.updatedAtEpochMs,
            originDeviceId = e.originDeviceId,
            isDeleted = e.isDeleted
        )
    }
}

data class SharedGoalPayload(
    val id: String,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val targetAmount: Double,
    val currentAmount: Double,
    val monthlyContributionTarget: Double?,
    val targetDateEpochDay: Long?,
    val assumedAnnualYieldPercent: Double,
    val isArchived: Boolean,
    val sortOrder: Int,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val originDeviceId: String,
    val isDeleted: Boolean
) {
    fun toEntity(spaceId: String): SavingsGoalEntity = SavingsGoalEntity(
        id = id,
        name = name,
        iconName = iconName,
        colorHex = colorHex,
        targetAmount = targetAmount,
        currentAmount = currentAmount,
        monthlyContributionTarget = monthlyContributionTarget,
        targetDateEpochDay = targetDateEpochDay,
        assumedAnnualYieldPercent = assumedAnnualYieldPercent,
        isArchived = isArchived,
        sortOrder = sortOrder,
        createdAtEpochMs = createdAtEpochMs,
        syncSpaceId = spaceId,
        updatedAtEpochMs = updatedAtEpochMs,
        originDeviceId = originDeviceId,
        isDeleted = isDeleted
    )

    companion object {
        fun fromEntity(g: SavingsGoalEntity): SharedGoalPayload = SharedGoalPayload(
            id = g.id,
            name = g.name,
            iconName = g.iconName,
            colorHex = g.colorHex,
            targetAmount = g.targetAmount,
            currentAmount = g.currentAmount,
            monthlyContributionTarget = g.monthlyContributionTarget,
            targetDateEpochDay = g.targetDateEpochDay,
            assumedAnnualYieldPercent = g.assumedAnnualYieldPercent,
            isArchived = g.isArchived,
            sortOrder = g.sortOrder,
            createdAtEpochMs = g.createdAtEpochMs,
            updatedAtEpochMs = g.updatedAtEpochMs,
            originDeviceId = g.originDeviceId,
            isDeleted = g.isDeleted
        )
    }
}

data class HouseholdSyncBundle(
    val spaceId: String,
    val envelopes: List<SharedEnvelopePayload> = emptyList(),
    val goals: List<SharedGoalPayload> = emptyList()
)

data class HouseholdMergeResult(
    val mergedBundle: HouseholdSyncBundle,
    val envelopeChanges: Int,
    val goalChanges: Int
) {
    val totalChanges: Int get() = envelopeChanges + goalChanges
}

/**
 * Pure Kotlin LWW CRDT sync codec for shared household Envelopes & Savings Goals.
 * Wire format: `expenseless-household://v1/<crc32-hex>/<gzip-base64url>`
 * Zero `android.*` imports.
 */
object HouseholdSyncCodec {

    const val PREFIX = "expenseless-household://v1/"
    private const val HEADER = "EXH1"

    const val SCOPE_SPLITS = "SPLITS"
    const val SCOPE_ENVELOPES = "ENVELOPES"
    const val SCOPE_GOALS = "GOALS"

    fun parseScopes(csv: String): Set<String> {
        val parsed = csv.split(",")
            .map { it.trim().uppercase() }
            .filter { it in setOf(SCOPE_SPLITS, SCOPE_ENVELOPES, SCOPE_GOALS) }
            .toSet()
        return parsed.ifEmpty { setOf(SCOPE_SPLITS) }
    }

    fun formatScopes(scopes: Set<String>): String {
        val ordered = listOf(SCOPE_SPLITS, SCOPE_ENVELOPES, SCOPE_GOALS).filter { it in scopes }
        return if (ordered.isEmpty()) SCOPE_SPLITS else ordered.joinToString(",")
    }

    fun encode(bundle: HouseholdSyncBundle): String {
        val sb = StringBuilder()
        sb.append(HEADER).append('\n')
        sb.append("S|").append(b64(bundle.spaceId)).append('\n')

        for (e in bundle.envelopes) {
            sb.append("V|")
                .append(b64(e.id)).append('|')
                .append(b64(e.categoryId)).append('|')
                .append(e.monthlyCap).append('|')
                .append(b64(e.rolloverMode)).append('|')
                .append(e.rolloverCap?.toString().orEmpty()).append('|')
                .append(e.sinkingTargetAmount?.toString().orEmpty()).append('|')
                .append(e.sinkingTargetDateEpochDay?.toString().orEmpty()).append('|')
                .append(e.currentBalanceCarryover).append('|')
                .append(if (e.isActive) '1' else '0').append('|')
                .append(e.sortOrder).append('|')
                .append(e.updatedAtEpochMs).append('|')
                .append(b64(e.originDeviceId)).append('|')
                .append(if (e.isDeleted) '1' else '0')
                .append('\n')
        }

        for (g in bundle.goals) {
            sb.append("O|")
                .append(b64(g.id)).append('|')
                .append(b64(g.name)).append('|')
                .append(b64(g.iconName)).append('|')
                .append(b64(g.colorHex)).append('|')
                .append(g.targetAmount).append('|')
                .append(g.currentAmount).append('|')
                .append(g.monthlyContributionTarget?.toString().orEmpty()).append('|')
                .append(g.targetDateEpochDay?.toString().orEmpty()).append('|')
                .append(g.assumedAnnualYieldPercent).append('|')
                .append(if (g.isArchived) '1' else '0').append('|')
                .append(g.sortOrder).append('|')
                .append(g.createdAtEpochMs).append('|')
                .append(g.updatedAtEpochMs).append('|')
                .append(b64(g.originDeviceId)).append('|')
                .append(if (g.isDeleted) '1' else '0')
                .append('\n')
        }

        val compressed = gzip(sb.toString().toByteArray(StandardCharsets.UTF_8))
        val crcHex = crc32Hex(compressed)
        val payload = Base64.getUrlEncoder().withoutPadding().encodeToString(compressed)
        return "$PREFIX$crcHex/$payload"
    }

    fun decode(encoded: String): Result<HouseholdSyncBundle> = runCatching {
        val trimmed = encoded.trim()
        require(trimmed.startsWith(PREFIX)) { "Invalid household sync prefix" }
        val body = trimmed.removePrefix(PREFIX)
        val slash = body.indexOf('/')
        require(slash > 0 && slash < body.length - 1) { "Malformed household sync header" }
        val expectedCrc = body.substring(0, slash).lowercase()
        val compressed = Base64.getUrlDecoder().decode(body.substring(slash + 1))
        require(crc32Hex(compressed) == expectedCrc) { "Household sync checksum mismatch" }

        val lines = gunzip(compressed).toString(StandardCharsets.UTF_8)
            .lineSequence()
            .filter { it.isNotBlank() }
            .toList()
        require(lines.isNotEmpty() && lines.first() == HEADER) { "Unsupported household payload version" }

        var spaceId: String? = null
        val envelopes = mutableListOf<SharedEnvelopePayload>()
        val goals = mutableListOf<SharedGoalPayload>()

        for (line in lines.drop(1)) {
            val parts = line.split('|')
            when (parts.firstOrNull()) {
                "S" -> {
                    require(parts.size == 2) { "Corrupt space header" }
                    spaceId = unb64(parts[1])
                }
                "V" -> {
                    require(parts.size == 14) { "Corrupt envelope record" }
                    envelopes += SharedEnvelopePayload(
                        id = unb64(parts[1]),
                        categoryId = unb64(parts[2]),
                        monthlyCap = parts[3].toDouble(),
                        rolloverMode = unb64(parts[4]),
                        rolloverCap = parts[5].toDoubleOrNull(),
                        sinkingTargetAmount = parts[6].toDoubleOrNull(),
                        sinkingTargetDateEpochDay = parts[7].toLongOrNull(),
                        currentBalanceCarryover = parts[8].toDouble(),
                        isActive = parts[9] == "1",
                        sortOrder = parts[10].toInt(),
                        updatedAtEpochMs = parts[11].toLong(),
                        originDeviceId = unb64(parts[12]),
                        isDeleted = parts[13] == "1"
                    )
                }
                "O" -> {
                    require(parts.size == 16) { "Corrupt goal record" }
                    goals += SharedGoalPayload(
                        id = unb64(parts[1]),
                        name = unb64(parts[2]),
                        iconName = unb64(parts[3]),
                        colorHex = unb64(parts[4]),
                        targetAmount = parts[5].toDouble(),
                        currentAmount = parts[6].toDouble(),
                        monthlyContributionTarget = parts[7].toDoubleOrNull(),
                        targetDateEpochDay = parts[8].toLongOrNull(),
                        assumedAnnualYieldPercent = parts[9].toDouble(),
                        isArchived = parts[10] == "1",
                        sortOrder = parts[11].toInt(),
                        createdAtEpochMs = parts[12].toLong(),
                        updatedAtEpochMs = parts[13].toLong(),
                        originDeviceId = unb64(parts[14]),
                        isDeleted = parts[15] == "1"
                    )
                }
            }
        }

        HouseholdSyncBundle(
            spaceId = requireNotNull(spaceId) { "Household sync payload missing spaceId" },
            envelopes = envelopes,
            goals = goals
        )
    }

    fun merge(local: HouseholdSyncBundle, remote: HouseholdSyncBundle): HouseholdMergeResult {
        val envMap = local.envelopes.associateBy { it.id }.toMutableMap()
        var envChanges = 0
        for (re in remote.envelopes) {
            val le = envMap[re.id]
            if (le == null) {
                envMap[re.id] = re
                envChanges++
            } else if (remoteWins(le.updatedAtEpochMs, le.originDeviceId, le.isDeleted, re.updatedAtEpochMs, re.originDeviceId, re.isDeleted)) {
                envMap[re.id] = re
                envChanges++
            }
        }

        val goalMap = local.goals.associateBy { it.id }.toMutableMap()
        var goalChanges = 0
        for (rg in remote.goals) {
            val lg = goalMap[rg.id]
            if (lg == null) {
                goalMap[rg.id] = rg
                goalChanges++
            } else if (remoteWins(lg.updatedAtEpochMs, lg.originDeviceId, lg.isDeleted, rg.updatedAtEpochMs, rg.originDeviceId, rg.isDeleted)) {
                goalMap[rg.id] = rg
                goalChanges++
            }
        }

        return HouseholdMergeResult(
            mergedBundle = HouseholdSyncBundle(
                spaceId = local.spaceId,
                envelopes = envMap.values.sortedBy { it.sortOrder },
                goals = goalMap.values.sortedBy { it.sortOrder }
            ),
            envelopeChanges = envChanges,
            goalChanges = goalChanges
        )
    }

    private fun remoteWins(
        localTs: Long,
        localOrigin: String,
        localDeleted: Boolean,
        remoteTs: Long,
        remoteOrigin: String,
        remoteDeleted: Boolean
    ): Boolean {
        if (remoteTs != localTs) return remoteTs > localTs
        if (remoteDeleted != localDeleted) return remoteDeleted
        return remoteOrigin < localOrigin
    }

    private fun b64(value: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(StandardCharsets.UTF_8))

    private fun unb64(encoded: String): String {
        if (encoded.isEmpty()) return ""
        return String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8)
    }

    private fun gzip(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(bytes) }
        return out.toByteArray()
    }

    private fun gunzip(bytes: ByteArray): ByteArray {
        return GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
    }

    private fun crc32Hex(bytes: ByteArray): String {
        val crc = CRC32()
        crc.update(bytes)
        return "%08x".format(crc.value)
    }
}
