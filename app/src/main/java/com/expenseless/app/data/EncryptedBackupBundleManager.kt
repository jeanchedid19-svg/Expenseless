package com.expenseless.app.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Packages Expenseless backup JSON (`backup.json`), optional receipt JPEGs (`receipts/<file>`),
 * and `manifest.json` into a `.exbak` ZIP bundle with optional AES-256-GCM passphrase encryption.
 *
 * Encrypted header layout:
 * `EXBAK1` (6 bytes) + `iterations` (4 bytes BE) + `salt` (16 bytes) + `iv` (12 bytes) + ciphertext+tag
 */
object EncryptedBackupBundleManager {

    private val MAGIC = "EXBAK1".toByteArray(StandardCharsets.US_ASCII)
    private const val DEFAULT_ITERATIONS = 210_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val MAX_UNCOMPRESSED_BYTES = 500L * 1024L * 1024L // 500 MB zip-bomb cap

    data class BundleManifest(
        val formatVersion: Int,
        val appVersion: String,
        val schemaVersion: Int,
        val createdAtEpochMs: Long,
        val receiptCount: Int,
        val encrypted: Boolean,
        val sha256Checksum: String
    )

    data class UnpackedBundle(
        val backupJson: String,
        val manifest: BundleManifest?,
        val restoredReceiptFiles: Int,
        val warnings: List<String>
    )

    fun isEncryptedBundle(bytes: ByteArray): Boolean {
        if (bytes.size < MAGIC.size) return false
        for (i in MAGIC.indices) {
            if (bytes[i] != MAGIC[i]) return false
        }
        return true
    }

    fun isZipBundle(bytes: ByteArray): Boolean {
        return bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte()
    }

    fun createBundleFromSnapshot(
        snapshot: AppBackupSnapshot,
        receiptFiles: List<File>,
        appVersion: String = snapshot.appVersion,
        schemaVersion: Int = snapshot.schemaVersion,
        passphrase: CharArray? = null
    ): ByteArray {
        val existingReceipts = receiptFiles.filter { it.exists() && it.isFile }
        val digest = MessageDigest.getInstance("SHA-256")

        val zipOut = ByteArrayOutputStream()
        ZipOutputStream(zipOut).use { zos ->
            // Stream backup.json directly into ZIP while computing SHA-256
            zos.putNextEntry(ZipEntry("backup.json"))
            val digestStream = java.security.DigestOutputStream(
                object : java.io.OutputStream() {
                    override fun write(b: Int) = zos.write(b)
                    override fun write(b: ByteArray, off: Int, len: Int) = zos.write(b, off, len)
                },
                digest
            )
            AppBackupManager.exportJsonToOutputStream(snapshot, digestStream)
            digestStream.flush()
            zos.closeEntry()

            val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
            val safeAppVersion = appVersion.replace("\\", "\\\\").replace("\"", "\\\"")
            val manifestJson = """
                {
                  "formatVersion": 1,
                  "appVersion": "$safeAppVersion",
                  "schemaVersion": $schemaVersion,
                  "createdAtEpochMs": ${System.currentTimeMillis()},
                  "receiptCount": ${existingReceipts.size},
                  "encrypted": ${passphrase != null && passphrase.isNotEmpty()},
                  "sha256Checksum": "$sha256"
                }
            """.trimIndent()
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write(manifestJson.toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            existingReceipts.forEach { file ->
                val safeName = file.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                zos.putNextEntry(ZipEntry("receipts/$safeName"))
                file.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }

        val plainZip = zipOut.toByteArray()
        return if (passphrase != null && passphrase.isNotEmpty()) {
            encrypt(plainZip, passphrase)
        } else {
            plainZip
        }
    }

    fun createBundle(
        backupJson: String,
        receiptFiles: List<File>,
        appVersion: String,
        schemaVersion: Int,
        passphrase: CharArray? = null
    ): ByteArray {
        val backupBytes = backupJson.toByteArray(StandardCharsets.UTF_8)
        val sha256 = sha256Hex(backupBytes)
        val existingReceipts = receiptFiles.filter { it.exists() && it.isFile }

        val zipOut = ByteArrayOutputStream()
        ZipOutputStream(zipOut).use { zos ->
            val safeAppVersion = appVersion.replace("\\", "\\\\").replace("\"", "\\\"")
            val manifestJson = """
                {
                  "formatVersion": 1,
                  "appVersion": "$safeAppVersion",
                  "schemaVersion": $schemaVersion,
                  "createdAtEpochMs": ${System.currentTimeMillis()},
                  "receiptCount": ${existingReceipts.size},
                  "encrypted": ${passphrase != null && passphrase.isNotEmpty()},
                  "sha256Checksum": "$sha256"
                }
            """.trimIndent()
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write(manifestJson.toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("backup.json"))
            zos.write(backupBytes)
            zos.closeEntry()

            existingReceipts.forEach { file ->
                val safeName = file.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                zos.putNextEntry(ZipEntry("receipts/$safeName"))
                file.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }

        val plainZip = zipOut.toByteArray()
        return if (passphrase != null && passphrase.isNotEmpty()) {
            encrypt(plainZip, passphrase)
        } else {
            plainZip
        }
    }

    fun unpackBundle(
        bundleBytes: ByteArray,
        receiptsTargetDir: File,
        passphrase: CharArray? = null
    ): UnpackedBundle {
        val zipBytes = if (isEncryptedBundle(bundleBytes)) {
            require(passphrase != null && passphrase.isNotEmpty()) {
                "This backup is encrypted. Please enter your passphrase."
            }
            decrypt(bundleBytes, passphrase)
        } else {
            bundleBytes
        }

        if (!receiptsTargetDir.exists()) {
            receiptsTargetDir.mkdirs()
        }
        val canonicalTarget = receiptsTargetDir.canonicalFile

        var backupJson: String? = null
        var manifest: BundleManifest? = null
        var restoredReceipts = 0
        var totalExtractedBytes = 0L
        val warnings = mutableListOf<String>()

        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val entryName = entry.name
                    when {
                        entryName == "backup.json" -> {
                            val out = readBounded(zis, MAX_UNCOMPRESSED_BYTES - totalExtractedBytes)
                            totalExtractedBytes += out.size
                            backupJson = String(out, StandardCharsets.UTF_8)
                        }
                        entryName == "manifest.json" -> {
                            val out = readBounded(zis, 1024L * 1024L)
                            totalExtractedBytes += out.size
                            runCatching {
                                val raw = String(out, StandardCharsets.UTF_8)
                                fun strField(key: String, default: String): String =
                                    Regex("\"$key\"\\s*:\\s*\"([^\"]*)\"").find(raw)?.groupValues?.get(1) ?: default
                                fun longField(key: String, default: Long): Long =
                                    Regex("\"$key\"\\s*:\\s*(\\d+)").find(raw)?.groupValues?.get(1)?.toLongOrNull() ?: default
                                fun boolField(key: String, default: Boolean): Boolean =
                                    Regex("\"$key\"\\s*:\\s*(true|false)").find(raw)?.groupValues?.get(1)?.toBooleanStrictOrNull() ?: default
                                manifest = BundleManifest(
                                    formatVersion = longField("formatVersion", 1L).toInt(),
                                    appVersion = strField("appVersion", "unknown"),
                                    schemaVersion = longField("schemaVersion", 0L).toInt(),
                                    createdAtEpochMs = longField("createdAtEpochMs", 0L),
                                    receiptCount = longField("receiptCount", 0L).toInt(),
                                    encrypted = boolField("encrypted", false),
                                    sha256Checksum = strField("sha256Checksum", "")
                                )
                            }
                        }
                        entryName.startsWith("receipts/") -> {
                            val relative = entryName.removePrefix("receipts/")
                            val outFile = File(canonicalTarget, relative).canonicalFile
                            if (!outFile.path.startsWith(canonicalTarget.path + File.separator)) {
                                warnings.add("Skipped unsafe zip entry: $entryName")
                            } else {
                                val out = readBounded(zis, MAX_UNCOMPRESSED_BYTES - totalExtractedBytes)
                                totalExtractedBytes += out.size
                                outFile.parentFile?.mkdirs()
                                outFile.writeBytes(out)
                                restoredReceipts++
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val json = backupJson ?: throw IllegalArgumentException("Bundle does not contain backup.json")
        return UnpackedBundle(
            backupJson = json,
            manifest = manifest,
            restoredReceiptFiles = restoredReceipts,
            warnings = warnings
        )
    }

    private fun encrypt(plainBytes: ByteArray, passphrase: CharArray): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }

        val keyBytes = deriveKey(passphrase, salt, DEFAULT_ITERATIONS)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, iv)
            )
            val cipherText = cipher.doFinal(plainBytes)

            val buffer = ByteBuffer.allocate(MAGIC.size + 4 + salt.size + iv.size + cipherText.size)
            buffer.put(MAGIC)
            buffer.putInt(DEFAULT_ITERATIONS)
            buffer.put(salt)
            buffer.put(iv)
            buffer.put(cipherText)
            buffer.array()
        } finally {
            Arrays.fill(keyBytes, 0.toByte())
            Arrays.fill(passphrase, '\u0000')
        }
    }

    private fun decrypt(encryptedBytes: ByteArray, passphrase: CharArray): ByteArray {
        val minSize = MAGIC.size + 4 + SALT_BYTES + IV_BYTES + 16
        require(encryptedBytes.size >= minSize) { "Encrypted backup file is corrupted or truncated." }

        val buffer = ByteBuffer.wrap(encryptedBytes)
        val magic = ByteArray(MAGIC.size)
        buffer.get(magic)
        require(magic.contentEquals(MAGIC)) { "Unsupported backup encryption header." }

        val iterations = buffer.int
        require(iterations in 10_000..2_000_000) { "Invalid key derivation parameters." }

        val salt = ByteArray(SALT_BYTES).also { buffer.get(it) }
        val iv = ByteArray(IV_BYTES).also { buffer.get(it) }
        val cipherText = ByteArray(buffer.remaining()).also { buffer.get(it) }

        val keyBytes = deriveKey(passphrase, salt, iterations)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, iv)
            )
            cipher.doFinal(cipherText)
        } catch (e: Exception) {
            throw IllegalArgumentException("Incorrect passphrase or corrupted backup file.", e)
        } finally {
            Arrays.fill(keyBytes, 0.toByte())
            Arrays.fill(passphrase, '\u0000')
        }
    }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase, salt, iterations, KEY_BITS)
        return factory.generateSecret(spec).encoded
    }

    private fun readBounded(zis: ZipInputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = zis.read(buf)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("Backup bundle exceeds safe extraction size limit.")
            }
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
