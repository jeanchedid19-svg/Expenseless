package com.expenseless.app.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expenseless.app.data.AppDatabase
import com.expenseless.app.data.E2eeCryptoEngine
import com.expenseless.app.data.E2eeDriveSyncManager
import com.expenseless.app.data.E2eeSyncSpaceEntity
import com.expenseless.app.data.GoogleDriveSyncManager
import com.expenseless.app.data.SplitGroupEntity
import com.expenseless.app.domain.SplitLedgerBundle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Focused feature ViewModel introduced in v5.0.0 (strangler refactor out of `ExpenselessViewModel`).
 * Owns zero-knowledge E2EE sync space metadata, pairing persistence, and Drive sync status.
 */
class E2eeSyncViewModel(
    private val db: AppDatabase
) : ViewModel() {

    val spaces: StateFlow<List<E2eeSyncSpaceEntity>> =
        db.e2eeSyncDao().observeAllSpaces()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _lastSyncMessage = MutableStateFlow<String?>(null)
    val lastSyncMessage: StateFlow<String?> = _lastSyncMessage.asStateFlow()

    fun saveSpace(space: E2eeSyncSpaceEntity) {
        viewModelScope.launch {
            db.e2eeSyncDao().upsertSpace(space)
        }
    }

    fun revokeSpace(context: Context, groupId: String, alias: String) {
        viewModelScope.launch {
            E2eeCryptoEngine.deleteWrappedSpaceKey(context, alias)
            db.e2eeSyncDao().deleteSpace(groupId)
            _lastSyncMessage.value = "Space key revoked from this device."
        }
    }

    fun syncGroup(context: Context, group: SplitGroupEntity, space: E2eeSyncSpaceEntity) {
        viewModelScope.launch {
            db.e2eeSyncDao().upsertSpace(space.copy(syncStatus = "SYNCING"))
            val dao = db.splitLedgerDao()
            val bundle = SplitLedgerBundle(
                group = dao.getGroupByIdIncludingDeleted(group.id) ?: group,
                participants = dao.getParticipantsForGroupIncludingDeleted(group.id),
                entries = dao.getEntriesForGroupIncludingDeleted(group.id)
            )
            val token = GoogleDriveSyncManager(context).getValidAccessToken()
            val outcome = E2eeDriveSyncManager.syncSpace(
                context = context,
                space = space,
                localBundle = bundle,
                accessToken = token,
                onMergedBundle = { merged ->
                    dao.upsertGroup(merged.group)
                    merged.participants.forEach { dao.upsertParticipant(it) }
                    merged.entries.forEach { dao.upsertEntry(it) }
                }
            )
            db.e2eeSyncDao().upsertSpace(
                space.copy(
                    syncStatus = outcome.status,
                    lastEtag = outcome.newEtag ?: space.lastEtag,
                    lastSyncedAtEpochMs = if (outcome.status == "SYNCED") System.currentTimeMillis() else space.lastSyncedAtEpochMs
                )
            )
            _lastSyncMessage.value = outcome.message
        }
    }
}
