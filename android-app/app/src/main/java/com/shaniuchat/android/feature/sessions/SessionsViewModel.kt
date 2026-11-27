package com.shaniuchat.android.feature.sessions

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shaniuchat.android.core.AppGraph
import com.shaniuchat.android.domain.model.Session
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SessionsViewModel : ViewModel() {

    private val repo = AppGraph.chatRepository

    val sessions: StateFlow<List<Session>> = repo.observeSessions().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    /** 当前打开的会话；null 表示停在欢迎页 */
    var currentSessionId by mutableStateOf<String?>(null)
        private set

    fun open(session: Session) {
        currentSessionId = session.id
    }

    fun close() {
        currentSessionId = null
    }

    fun createSession() {
        viewModelScope.launch {
            val session = repo.createSession()
            currentSessionId = session.id
        }
    }

    fun rename(session: Session, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch { repo.rename(session.id, title) }
    }

    fun togglePin(session: Session) {
        viewModelScope.launch { repo.setPinned(session.id, !session.pinned) }
    }

    fun delete(session: Session) {
        viewModelScope.launch {
            repo.delete(session.id)
            if (currentSessionId == session.id) currentSessionId = null
        }
    }

    /** 批量删除（官方 session_batch_delete_*） */
    fun deleteMany(sessions: List<Session>) {
        if (sessions.isEmpty()) return
        viewModelScope.launch {
            sessions.forEach { session ->
                repo.delete(session.id)
                if (currentSessionId == session.id) currentSessionId = null
            }
        }
    }

    /** 批量置顶 / 取消置顶（官方 session_batch_pin_*） */
    fun pinMany(sessions: List<Session>, pinned: Boolean) {
        if (sessions.isEmpty()) return
        viewModelScope.launch {
            sessions.forEach { repo.setPinned(it.id, pinned) }
        }
    }
}
