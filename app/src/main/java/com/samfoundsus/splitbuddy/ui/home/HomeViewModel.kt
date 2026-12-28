package com.samfoundsus.splitbuddy.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.samfoundsus.splitbuddy.data.BackupParseResult
import com.samfoundsus.splitbuddy.data.BackupPayload
import com.samfoundsus.splitbuddy.data.BackupSerializer
import com.samfoundsus.splitbuddy.data.GroupEntity
import com.samfoundsus.splitbuddy.data.GroupOverview
import com.samfoundsus.splitbuddy.data.GroupSnapshot
import com.samfoundsus.splitbuddy.data.SplitBuddyRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeNotice(
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Success(val groups: List<GroupOverview>) : HomeUiState
}

class HomeViewModel(
    private val repository: SplitBuddyRepository
) : ViewModel() {

    private val _notices = MutableSharedFlow<HomeNotice>(extraBufferCapacity = 2)
    val notices: SharedFlow<HomeNotice> = _notices.asSharedFlow()

    private var lastDeletedGroups: List<GroupSnapshot> = emptyList()

    val uiState: StateFlow<HomeUiState> = repository.observeGroupOverviews()
        .map<List<GroupOverview>, HomeUiState> { HomeUiState.Success(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState.Loading
        )

    fun createGroup(
        name: String,
        currencyCode: String,
        categoryKey: String,
        onCreated: (Long) -> Unit = {}
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.createGroup(
                name = name,
                currencyCode = currencyCode,
                categoryKey = categoryKey
            )
            onCreated(id)
        }
    }

    fun deleteGroup(group: GroupEntity) {
        deleteGroupsWithUndo(listOf(group.id))
    }

    fun deleteGroupsWithUndo(groupIds: Collection<Long>) {
        if (groupIds.isEmpty()) return
        viewModelScope.launch {
            val snapshots = repository.deleteGroupsWithSnapshot(groupIds)
            if (snapshots.isEmpty()) return@launch
            lastDeletedGroups = snapshots
            val label = if (snapshots.size == 1) {
                "Deleted \"${snapshots.first().group.name}\""
            } else {
                "Deleted ${snapshots.size} groups"
            }
            _notices.tryEmit(
                HomeNotice(
                    message = label,
                    actionLabel = "Undo",
                    onAction = { undoDeleteGroups() }
                )
            )
        }
    }

    private fun undoDeleteGroups() {
        val snapshots = lastDeletedGroups
        if (snapshots.isEmpty()) return
        lastDeletedGroups = emptyList()
        viewModelScope.launch {
            repository.restoreGroupSnapshots(snapshots)
            val label = if (snapshots.size == 1) {
                "Restored \"${snapshots.first().group.name}\""
            } else {
                "Restored ${snapshots.size} groups"
            }
            _notices.tryEmit(HomeNotice(label))
        }
    }

    suspend fun generateBackupJson(context: Context): String =
        repository.exportBackupJson(context)

    fun notifyMessage(message: String) {
        _notices.tryEmit(HomeNotice(message))
    }

    fun parseBackup(raw: String): BackupParseResult = BackupSerializer.parseJson(raw)

    fun restoreBackup(context: Context, payload: BackupPayload) {
        viewModelScope.launch {
            runCatching {
                repository.restoreFromBackup(context, payload)
            }.onSuccess {
                _notices.tryEmit(HomeNotice("Restored ${payload.summaryText}"))
            }.onFailure {
                _notices.tryEmit(HomeNotice("Restore failed. Your existing data was kept safe."))
            }
        }
    }

    companion object {
        fun factory(repository: SplitBuddyRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HomeViewModel(repository) as T
                }
            }
    }
}
