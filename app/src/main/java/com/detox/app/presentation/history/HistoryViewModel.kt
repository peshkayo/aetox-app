package com.detox.app.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.detox.app.data.local.entity.SessionEntity
import com.detox.app.data.repository.SessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class HistoryViewModel @Inject constructor(
    sessionRepository: SessionRepository,
) : ViewModel() {

    val sessions: StateFlow<List<SessionEntity>> = sessionRepository
        .observeRecentSessions(100)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}
