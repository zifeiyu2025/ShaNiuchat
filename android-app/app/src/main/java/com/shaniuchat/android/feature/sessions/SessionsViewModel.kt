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

    init {
        // 清掉旧版本预建、从未发过消息的空会话
        viewModelScope.launch { repo.deleteEmptySessions() }
    }

    fun open(session: Session) {
        currentSessionId = session.id
    }

    fun close() {
        currentSessionId = null
    }

    /** 创建会话；[onCreated] 在会话落库后回调（主页欢迎态的首条发送依赖它衔接发送） */
    fun createSession(onCreated: (Session) -> Unit = {}) {
        viewModelScope.launch {
            val session = repo.createSession()
            currentSessionId = session.id
            onCreated(session)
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
