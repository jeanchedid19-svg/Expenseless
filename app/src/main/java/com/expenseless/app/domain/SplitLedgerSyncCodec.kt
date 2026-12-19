package com.expenseless.app.domain

import com.expenseless.app.data.SplitGroupEntity
import com.expenseless.app.data.SplitLedgerEntryEntity
import com.expenseless.app.data.SplitParticipantEntity
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.zip.CRC32
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class SplitLedgerBundle(
    val group: SplitGroupEntity,
    val participants: List<SplitParticipantEntity>,
    val entries: List<SplitLedgerEntryEntity>
)

data class SplitMergeResult(
    val group: SplitGroupEntity,
    val participants: List<SplitParticipantEntity>,
    val entries: List<SplitLedgerEntryEntity>,
    val groupUpdated: Boolean,
    val addedParticipants: Int,
    val updatedParticipants: Int,
    val addedEntries: Int,
    val updatedEntries: Int
) {
    val totalChanges: Int
        get() = (if (groupUpdated) 1 else 0) +
            addedParticipants + updatedParticipants +
            addedEntries + updatedEntries
}

/**
 * Pure-Kotlin offline P2P sync codec for Split Ledgers.
 *
 * Encodes a group, its participants, and its entries (including tombstones) into a
 * GZIP-compressed, Base64 URL-safe string with a CRC32 checksum suitable for QR codes:
 *   `expenseless-split://v1/<crc32-hex>/<gzip-base64url>`
 *
 * Conflict resolution uses deterministic Last-Write-Wins (LWW) on `updatedAtEpochMs`,
 * tie-breaking lexicographically on `originDeviceId`.
 */
object SplitLedgerSyncCodec {

    const val PREFIX = "expenseless-split://v1/"
    private const val HEADER = "EXS1"

    fun encode(bundle: SplitLedgerBundle): String {
        val sb = StringBuilder()
        sb.append(HEADER).append('\n')
        val g = bundle.group
        sb.append("G|")
            .append(b64(g.id)).append('|')
            .append(b64(g.name)).append('|')
            .append(b64(g.currency)).append('|')
            .append(b64(g.linkedTripTag.orEmpty())).append('|')
            .append(g.defaultRatioMePercent).append('|')
            .append(g.createdAtEpochMs).append('|')
            .append(g.updatedAtEpochMs).append('|')
            .append(b64(g.originDeviceId)).append('|')
            .append(if (g.isDeleted) '1' else '0')
            .append('\n')

        for (p in bundle.participants) {
            sb.append("P|")
                .append(b64(p.id)).append('|')
                .append(b64(p.groupId)).append('|')
                .append(b64(p.displayName)).append('|')
                .append(if (p.isSelf) '1' else '0').append('|')
                .append(p.defaultWeight).append('|')
                .append(p.updatedAtEpochMs).append('|')
                .append(b64(p.originDeviceId)).append('|')
                .append(if (p.isDeleted) '1' else '0')
                .append('\n')
        }

        for (e in bundle.entries) {
            sb.append("E|")
                .append(b64(e.id)).append('|')
                .append(b64(e.groupId)).append('|')
                .append(b64(e.paidByParticipantId)).append('|')
                .append(e.amount).append('|')
                .append(e.dateEpochDay).append('|')
                .append(b64(e.title)).append('|')
                .append(b64(e.splitMode)).append('|')
                .append(b64(e.sharesJson)).append('|')
                .append(b64(e.linkedTransactionId.orEmpty())).append('|')
                .append(e.updatedAtEpochMs).append('|')
                .append(b64(e.originDeviceId)).append('|')
                .append(if (e.isDeleted) '1' else '0')
                .append('\n')
        }

        val rawBytes = sb.toString().toByteArray(StandardCharsets.UTF_8)
        val compressed = gzip(rawBytes)
        val crcHex = crc32Hex(compressed)
        val payload = Base64.getUrlEncoder().withoutPadding().encodeToString(compressed)
        return "$PREFIX$crcHex/$payload"
    }

    fun decode(encoded: String): Result<SplitLedgerBundle> = runCatching {
        val trimmed = encoded.trim()
        require(trimmed.startsWith(PREFIX)) { "Invalid sync code format" }
        val body = trimmed.removePrefix(PREFIX)
        val slash = body.indexOf('/')
        require(slash > 0 && slash < body.length - 1) { "Malformed sync code header" }
        val expectedCrc = body.substring(0, slash).lowercase()
        val b64Payload = body.substring(slash + 1)
        val compressed = Base64.getUrlDecoder().decode(b64Payload)
        val actualCrc = crc32Hex(compressed)
        require(actualCrc == expectedCrc) { "Sync code checksum mismatch" }

        val text = gunzip(compressed).toString(StandardCharsets.UTF_8)
        val lines = text.lineSequence().filter { it.isNotBlank() }.toList()
        require(lines.isNotEmpty() && lines.first() == HEADER) { "Unsupported sync payload version" }

        var group: SplitGroupEntity? = null
        val participants = mutableListOf<SplitParticipantEntity>()
        val entries = mutableListOf<SplitLedgerEntryEntity>()

        for (line in lines.drop(1)) {
            val parts = line.split('|')
            when (parts.firstOrNull()) {
                "G" -> {
                    require(parts.size == 10) { "Corrupt group record" }
                    group = SplitGroupEntity(
                        id = unb64(parts[1]),
                        name = unb64(parts[2]),
                        currency = unb64(parts[3]),
                        linkedTripTag = unb64(parts[4]).ifEmpty { null },
                        defaultRatioMePercent = parts[5].toDouble(),
                        createdAtEpochMs = parts[6].toLong(),
                        updatedAtEpochMs = parts[7].toLong(),
                        originDeviceId = unb64(parts[8]),
                        isDeleted = parts[9] == "1"
                    )
                }
                "P" -> {
                    require(parts.size == 9) { "Corrupt participant record" }
                    participants += SplitParticipantEntity(
                        id = unb64(parts[1]),
                        groupId = unb64(parts[2]),
                        displayName = unb64(parts[3]),
                        isSelf = parts[4] == "1",
                        defaultWeight = parts[5].toDouble(),
                        updatedAtEpochMs = parts[6].toLong(),
                        originDeviceId = unb64(parts[7]),
                        isDeleted = parts[8] == "1"
                    )
                }
                "E" -> {
                    require(parts.size == 13) { "Corrupt entry record" }
                    entries += SplitLedgerEntryEntity(
                        id = unb64(parts[1]),
                        groupId = unb64(parts[2]),
                        paidByParticipantId = unb64(parts[3]),
                        amount = parts[4].toDouble(),
                        dateEpochDay = parts[5].toLong(),
                        title = unb64(parts[6]),
                        splitMode = unb64(parts[7]),
                        sharesJson = unb64(parts[8]),
                        linkedTransactionId = unb64(parts[9]).ifEmpty { null },
                        updatedAtEpochMs = parts[10].toLong(),
                        originDeviceId = unb64(parts[11]),
                        isDeleted = parts[12] == "1"
                    )
                }
            }
        }

        val resolvedGroup = requireNotNull(group) { "Sync code is missing group metadata" }
        SplitLedgerBundle(resolvedGroup, participants, entries)
    }

    /**
     * Deterministic LWW merge of [remote] into [local] (which may be null for a new group).
     */
    fun merge(local: SplitLedgerBundle?, remote: SplitLedgerBundle): SplitMergeResult {
        val mergedGroup: SplitGroupEntity
        val groupUpdated: Boolean
        if (local == null) {
            mergedGroup = remote.group
            groupUpdated = true
        } else if (remoteWins(local.group.updatedAtEpochMs, local.group.originDeviceId, remote.group.updatedAtEpochMs, remote.group.originDeviceId)) {
            mergedGroup = remote.group
            groupUpdated = true
        } else {
            mergedGroup = local.group
            groupUpdated = false
        }

        val localParticipants = local?.participants?.associateBy { it.id }?.toMutableMap() ?: mutableMapOf()
        var addedParticipants = 0
        var updatedParticipants = 0
        for (rp in remote.participants) {
            val lp = localParticipants[rp.id]
            if (lp == null) {
                localParticipants[rp.id] = rp
                addedParticipants++
            } else if (remoteWins(lp.updatedAtEpochMs, lp.originDeviceId, rp.updatedAtEpochMs, rp.originDeviceId)) {
                localParticipants[rp.id] = rp
                updatedParticipants++
            }
        }

        val localEntries = local?.entries?.associateBy { it.id }?.toMutableMap() ?: mutableMapOf()
        var addedEntries = 0
        var updatedEntries = 0
        for (re in remote.entries) {
            val le = localEntries[re.id]
            if (le == null) {
                localEntries[re.id] = re
                addedEntries++
            } else if (remoteWins(le.updatedAtEpochMs, le.originDeviceId, re.updatedAtEpochMs, re.originDeviceId)) {
                localEntries[re.id] = re
                updatedEntries++
            }
        }

        return SplitMergeResult(
            group = mergedGroup,
            participants = localParticipants.values.toList(),
            entries = localEntries.values.toList(),
            groupUpdated = groupUpdated,
            addedParticipants = addedParticipants,
            updatedParticipants = updatedParticipants,
            addedEntries = addedEntries,
            updatedEntries = updatedEntries
        )
    }

    private fun remoteWins(
        localTs: Long,
        localDevice: String,
        remoteTs: Long,
        remoteDevice: String
    ): Boolean = when {
        remoteTs > localTs -> true
        remoteTs < localTs -> false
        else -> remoteDevice > localDevice
    }

    private fun b64(value: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(StandardCharsets.UTF_8))

    private fun unb64(value: String): String =
        if (value.isEmpty()) "" else String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8)

    private fun gzip(bytes: ByteArray): ByteArray {
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { it.write(bytes) }
        return baos.toByteArray()
    }

    private fun gunzip(bytes: ByteArray): ByteArray {
        return GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
    }

    private fun crc32Hex(bytes: ByteArray): String {
        val crc = CRC32()
        crc.update(bytes)
        return crc.value.toString(16).padStart(8, '0').lowercase()
    }
}
