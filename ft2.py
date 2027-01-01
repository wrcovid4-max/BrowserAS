import re,glob
def sub(f,old,new):
    s=open(f).read(); assert s.count(old)==1,(f,old); open(f,'w').write(s.replace(old,new))
C='core/src/main/java/com/thebrowser/core/'; A='app/src/main/java/com/thebrowser/'
M=C+'model/Models.kt'; V=A+'BrowserViewModel.kt'; O=A+'ui/Overlays.kt'
sub(M,'    val searchEngine: String = "google",\n','''    val searchEngine: String = "google",
    val boosts: Map<String, String> = emptyMap(), // site host -> custom CSS
    val skills: Map<String, String> = emptyMap(), // name -> AI prompt
''')
sub(M,'    val profileId: String = DEFAULT_PROFILE_ID,\n)','    val profileId: String = DEFAULT_PROFILE_ID,\n    val searchEngine: String = "", // empty = the global one\n)')
sub(V,'UrlResolver.resolve(input, s.settings.searchEngine)','UrlResolver.resolve(input, s.activeSpace.searchEngine.ifBlank { s.settings.searchEngine })')
sub(V,'            applyHidden(tabId, url)\n','            applyHidden(tabId, url)\n            applyBoost(tabId, url)\n')
sub(V,'    var routePrompt by','''    var boostHost by mutableStateOf<String?>(null)
    var skillsOpen by mutableStateOf(false)
    var routePrompt by''')
sub(V,'    // ---- profiles ----\n','''    // ---- boosts, skills, tidy ----
    private fun applyBoost(tabId: String, url: String) {
        val css = state.value.settings.boosts[AirTrafficControl.hostOf(url) ?: return] ?: ""
        val quoted = org.json.JSONObject.quote(css)
        sessions[tabId]?.evaluate("(function(c){var e=document.getElementById('h-boost');if(!e){if(!c)return;e=document.createElement('style');e.id='h-boost';document.documentElement.appendChild(e);}e.textContent=c;})($quoted)") { }
    }
    fun saveBoost(host: String, css: String) {
        updateSettings { it.copy(boosts = if (css.isBlank()) it.boosts - host else it.boosts + (host to css)) }
        state.value.activeTab?.let { applyBoost(it.id, it.url) }
    }
    fun runSkill(prompt: String) {
        val t = state.value.activeTab
        if (t == null || t.url.isBlank() || t.isPrivate) { message = "Open a normal page first."; return }
        geminiOpen = true
        requestSend(prompt, true, false, emptyList())
    }
    fun tidyBySite() {
        val loose = state.value.tabs.filter { it.spaceId == state.value.activeSpaceId && !it.isPrivate && !it.pinned && it.groupId == null }
        val bySite = loose.groupBy { AirTrafficControl.hostOf(it.url)?.removePrefix("www.").orEmpty() }.filter { it.key.isNotEmpty() && it.value.size > 1 }
        update { s ->
            val groups = bySite.map { (host, tabs) -> TabGroup(newId(), host, s.activeSpaceId) to tabs.map { it.id }.toSet() }
            s.copy(groups = s.groups + groups.map { it.first }, tabs = s.tabs.map { t -> groups.firstOrNull { t.id in it.second }?.let { t.copy(groupId = it.first.id) } ?: t })
        }
        message = if (bySite.isEmpty()) "Nothing to tidy." else "Grouped ${bySite.size} sites."
    }
    fun copyLinks(all: Boolean) {
        val s = state.value
        val tabs = if (all) s.tabs.filter { it.spaceId == s.activeSpaceId && !it.isPrivate && it.url.isNotBlank() } else listOfNotNull(s.activeTab?.takeIf { it.url.isNotBlank() })
        if (tabs.isEmpty()) { message = "Nothing to copy."; return }
        val text = tabs.joinToString("\\n") { (if (all) "- " else "") + "[${it.displayTitle}](${it.url})" }
        (app.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("links", text))
        message = "Copied ${tabs.size} link(s)."
    }

    // ---- profiles ----
''')
sub(O,'            Cmd("Air Traffic Control rules")','''            Cmd("Boost this site", "Your own look for it") { vm.boostHost = state.activeTab?.url?.let { com.thebrowser.core.atc.AirTrafficControl.hostOf(it) }; if (vm.boostHost == null) vm.message = "Open a page first."; close() },
            Cmd("Skills: add or remove", "Saved AI prompts") { vm.skillsOpen = true; close() },
            Cmd("Skill: TL;DR") { vm.runSkill("Give a five-bullet TL;DR of this page."); close() },
            Cmd("Skill: Explain simply") { vm.runSkill("Explain this page in plain, simple words."); close() },
            Cmd("Skill: Pros and cons") { vm.runSkill("List the pros and cons of what this page describes."); close() },
            Cmd("Tidy tabs by site") { vm.tidyBySite(); close() },
            Cmd("Copy page as Markdown link") { vm.copyLinks(false); close() },
            Cmd("Copy all Space links") { vm.copyLinks(true); close() },
            Cmd("Air Traffic Control rules")''')
sub(O,'        if (l.isNotEmpty()) out += commands.filter','''        state.settings.skills.forEach { (name, prompt) -> if (l.isNotEmpty() && "skill $name".lowercase().contains(l)) out += Cmd("Skill: $name", "Yours") { vm.runSkill(prompt); close() } }
        if (l.isNotEmpty()) out += commands.filter''')
sub(A+'ui/BrowserApp.kt','        vm.routePrompt?.let { RoutePromptDialog(vm, it) }\n','''        vm.routePrompt?.let { RoutePromptDialog(vm, it) }
        vm.boostHost?.let { BoostDialog(vm, it) }
        if (vm.skillsOpen) SkillsDialog(vm)
''')
U=A+'ui/ManageLists.kt'
sub(U,'                    Text("Profile", Modifier.padding(top = HSpace.x4','''                    Text("Search engine", Modifier.padding(top = HSpace.x3), style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                        listOf("" to "Default", "google" to "Google", "duckduckgo" to "DuckDuckGo", "bing" to "Bing", "brave" to "Brave").forEach { (id, label) ->
                            HChip(sp.searchEngine == id, { vm.updateSpace(sp.id) { it.copy(searchEngine = id) } }, { Text(label) })
                        }
                    }
                    Text("Profile", Modifier.padding(top = HSpace.x4''')
open(A+'ui/BoostsSkills.kt','w').write('''package com.thebrowser.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.BrowserViewModel

private val BoostPresets = listOf(
    "Dark" to "html{filter:invert(.9) hue-rotate(180deg)} img,video{filter:invert(1) hue-rotate(180deg)}",
    "Sepia" to "html{filter:sepia(.45)}",
    "Grey" to "html{filter:grayscale(1)}",
    "Big text" to "body{zoom:1.15}",
    "Serif" to "body,p,li{font-family:Georgia,serif!important}",
)

@Composable
fun BoostDialog(vm: BrowserViewModel, host: String) {
    val state by vm.state.collectAsStateWithLifecycle()
    var css by remember(host) { mutableStateOf(state.settings.boosts[host].orEmpty()) }
    AlertDialog(onDismissRequest = { vm.boostHost = null }, title = { Text("Boost $host") },
        text = { Column {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BoostPresets.forEach { (name, rule) -> HChip(rule in css, { css = if (rule in css) css.replace(rule, "").trim() else (css + "\\n" + rule).trim() }, { Text(name) }) }
            }
            OutlinedTextField(css, { css = it }, Modifier.fillMaxWidth().heightIn(max = 200.dp), label = { Text("Custom CSS") })
        } },
        confirmButton = { TextButton({ vm.saveBoost(host, css); vm.boostHost = null }) { Text("Save") } },
        dismissButton = { TextButton({ vm.saveBoost(host, ""); vm.boostHost = null }) { Text("Remove boost") } })
}

@Composable
fun SkillsDialog(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = { vm.skillsOpen = false }, title = { Text("Your Skills") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            state.settings.skills.keys.forEach { k ->
                TextButton({ vm.updateSettings { it.copy(skills = it.skills - k) } }) { Text("Remove \\"$k\\"") }
            }
            OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
            OutlinedTextField(prompt, { prompt = it }, label = { Text("What should the AI do with the page?") })
        } },
        confirmButton = { TextButton({ vm.updateSettings { it.copy(skills = it.skills + (name.trim() to prompt.trim())) }; name = ""; prompt = "" }, enabled = name.isNotBlank() && prompt.isNotBlank()) { Text("Add") } },
        dismissButton = { TextButton({ vm.skillsOpen = false }) { Text("Done") } })
}
''')
