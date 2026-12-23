package com.expenseless.app

import com.expenseless.app.data.SplitGroupEntity
import com.expenseless.app.data.SplitLedgerEntryEntity
import com.expenseless.app.data.SplitParticipantEntity
import com.expenseless.app.domain.SplitLedgerBundle
import com.expenseless.app.domain.SplitLedgerSyncCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitLedgerSyncCodecTest {

    @Test
    fun encodeAndDecodeRoundTripPreservesSpecialCharactersAndTombstones() {
        val group = SplitGroupEntity(
            id = "g-1",
            name = "Été à Lyon | 2026",
            currency = "EUR",
            linkedTripTag = "Lyon2026",
            defaultRatioMePercent = 60.0,
            createdAtEpochMs = 1000L,
            updatedAtEpochMs = 2000L,
            originDeviceId = "dev-a",
            isDeleted = false
        )
        val participants = listOf(
            SplitParticipantEntity(id = "p-1", groupId = "g-1", displayName = "Alice", isSelf = true, updatedAtEpochMs = 2000L, originDeviceId = "dev-a"),
            SplitParticipantEntity(id = "p-2", groupId = "g-1", displayName = "Bob", isSelf = false, updatedAtEpochMs = 2100L, originDeviceId = "dev-b", isDeleted = true)
        )
        val entries = listOf(
            SplitLedgerEntryEntity(
                id = "e-1",
                groupId = "g-1",
                paidByParticipantId = "p-1",
                amount = 42.5,
                dateEpochDay = 20400L,
                title = "Boulangerie | Café",
                splitMode = "EQUAL",
                updatedAtEpochMs = 2500L,
                originDeviceId = "dev-a"
            )
        )

        val encoded = SplitLedgerSyncCodec.encode(SplitLedgerBundle(group, participants, entries))
        assertTrue(encoded.startsWith(SplitLedgerSyncCodec.PREFIX))

        val decoded = SplitLedgerSyncCodec.decode(encoded).getOrThrow()
        assertEquals(group, decoded.group)
        assertEquals(participants, decoded.participants)
        assertEquals(entries, decoded.entries)
    }

    @Test
    fun decodeRejectsCorruptedChecksum() {
        val bundle = SplitLedgerBundle(
            group = SplitGroupEntity(
                id = "g-1",
                name = "Trip",
                createdAtEpochMs = 1000L,
                updatedAtEpochMs = 2000L,
                originDeviceId = "dev-a"
            ),
            participants = emptyList(),
            entries = emptyList()
        )
        val encoded = SplitLedgerSyncCodec.encode(bundle)
        val prefixLen = SplitLedgerSyncCodec.PREFIX.length
        val origHexChar = encoded[prefixLen]
        val tamperedHexChar = if (origHexChar == '0') '1' else '0'
        val tampered = encoded.substring(0, prefixLen) + tamperedHexChar + encoded.substring(prefixLen + 1)
        assertTrue(SplitLedgerSyncCodec.decode(tampered).isFailure)
    }

    @Test
    fun mergeUsesLastWriteWinsAndTieBreaksOnDeviceId() {
        val localGroup = SplitGroupEntity(id = "g-1", name = "Old Name", updatedAtEpochMs = 100L, originDeviceId = "dev-a")
        val remoteGroup = SplitGroupEntity(id = "g-1", name = "New Name", updatedAtEpochMs = 200L, originDeviceId = "dev-b")

        val localEntry = SplitLedgerEntryEntity(
            id = "e-1", groupId = "g-1", paidByParticipantId = "p-1", amount = 10.0,
            dateEpochDay = 20000L, title = "Dinner", updatedAtEpochMs = 500L, originDeviceId = "dev-a"
        )
        val remoteEntryTie = localEntry.copy(amount = 12.0, originDeviceId = "dev-b")
        val remoteEntryNew = localEntry.copy(id = "e-2", title = "Taxi", amount = 25.0, updatedAtEpochMs = 600L)

        val result = SplitLedgerSyncCodec.merge(
            local = SplitLedgerBundle(localGroup, emptyList(), listOf(localEntry)),
            remote = SplitLedgerBundle(remoteGroup, emptyList(), listOf(remoteEntryTie, remoteEntryNew))
        )

        assertTrue(result.groupUpdated)
        assertEquals("New Name", result.group.name)
        assertEquals(1, result.addedEntries)
        assertEquals(1, result.updatedEntries)
        assertEquals(12.0, result.entries.first { it.id == "e-1" }.amount, 0.001)
    }

    @Test
    fun mergePreservesNewerGroupTombstoneOverOlderRemoteUpdate() {
        val localDeletedGroup = SplitGroupEntity(
            id = "g-del",
            name = "Old Trip",
            updatedAtEpochMs = 5000L,
            originDeviceId = "dev-a",
            isDeleted = true
        )
        val remoteStaleGroup = SplitGroupEntity(
            id = "g-del",
            name = "Old Trip Renamed",
            updatedAtEpochMs = 4000L,
            originDeviceId = "dev-b",
            isDeleted = false
        )

        val result = SplitLedgerSyncCodec.merge(
            local = SplitLedgerBundle(localDeletedGroup, emptyList(), emptyList()),
            remote = SplitLedgerBundle(remoteStaleGroup, emptyList(), emptyList())
        )

        assertTrue(result.group.isDeleted)
        assertEquals(5000L, result.group.updatedAtEpochMs)
    }
}
