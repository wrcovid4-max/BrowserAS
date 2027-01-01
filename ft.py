def sub(f,old,new):
    s=open(f).read(); assert s.count(old)==1,(f,old); open(f,'w').write(s.replace(old,new))
C='core/src/main/java/com/thebrowser/core/'; A='app/src/main/java/com/thebrowser/'
sub(C+'model/Models.kt','data class Profile(val id: String, val name: String)','data class Profile(val id: String, val name: String, val emoji: String = "", val colorArgb: Long = 0L)')
# path-aware rules: "github.com/me" matches only that part of the site
T=C+'atc/AirTrafficControl.kt'
sub(T,'    fun decide(','''    fun matchesUrl(pattern: String, url: String): Boolean {
        val host = hostOf(url) ?: return false
        if (!matches(pattern, host)) return false
        val path = pattern.trim().substringAfter("://").substringAfter('/', "").trimEnd('/').lowercase()
        if (path.isEmpty()) return true
        val actual = runCatching { URI(url.trim()).path.orEmpty() }.getOrDefault("").trim('/').lowercase()
        return actual == path || actual.startsWith("$path/")
    }

    fun decide(''')
sub(T,'        val host = hostOf(url) ?: return AtcDecision.None\n','        if (hostOf(url) == null) return AtcDecision.None\n')
sub(T,'it.exception && matches(it.pattern, host)','it.exception && matchesUrl(it.pattern, url)')
sub(T,'!matches(rule.pattern, host)','!matchesUrl(rule.pattern, url)')
sub(A+'BrowserViewModel.kt','    // ---- profiles ----\n','''    private fun <T> shifted(list: List<T>, index: Int, by: Int): List<T> =
        if (index < 0 || index + by !in list.indices) list else list.toMutableList().apply { add(index + by, removeAt(index)) }

    fun moveSpace(id: String, by: Int) = update { s -> s.copy(spaces = shifted(s.spaces, s.spaces.indexOfFirst { it.id == id }, by)) }
    fun moveRule(id: String, by: Int) = update { s -> s.copy(rules = shifted(s.rules, s.rules.indexOfFirst { it.id == id }, by)) }
    fun editRule(id: String, pattern: String, spaceId: String) = update { s -> s.copy(rules = s.rules.map { if (it.id == id && pattern.isNotBlank()) it.copy(pattern = pattern.trim(), spaceId = spaceId) else it }) }

    fun duplicateSpace(id: String) {
        val json = exportSpace(id) ?: return
        if (importSpace(json)) update { s -> s.copy(spaces = s.spaces.dropLast(1) + s.spaces.last().let { it.copy(name = "${it.name} copy") }) }
    }

    fun closeSpaceTabs(id: String) {
        val gone = state.value.tabs.filter { it.spaceId == id }.map { it.id }.toSet()
        gone.forEach { dropSession(it) }
        update { s -> s.copy(tabs = s.tabs.filter { it.id !in gone }, activeTabId = s.activeTabId?.takeIf { it !in gone }, splitTabId = s.splitTabId?.takeIf { it !in gone }) }
    }

    fun setProfileLook(id: String, emoji: String, colorArgb: Long) = update { s -> s.copy(profiles = s.profiles.map { if (it.id == id) it.copy(emoji = emoji, colorArgb = colorArgb) else it }) }
    fun clearProfileHistory(id: String) { update { s -> s.copy(history = s.history.filter { it.profileId != id }) }; message = "History cleared." }

    // ---- profiles ----
''')
U=A+'ui/ManageLists.kt'
# Spaces
sub(U,'    var confirmDelete by remember { mutableStateOf<String?>(null) }\n    LazyColumn(verticalArrangement = Arrangement.spacedBy(HSpace.x3)) {','''    var confirmDelete by remember { mutableStateOf<String?>(null) }
    var confirmClose by remember { mutableStateOf<String?>(null) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(HSpace.x3)) {''')
sub(U,'                            DropdownMenuItem({ Text("Rename") }, { menu = false; rename = sp.id })\n                            DropdownMenuItem({ Text("Save / share','''                            DropdownMenuItem({ Text("Switch to this Space") }, { menu = false; vm.switchSpace(sp.id) })
                            DropdownMenuItem({ Text("Rename") }, { menu = false; rename = sp.id })
                            DropdownMenuItem({ Text("Duplicate") }, { menu = false; vm.duplicateSpace(sp.id) })
                            DropdownMenuItem({ Text("Move up") }, { menu = false; vm.moveSpace(sp.id, -1) })
                            DropdownMenuItem({ Text("Move down") }, { menu = false; vm.moveSpace(sp.id, 1) })
                            DropdownMenuItem({ Text("Close all tabs") }, { menu = false; confirmClose = sp.id })
                            DropdownMenuItem({ Text("Save / share''')
sub(U,'EmojiRow(sp.emoji) { e -> vm.updateSpace(sp.id) { it.copy(emoji = e) } }\n','''EmojiRow(sp.emoji) { e -> vm.updateSpace(sp.id) { it.copy(emoji = e) } }
                    CustomLook(sp.emoji, sp.colorArgb) { e, c -> vm.updateSpace(sp.id) { it.copy(emoji = e, colorArgb = c) } }
''')
sub(U,'    profileConsent?.let { (spaceId, profileId) ->','''    confirmClose?.let { id ->
        ConfirmDialog("Close all tabs?", "Every tab in this Space will be closed.", "Close tabs", { confirmClose = null }) { vm.closeSpaceTabs(id) }
    }
    profileConsent?.let { (spaceId, profileId) ->''')
# Profiles
sub(U,'    var add by remember { mutableStateOf(false) }\n','''    var add by remember { mutableStateOf(false) }
    var style by remember { mutableStateOf<String?>(null) }
    var wipe by remember { mutableStateOf<String?>(null) }
''')
sub(U,'                    LetterChip(p.name, 40)\n','''                    if (p.emoji.isBlank() && p.colorArgb == 0L) LetterChip(p.name, 40)
                    else Box(Modifier.size(40.dp).clip(RoundedCornerShape(HRadius.control)).background(Color(if (p.colorArgb == 0L) SpaceColors[0] else p.colorArgb).copy(alpha = 0.2f)), contentAlignment = Alignment.Center) { Text(p.emoji.ifBlank { p.name.take(1).uppercase() }, fontSize = 20.sp) }
''')
sub(U,'bookmarks", Modifier','bookmarks · ${state.history.count { it.profileId == p.id }} history", Modifier')
sub(U,'                            DropdownMenuItem({ Text("Rename") }, { menu = false; rename = p.id })\n                            DropdownMenuItem({ Text("Delete") }','''                            DropdownMenuItem({ Text("Rename") }, { menu = false; rename = p.id })
                            DropdownMenuItem({ Text("Icon and colour") }, { menu = false; style = p.id })
                            DropdownMenuItem({ Text("New Space with this Profile") }, { menu = false; vm.createSpace(p.name, if (p.colorArgb == 0L) SpaceColors[0] else p.colorArgb, p.emoji.ifBlank { SpaceEmojis[0] }, p.id) })
                            DropdownMenuItem({ Text("Sign out everywhere (clear cookies)") }, { menu = false; wipe = "cookies:" + p.id })
                            DropdownMenuItem({ Text("Clear history") }, { menu = false; wipe = "history:" + p.id })
                            DropdownMenuItem({ Text("Delete") }''')
sub(U,'    if (add) NameDialog("New Profile"','''    style?.let { id ->
        state.profiles.firstOrNull { it.id == id }?.let { p ->
            val color = if (p.colorArgb == 0L) SpaceColors[0] else p.colorArgb
            AlertDialog(onDismissRequest = { style = null }, title = { Text("Icon and colour") },
                text = { Column(verticalArrangement = Arrangement.spacedBy(HSpace.x3)) {
                    ColorRow(color) { vm.setProfileLook(id, p.emoji, it) }
                    EmojiRow(p.emoji) { vm.setProfileLook(id, it, color) }
                    CustomLook(p.emoji, color) { e, c -> vm.setProfileLook(id, e, c) }
                } },
                confirmButton = { TextButton({ style = null }) { Text("Done") } },
                dismissButton = { TextButton({ vm.setProfileLook(id, "", 0L); style = null }) { Text("Reset") } })
        }
    }
    wipe?.let { w ->
        val id = w.substringAfter(':'); val cookies = w.startsWith("cookies")
        ConfirmDialog(if (cookies) "Clear cookies?" else "Clear history?", if (cookies) "You'll be signed out of sites in this Profile." else "This Profile's browsing history will be removed.", "Clear", { wipe = null }) {
            if (cookies) vm.clearCookies(id) else vm.clearProfileHistory(id)
        }
    }
    if (add) NameDialog("New Profile"''')
# Air Traffic Control
sub(U,'    var openInNewTab by remember { mutableStateOf(false) }\n','''    var openInNewTab by remember { mutableStateOf(false) }
    var test by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<String?>(null) }
''')
sub(U,'        item {\n            HCard {\n                Text("Add routing rule"','''        item {
            HCard {
                Text("Test a link", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(test, { test = it }, Modifier.fillMaxWidth(), label = { Text("Paste a link or domain") }, singleLine = true)
                if (test.isNotBlank()) {
                    val url = if ("://" in test) test.trim() else "https://" + test.trim()
                    val d = com.thebrowser.core.atc.AirTrafficControl.decide(url, state.rules, state.spaces, state.activeSpaceId)
                    Text(when {
                        !state.settings.atcEnabled -> "Routing is off, so it opens where you are."
                        d is com.thebrowser.core.atc.AtcDecision.Route -> "Goes to ${d.space.emoji} ${d.space.name} (rule: ${d.rule.pattern})" + if (d.needsProfileConsent) ", after asking you" else ""
                        else -> "No routing: opens where you are."
                    }, Modifier.padding(top = HSpace.x2))
                }
            }
        }
        item {
            HCard {
                Text("Add routing rule"''')
sub(U,'            Text("Open in", Modifier','''            state.activeTab?.url?.let { com.thebrowser.core.atc.AirTrafficControl.hostOf(it) }?.let { host ->
                TextButton({ pattern = host.removePrefix("www.") }) { Text("Use current site: ${host.removePrefix("www.")}") }
            }
            Text("Open in", Modifier''')
sub(U,'supportingText = { Text("example.com (also www.) · *.example.com (subdomains) · *example.com (both)") },','supportingText = { Text("example.com · *.example.com (subdomains) · example.com/path (one section). Top rule wins.") },')
sub(U,'                    IconButton({ vm.deleteRule(r.id) })','''                    Column {
                        IconButton({ vm.moveRule(r.id, -1) }) { Icon(Icons.Default.KeyboardArrowUp, "Higher priority") }
                        IconButton({ vm.moveRule(r.id, 1) }) { Icon(Icons.Default.KeyboardArrowDown, "Lower priority") }
                    }
                    IconButton({ editing = r.id }) { Icon(Icons.Default.Edit, "Edit rule") }
                    IconButton({ vm.deleteRule(r.id) })''')
s=open(U).read()
i=s.index('fun RulesList('); j=s.index('    LazyColumn(',i)
s=s[:j]+'''    state.rules.firstOrNull { it.id == editing }?.let { r ->
        var text by remember(r.id) { mutableStateOf(r.pattern) }
        var space by remember(r.id) { mutableStateOf(r.spaceId) }
        AlertDialog(onDismissRequest = { editing = null }, title = { Text("Edit rule") },
            text = { Column {
                OutlinedTextField(text, { text = it }, label = { Text("Pattern") }, singleLine = true)
                if (!r.exception) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                    state.spaces.forEach { sp -> HChip(space == sp.id, { space = sp.id }, { Text("${sp.emoji} ${sp.name}") }) }
                }
            } },
            confirmButton = { TextButton({ vm.editRule(r.id, text, space); editing = null }) { Text("Save") } },
            dismissButton = { TextButton({ editing = null }) { Text("Cancel") } })
    }
'''+s[j:]
s+='''
@Composable
private fun ConfirmDialog(title: String, body: String, action: String, onClose: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(onDismissRequest = onClose, title = { Text(title) }, text = { Text(body) },
        confirmButton = { TextButton({ onConfirm(); onClose() }) { Text(action) } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } })
}

/** Any emoji, plus any colour as a hex code. */
@Composable
private fun CustomLook(emoji: String, color: Long, onChange: (String, Long) -> Unit) {
    var hex by remember(color) { mutableStateOf("%06X".format(color and 0xFFFFFF)) }
    Row(horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        OutlinedTextField(emoji, { onChange(it.take(8), color) }, Modifier.weight(1f), label = { Text("Any emoji") }, singleLine = true)
        OutlinedTextField(hex, { v ->
            hex = v.removePrefix("#").take(6)
            if (hex.length == 6) hex.toLongOrNull(16)?.let { onChange(emoji, 0xFF000000L or it) }
        }, Modifier.weight(1f), label = { Text("Colour hex") }, singleLine = true)
    }
}
'''
open(U,'w').write(s)
