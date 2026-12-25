package com.thebrowser.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.thebrowser.BrowserViewModel
import com.thebrowser.core.ai.UsageTracker
import com.thebrowser.core.model.ProviderConfig
import kotlinx.coroutines.launch

private fun kindLabel(k: String) = when (k) { "gemini" -> "Gemini"; "anthropic" -> "Anthropic"; else -> "OpenAI-compatible" }

@Composable
fun AiSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state.settings
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(com.thebrowser.core.model.AI_CREDIT, style = MaterialTheme.typography.labelMedium)
        InfoNote(title = "Helium", body = "Helium, Hydrogen's built-in AI, works like a simple chat assistant. Nothing needs to be set up. Anything you send goes to Google's Gemini.")
        Text("Translate target language", style = MaterialTheme.typography.labelLarge)
        OutlinedTextField(s.translateTarget, { v -> vm.updateSettings { it.copy(translateTarget = v) } }, Modifier.fillMaxWidth(), singleLine = true)
    }
}
