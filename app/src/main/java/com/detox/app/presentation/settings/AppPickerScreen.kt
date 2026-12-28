package com.detox.app.presentation.settings

import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.detox.app.presentation.theme.StyledCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.detox.app.R
import com.detox.app.data.local.entity.ControlledAppEntity
import com.detox.app.data.repository.ControlledAppsRepository
import com.detox.app.platform.InstalledApp
import com.detox.app.platform.InstalledAppsProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class AppPickerUiState(
    val installed: List<InstalledApp> = emptyList(),
    val controlled: Set<String> = emptySet(),
    val loading: Boolean = true,
)

@HiltViewModel
class AppPickerViewModel @Inject constructor(
    private val provider: InstalledAppsProvider,
    private val repo: ControlledAppsRepository,
) : ViewModel() {

    private val installed = MutableStateFlow<List<InstalledApp>>(emptyList())
    private val controlled = MutableStateFlow<Set<String>>(emptySet())
    private val loading = MutableStateFlow(true)

    val uiState: StateFlow<AppPickerUiState> = kotlinx.coroutines.flow.combine(
        installed, controlled, loading,
    ) { i, c, l -> AppPickerUiState(i, c, l) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPickerUiState())

    init {
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) { provider.launchableApps() }
            installed.value = apps
            loading.value = false
        }
        viewModelScope.launch {
            repo.observeAll().collect { list ->
                controlled.value = list.filter { it.enabled }.map { it.packageName }.toSet()
            }
        }
    }

    fun toggle(app: InstalledApp) {
        viewModelScope.launch {
            if (app.packageName in controlled.value) {
                repo.setEnabled(app.packageName, false)
            } else {
                repo.upsert(provider.toEntity(app))
            }
        }
    }
}

@Composable
fun AppPickerScreen(
    viewModel: AppPickerViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    val filtered = remember(state.installed, query) {
        if (query.isBlank()) state.installed
        else state.installed.filter { it.label.contains(query, true) }
    }

    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.app_picker_title), style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            shape = MaterialTheme.shapes.small,
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.app_picker_search)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered, key = { it.packageName }) { app ->
                AppRow(
                    app = app,
                    selected = app.packageName in state.controlled,
                    onToggle = { viewModel.toggle(app) },
                )
            }
        }
    }
}

@Composable
private fun AppRow(app: InstalledApp, selected: Boolean, onToggle: () -> Unit) {
    StyledCard(onClick = onToggle, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppIcon(app.icon)
            Column(Modifier.weight(1f)) {
                Text(app.label, style = MaterialTheme.typography.titleSmall)
                Text(app.packageName, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(if (selected) "✓" else "+", style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun AppIcon(icon: Drawable?) {
    val context = LocalContext.current
    val bitmap = remember(icon) {
        icon?.let {
            val size = 96
            val bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            it.setBounds(0, 0, size, size)
            it.draw(canvas)
            bmp.asImageBitmap()
        }
    }
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.size(40.dp))
    } else {
        Text("⬜", modifier = Modifier.size(40.dp))
    }
}
