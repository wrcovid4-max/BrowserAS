package com.thebrowser.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.window.core.layout.WindowSizeClass
import androidx.core.net.toUri
import kotlin.math.abs
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.BrowserViewModel
import com.thebrowser.ManageSection
import com.thebrowser.core.model.Tab
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@Composable
fun BrowserApp(vm: BrowserViewModel) {
    val st by vm.state.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalProgressBarColor provides progressBarColorOf(st.settings.progressBarColor)) { BrowserAppContent(vm) }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BrowserAppContent(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackBarState = remember { SnackbarHostState() }
    val rootView = androidx.compose.ui.platform.LocalView.current
    val keepAwake = state.settings.agent.keepScreenOn && vm.agents.activity != null
    DisposableEffect(keepAwake) { rootView.keepScreenOn = keepAwake; onDispose { rootView.keepScreenOn = false } }
    LaunchedEffect(vm.message) {
        vm.message?.let { snackBarState.showSnackbar(it); vm.message = null }
    }

    BackHandler(enabled = vm.toolbarEditing) { vm.endToolbarEdit() }
    BackHandler(enabled = vm.siteInfoOpen || vm.reader != null || vm.manage != null || vm.commandBarOpen || vm.findOpen || vm.geminiOpen) {
        when {
            vm.siteInfoOpen -> vm.siteInfoOpen = false
            vm.reader != null -> vm.reader = null
            vm.manage != null -> vm.manage = null
            vm.commandBarOpen -> vm.commandBarOpen = false
            vm.findOpen -> vm.findOpen = false
            else -> vm.geminiOpen = false
        }
    }
    BackHandler(enabled = vm.activeSession()?.canGoBack == true && vm.reader == null && vm.manage == null && !vm.commandBarOpen && !vm.geminiOpen) {
        vm.back()
    }

    // Full screen while scrolling (Appearance): bars go away on scroll down and come back on scroll up.
    val chromeShown = !(state.settings.immersiveScroll && vm.chromeHidden) && !vm.docsTyping
    val hostView = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(chromeShown) {
        var c: android.content.Context = hostView.context
        while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
        (c as? android.app.Activity)?.window?.let { w ->
            val ctl = androidx.core.view.WindowCompat.getInsetsController(w, hostView)
            ctl.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (chromeShown) ctl.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) else ctl.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }
    LaunchedEffect(state.settings.immersiveScroll, state.activeTab?.id, vm.commandBarOpen, vm.manage) { vm.chromeHidden = false }
    // Screenshots can be turned off in Settings → Privacy. This also hides the browser in the Recents preview.
    LaunchedEffect(state.settings.allowScreenshots) {
        var c: android.content.Context = hostView.context
        while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
        (c as? android.app.Activity)?.window?.let { w ->
            if (state.settings.allowScreenshots) w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE) else w.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        ThemedBackground(vm, Modifier.matchParentSize())
        Box(Modifier.fillMaxSize()) {
            // Window size class (Material adaptive): expanded width = tablet / desktop / unfolded foldable.
            val wide = currentWindowAdaptiveInfoV2().windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
            if (vm.standalone) {
                Column(Modifier.fillMaxSize()) {
                    val tab = state.activeTab
                    if (tab == null || tab.url.isBlank()) StartPage(vm) else WebHost(vm, tab)
                }
            } else if (wide) {
                Row(Modifier.fillMaxSize()) {
                    if (vm.sidebarVisible) {
                        Sidebar(vm, compact = state.settings.sidebarCompact, onNavigate = {})
                    }
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        val barAtBottom = state.settings.searchBarPosition == "bottom"
                        if (chromeShown) {
                            if (state.settings.tabLayout == "horizontal") TabStrip(vm)
                            if (!barAtBottom) TopBar(vm, wide = true, atBottom = false, onMenu = { vm.sidebarVisible = !vm.sidebarVisible })
                        }
                        WebArea(vm, wide = true, modifier = Modifier.weight(1f))
                        if (chromeShown && barAtBottom) TopBar(vm, wide = true, atBottom = true, onMenu = { vm.sidebarVisible = !vm.sidebarVisible })
                    }
                    if (vm.geminiOpen) {
                        Box(Modifier.width(380.dp).fillMaxHeight()) { GeminiPanel(vm) }
                    }
                }
            } else {
                val drawer = rememberDrawerState(DrawerValue.Closed)
                val scope = rememberCoroutineScope()
                ModalNavigationDrawer(
                    drawerState = drawer,
                    gesturesEnabled = drawer.currentValue == DrawerValue.Open, // closing by swipe only; opening needs the button or the edge handle below
                    drawerContent = {
                        ModalDrawerSheet(Modifier.width(300.dp)) {
                            Sidebar(vm, compact = false, onNavigate = { scope.launch { drawer.close() } }, onClose = { scope.launch { drawer.close() } })
                        }
                    },
                ) {
                    Box(Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize()) {
                            val barAtBottom = state.settings.searchBarPosition == "bottom"
                            androidx.compose.animation.AnimatedVisibility(chromeShown, enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(120)), exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(80))) {
                                Column {
                                    if (state.settings.tabLayout == "horizontal") TabStrip(vm)
                                    if (!barAtBottom) TopBar(vm, wide = false, atBottom = false, onMenu = { scope.launch { drawer.open() } })
                                }
                            }
                            WebArea(vm, wide = false, modifier = Modifier.weight(1f))
                            if (barAtBottom) androidx.compose.animation.AnimatedVisibility(chromeShown, enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(120)), exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(80))) {
                                TopBar(vm, wide = false, atBottom = true, onMenu = { scope.launch { drawer.open() } })
                            }
                        }
                        // Deliberate gesture only: a firm swipe right from the left edge opens the sidebar.
                        Box(Modifier.align(Alignment.CenterStart).width(18.dp).fillMaxHeight(0.5f).edgeSwipeToOpen { scope.launch { drawer.open() } })
                    }
                }
                if (vm.geminiOpen) {
                    ModalBottomSheet(onDismissRequest = { vm.geminiOpen = false }) {
                        Box(Modifier.fillMaxWidth().heightIn(min = 420.dp, max = 640.dp)) { GeminiPanel(vm) }
                    }
                }
            }
        }

        if (vm.hideMode) HideItemsBar(vm, Modifier.align(Alignment.BottomCenter))
        else SnackbarHost(snackBarState, Modifier.align(Alignment.BottomCenter).padding(16.dp))

        vm.pdfFile?.let { com.thebrowser.pdf.PdfViewerDialog(vm, it) }
        AgentDock(vm)
        AgentBanner(vm)
        vm.customView?.let { FullscreenVideo(vm, it) }
        // Address editing is inline in the toolbar; tapping the field no longer opens a modal.
        MiniPlayerBar(vm, Modifier.align(Alignment.BottomCenter).padding(bottom = 84.dp, start = 12.dp, end = 12.dp))
        if (vm.tabSwitcherOpen) TabSwitcher(vm)
        if (vm.shortcutsOpen) ShortcutsSheet { vm.shortcutsOpen = false }
        vm.permissionPrompt?.let { PermissionDialog(it) }
        if (vm.siteInfoOpen) SiteInfoSheet(vm)
        vm.savePrompt?.let { SavePasswordDialog(vm, it) }
        vm.downloadWarning?.let { DownloadWarningDialog(vm, it) }
        if (vm.fillChoices.isNotEmpty()) FillChooserDialog(vm, vm.fillChoices)
        vm.extensionToApprove?.let { ExtensionApprovalDialog(vm, it) }
        vm.manage?.let { if (it == ManageSection.Recap) RecapCenter(vm) else ManagePanel(vm, it) }
        if (vm.ordersOpen) OrdersScreen(vm)
        TrackOrderDialog(vm)
        AppLinkDialog(vm)
        FolderImportDialog(vm)
        vm.reader?.let { ReaderDialog(vm, it) }
        vm.linkMenu?.let { LinkMenuDialog(vm, it) }
        vm.floating?.let { FloatingWindow(vm, it) }
        vm.organize?.let { OrganizeDialog(vm, it) }
        vm.imageMenu?.let { ImageMenuDialog(vm, it) }
        vm.groupShare?.let { GroupShareDialog(vm, it) }
        vm.groupImport?.let { GroupImportDialog(vm, it) }
        vm.writing?.let { WritingDialog(vm, it) }
        vm.linkPreview?.let { LinkPreviewOverlay(vm, it) }
        vm.routePrompt?.let { RoutePromptDialog(vm, it) }
        vm.boostHost?.let { BoostDialog(vm, it) }
        if (vm.skillsOpen) SkillsDialog(vm)
        vm.pendingSend?.let { ConsentDialog(vm, it) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TopBar(vm: BrowserViewModel, wide: Boolean, atBottom: Boolean, onMenu: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val tab = state.activeTab
    val id = tab?.id
    val loading = id != null && (vm.progress[id] ?: 100) < 100
    var menu by remember { mutableStateOf(false) }
    val pdfPicker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { u -> u?.let(vm::openPdfUri) }
    val hasPage = tab != null && tab.url.isNotBlank()
    val tabCount = state.tabs.count { it.spaceId == state.activeSpaceId }

    // Search bar style: standard | compact (slim, no colour) | compact_color (slim, takes the colour of the page).
    val style = state.settings.searchBarStyle
    val compact = style != "standard"
    // Keep the bar in step with the page while it scrolls or repaints (a tiny 48-pixel look at the page edge, on this device only).
    LaunchedEffect(id, style, state.settings.searchBarPosition, hasPage) {
        if (style == "compact_color" && id != null && hasPage) while (true) { vm.refreshPageColor(); kotlinx.coroutines.delay(2500) }
    }
    val pageArgb = if (style == "compact_color" && id != null && hasPage) vm.pageColors[id] else null
    val themeBg = MaterialTheme.colorScheme.background
    val barBg by androidx.compose.animation.animateColorAsState(pageArgb?.let { androidx.compose.ui.graphics.Color(it) } ?: themeBg, androidx.compose.animation.core.tween(250), label = "barBg")
    val fg: androidx.compose.ui.graphics.Color? = pageArgb?.let { if (com.thebrowser.core.util.CssColor.isLight(it)) androidx.compose.ui.graphics.Color(0xFF1B1B1F) else androidx.compose.ui.graphics.Color.White }

    val progressRow: @Composable () -> Unit = {
        Box(Modifier.fillMaxWidth().height(if (compact) 4.dp else 10.dp), contentAlignment = Alignment.Center) {
            if (loading && !(state.settings.progressStyle != "bar" && vm.loadingCoverVisible)) PageLoadBar((vm.progress[id] ?: 0) / 100f)
            else HorizontalDivider(color = fg?.copy(alpha = 0.2f) ?: MaterialTheme.colorScheme.outlineVariant)
        }
    }

    // Compact = a floating oval over the page. Its strip stays see-through; only the oval takes the page's colour.
    Surface(color = if (compact) androidx.compose.ui.graphics.Color.Transparent else barBg, contentColor = if (compact) contentColorFor(themeBg) else (fg ?: contentColorFor(themeBg))) {
        val hide = state.settings.toolbarHidden
        Column {
            if (atBottom) { progressRow(); if (vm.findOpen) FindBar(vm) }
            if (compact) {
                val extras = state.settings.compactBarButtons
                val capFill = pageArgb?.let { androidx.compose.ui.graphics.Color(it) } ?: MaterialTheme.colorScheme.surfaceContainerHigh
                Row(Modifier.fillMaxWidth().padding(horizontal = HSpace.x2, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if ("sidebar" in extras) IconButton(onClick = onMenu, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.Menu, "Sidebar") }
                    if ("home" in extras) IconButton(onClick = vm::goHome, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.Home, "Home") }
                    if ("back" in extras) IconButton(onClick = vm::back, enabled = id != null && vm.canBack[id] == true, modifier = Modifier.size(40.dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                    if ("forward" in extras) IconButton(onClick = vm::forward, enabled = id != null && vm.canForward[id] == true, modifier = Modifier.size(40.dp)) { Icon(Icons.AutoMirrored.Filled.ArrowForward, "Forward") }
                    Surface(
                        modifier = Modifier.weight(1f).widthIn(min = 112.dp), shape = androidx.compose.foundation.shape.CircleShape,
                        color = capFill, contentColor = fg ?: MaterialTheme.colorScheme.onSurface, shadowElevation = 6.dp,
                    ) {
                        Row(Modifier.padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            AddressField(vm, tab, hasPage, loading, Modifier.weight(1f), compact = true, fg = fg)
                            // The menu always stays, so settings and the rest of the browser are never out of reach.
                            Box {
                                IconButton(onClick = { menu = true }, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.MoreVert, "More") }
                                if (menu) PageMenu(vm, wide, tab, loading, pdfOpen = { pdfPicker.launch(arrayOf("application/pdf")) }, onDismiss = { menu = false })
                            }
                        }
                    }
                    if ("tabs" in extras) TabCounter(tabCount) { vm.captureThumbs(); vm.tabSwitcherOpen = true }
                    if ("bookmark" in extras) IconButton(onClick = vm::toggleBookmark, enabled = hasPage, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.Star, "Bookmark", tint = if (vm.isBookmarked(tab)) MaterialTheme.colorScheme.primary else LocalContentColor.current.copy(alpha = 0.7f))
                    }
                }
            } else if (wide) {
                Row(Modifier.fillMaxWidth().padding(horizontal = HSpace.x1, vertical = HSpace.x1), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onMenu) { Icon(Icons.Default.Menu, "Sidebar") }
                    if ("home" !in hide) IconButton(onClick = vm::goHome, modifier = Modifier.size(HSize.touch)) { Icon(Icons.Default.Home, "Home", Modifier.size(HSize.icon)) }
                    if ("back_forward" !in hide) {
                        IconButton(onClick = vm::back, enabled = id != null && vm.canBack[id] == true) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                        IconButton(onClick = vm::forward, enabled = id != null && vm.canForward[id] == true) { Icon(Icons.AutoMirrored.Filled.ArrowForward, "Forward") }
                    }
                    AddressField(vm, tab, hasPage, loading, Modifier.weight(1f).widthIn(min = 112.dp))
                        Text(vm.engine.displayName.substringBefore(" ·").ifBlank { "Chromium" }, style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = HSpace.x2), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if ("ai" !in hide) IconButton(onClick = { vm.geminiOpen = !vm.geminiOpen }) { Text("AI", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                        if ("bookmark" !in hide) IconButton(onClick = vm::toggleBookmark, enabled = hasPage) {
                            Icon(Icons.Default.Star, "Bookmark", tint = if (vm.isBookmarked(tab)) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                        }
                    TabCounter(tabCount) { vm.captureThumbs(); vm.tabSwitcherOpen = true }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                        if (menu) PageMenu(vm, true, tab, loading, pdfOpen = { pdfPicker.launch(arrayOf("application/pdf")) }, onDismiss = { menu = false })
                    }
                }
            } else {
                val commands = rememberToolbarCommands(vm, state, tab, loading, hasPage, { pdfPicker.launch(arrayOf("application/pdf")) }, onMenu)
                PhoneToolbarRow(
                    vm, state, tab, loading, tabCount, commands,
                    address = { AddressField(vm, tab, hasPage, loading, Modifier.weight(1f).widthIn(min = 112.dp)) },
                    moreButton = {
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                            if (menu) PageMenu(vm, wide, tab, loading, pdfOpen = { pdfPicker.launch(arrayOf("application/pdf")) }, onDismiss = { menu = false })
                        }
                    },
                )
            }
            if (!compact && "speed" !in state.settings.toolbarHidden) vm.netSpeed.label?.let { l ->
                Text(l, Modifier.fillMaxWidth().springClickable(onClick = vm.netSpeed::retest).padding(bottom = 2.dp), fontSize = 11.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!atBottom) { progressRow(); if (vm.findOpen) FindBar(vm) }
        }
    }
}

/** Address field: shows the site, security state and reload/stop; tapping it opens the command bar (URL, search and all commands). */
@Composable
private fun AddressField(vm: BrowserViewModel, tab: Tab?, hasPage: Boolean, loading: Boolean, modifier: Modifier, compact: Boolean = false, fg: androidx.compose.ui.graphics.Color? = null) {
    val cs = MaterialTheme.colorScheme
    val state by vm.state.collectAsStateWithLifecycle()
    var editing by remember(tab?.id) { mutableStateOf(false) }
    // Safari-style: the first tap selects the whole address, a second tap grows the bar into a multi-line editor.
    var expanded by remember(tab?.id) { mutableStateOf(false) }
    val autoExpand = state.settings.features.autoExpandAddressBar
    LaunchedEffect(editing) { if (!editing) expanded = false }   // collapses again when editing is finished
    var address by remember(tab?.id, tab?.url) { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(tab?.url.orEmpty())) }
    val focus = remember { FocusRequester() }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(vm.commandBarOpen, tab?.id, tab?.url) {
        if (vm.commandBarOpen) { val current = tab?.url.orEmpty(); address = androidx.compose.ui.text.input.TextFieldValue(current, selection = androidx.compose.ui.text.TextRange(0, current.length)); editing = true } else editing = false
    }
    // Wait until BasicTextField is composed before requesting focus; otherwise the first tap can be lost.
    LaunchedEffect(editing) {
        if (editing) {
            withFrameNanos { }
            runCatching { focus.requestFocus() }
            keyboard?.show()
        }
    }
    Surface(onClick = { vm.commandBarOpen = true }, modifier = modifier.animateContentSize(androidx.compose.animation.core.tween(220)).heightIn(min = if (compact) 40.dp else HSize.touch), shape = if (expanded) androidx.compose.foundation.shape.RoundedCornerShape(HRadius.card) else if (compact) androidx.compose.foundation.shape.CircleShape else androidx.compose.foundation.shape.RoundedCornerShape(HRadius.control), color = if (compact) androidx.compose.ui.graphics.Color.Transparent else cs.surfaceVariant) {
        Row(Modifier.padding(start = HSpace.x3), verticalAlignment = Alignment.CenterVertically) {
            if (hasPage && !editing) {
                val secure = tab?.url?.startsWith("https://") == true
                Icon(if (secure) Icons.Default.Lock else Icons.Default.Warning, if (secure) "Secure connection. Tap for site details" else "Not secure. Tap for site details",
                    Modifier.size(18.dp).springClickable { vm.siteInfoOpen = true }, tint = if (secure) (fg?.copy(alpha = 0.75f) ?: cs.onSurfaceVariant) else cs.error)
                Spacer(Modifier.width(HSpace.x2))
            }
            if (tab?.isPrivate == true && !editing) { Text("Private", style = MaterialTheme.typography.labelMedium, color = cs.primary); Spacer(Modifier.width(HSpace.x2)) }
            if (editing) {
                androidx.compose.foundation.text.BasicTextField(
                    value = address,
                    // Pasting or typing something long opens the editor by itself (if that setting is on); selection and cursor are kept as they are.
                    onValueChange = { nv -> if (autoExpand && nv.text != address.text && nv.text.length >= 60) expanded = true; address = nv },
                    modifier = Modifier.weight(1f).focusRequester(focus).onTapObserved { if (!expanded) expanded = true },
                    singleLine = !expanded, minLines = if (expanded) 3 else 1, maxLines = if (expanded) 7 else 1,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = (fg ?: cs.onSurface)),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Go),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = {
                        if (address.text.isNotBlank()) vm.navigate(address.text)
                        vm.commandBarOpen = false; editing = false; focusManager.clearFocus()
                    }),
                    decorationBox = { inner -> Box { if (address.text.isBlank()) Text("Search", color = (fg?.copy(alpha = 0.75f) ?: cs.onSurfaceVariant), style = MaterialTheme.typography.bodyLarge, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis); inner() } },
                )
                // Voice search: the recognized words are put in the address box so they can be corrected before searching.
                val speech = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
                    val said = r.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                    if (!said.isNullOrBlank()) { address = androidx.compose.ui.text.input.TextFieldValue(said, selection = androidx.compose.ui.text.TextRange(said.length)); runCatching { focus.requestFocus() } }
                }
                                TextButton(onClick = {
                    val i = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Say what to search for")
                    runCatching { speech.launch(i) }.onFailure { vm.message = "No speech recognition app is available on this phone." }
                }, modifier = Modifier.size(36.dp), contentPadding = PaddingValues(0.dp)) { Text("🎤") }
                IconButton(onClick = { address = androidx.compose.ui.text.input.TextFieldValue(""); focus.requestFocus(); keyboard?.show() }, modifier = Modifier.size(36.dp)) { Icon(Icons.Default.Close, "Clear address") }
            } else {
                Column(Modifier.weight(1f)) {
                    if (hasPage) Text(
                        // Site name (etc.com), not the full address or a leading "www."; tapping still opens the full URL for editing.
                        tab?.url.orEmpty().let { u -> runCatching { u.toUri().host }.getOrNull()?.removePrefix("www.")?.takeIf { it.isNotBlank() } ?: u },
                        Modifier.fillMaxWidth(), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyLarge, color = fg ?: cs.onSurface,
                    ) else Text(
                        "Search", Modifier.fillMaxWidth(), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium, color = (fg?.copy(alpha = 0.75f) ?: cs.onSurfaceVariant),
                    )
                }
            }
            if (vm.canFill(tab)) IconButton(onClick = vm::fillCurrentPage, Modifier.size(40.dp)) { Icon(Icons.Default.Person, "Fill saved login", Modifier.size(HSize.icon)) }
            if (!editing) IconButton(onClick = { if (loading) vm.stopLoading() else vm.reload() }, modifier = Modifier.size(HSize.touch), enabled = hasPage) {
                Icon(if (loading) Icons.Default.Close else Icons.Default.Refresh, if (loading) "Stop" else "Reload", Modifier.size(HSize.icon))
            }
        }
    }
}

@Composable
internal fun TabCounter(count: Int, onClick: () -> Unit) {
    Box(
        Modifier.size(HSize.touch).clip(androidx.compose.foundation.shape.RoundedCornerShape(HRadius.control)).springClickable(onClick = onClick)
            .semantics { contentDescription = "$count tabs. Open tab switcher" },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(24.dp).border(1.5.dp, LocalContentColor.current, androidx.compose.foundation.shape.RoundedCornerShape(7.dp)), contentAlignment = Alignment.Center) {
            Text("$count", style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp))
        }
    }
}

@Composable
private fun FindBar(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val colours = FindJs.coloursFor(state.settings.findColor)
    var q by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf("") }
    fun run(js: String) = vm.activeSession()?.evaluate(js) { r -> summary = FindJs.summary(r) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(q, { q = it; run(FindJs.search(it, colours)) },
            Modifier.weight(1f), singleLine = true, placeholder = { Text("Find in page") },
            trailingIcon = { if (summary.isNotEmpty()) Text(summary, fontSize = 12.sp, modifier = Modifier.padding(end = 8.dp)) })
        IconButton({ run(FindJs.step(false)) }) { Icon(Icons.Default.KeyboardArrowUp, "Previous") }
        IconButton({ run(FindJs.step(true)) }) { Icon(Icons.Default.KeyboardArrowDown, "Next") }
        IconButton({ vm.activeSession()?.evaluate(FindJs.clear()) { }; vm.findOpen = false }) { Icon(Icons.Default.Close, "Close") }
    }
}

@Composable
private fun WebArea(vm: BrowserViewModel, wide: Boolean, modifier: Modifier) {
    val state by vm.state.collectAsStateWithLifecycle()
    val tab = state.activeTab
    val split = if (wide) state.tabs.firstOrNull { it.id == state.splitTabId && it.id != tab?.id } else null
    Row(modifier.fillMaxWidth()) {
        Box(Modifier.weight(1f).fillMaxHeight()) {
            val showStart = tab == null || tab.url.isBlank()
            // Smooth Home -> results: the start page fades out while a themed cover fades in, so the empty
            // web view (black until its first paint) is never visible. The cover lifts once the page has begun to draw.
            var cover by remember { mutableStateOf(false) }
            var prev by remember { mutableStateOf(showStart to tab?.id) }
            val tabKey = tab?.id
            var coverSince by remember { mutableStateOf(0L) }
            LaunchedEffect(showStart, tabKey) {
                if (prev.first && !showStart && prev.second == tabKey) {
                    coverSince = System.currentTimeMillis()
                    tabKey?.let { vm.progress[it] = 0 } // a stale 100% from the last page would lift the screen at once
                    cover = true
                }
                prev = showStart to tabKey
            }
            val prog = tabKey?.let { vm.progress[it] } ?: 0
            LaunchedEffect(cover) { if (cover) { kotlinx.coroutines.delay(6.seconds); cover = false } } // safety net
            LaunchedEffect(cover, prog >= 45) {
                if (cover && prog >= 45) {
                    val shown = System.currentTimeMillis() - coverSince
                    kotlinx.coroutines.delay(maxOf(1600L - shown, 0L).milliseconds + 300.milliseconds) // long enough to read the fact
                    cover = false
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = showStart,
                enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)),
                exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180)) + androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(180), targetScale = 0.98f),
            ) { StartPage(vm) }
            if (!showStart) {
                tab?.let { activeTab ->
                    if (activeTab.isPrivate && vm.privateLocked) PrivateLockScreen(vm)
                    else {
                        WebHost(vm, activeTab)
                        vm.securityBlocks[activeTab.id]?.let { SecurityInterstitial(vm, activeTab.id, it) } // covers the page; the engine call stays pending until you choose
                    }
                }
            }
            LoadingCover(vm, cover)
        }
        if (split != null) {
            Spacer(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)))
            Box(Modifier.weight(1f).fillMaxHeight()) {
                Column {
                    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 12.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(split.displayTitle, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                        IconButton({ vm.setSplit(null) }, Modifier.size(28.dp)) { Icon(Icons.Default.Close, "Close split", Modifier.size(16.dp)) }
                    }
                    WebHost(vm, split)
                }
            }
        }
    }
}

/** Themed placeholder shown while a page from the start page is still starting; fades in quickly and out slowly. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LoadingCover(vm: BrowserViewModel, visible: Boolean) {
    val state by vm.state.collectAsStateWithLifecycle()
    SideEffect { vm.loadingCoverVisible = visible }
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(160)),
        exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(320)),
    ) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
            ThemedBackground(vm, Modifier.matchParentSize())
            val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "cover")
            val a by pulse.animateFloat(
                initialValue = 0.45f, targetValue = 1f,
                animationSpec = androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(700, easing = androidx.compose.animation.core.FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse),
                label = "pulse",
            )
            val circle = state.settings.progressStyle == "circle"
            val pct = (vm.progress[state.activeTabId] ?: 0) / 100f
            val fill = state.settings.progressStyle == "fill"
            val context = LocalContext.current
            val fillStart = remember { logoFillStart(context) }
            // The cover lifts once the page is 45% loaded, so the logo is full by then.
            val fillTarget = if (pct >= 0.45f) 1f else fillStart + (1f - fillStart) * (pct / 0.45f) * 0.85f
            val level = remember { androidx.compose.animation.core.Animatable(fillStart) }
            LaunchedEffect(fillTarget) { if (fillTarget > level.value) level.animateTo(fillTarget, androidx.compose.animation.core.tween(700)) }
            Box(contentAlignment = Alignment.Center) {
                // Circle style: a wavy Material 3 Expressive circle runs around the logo and the fun fact.
                if (circle) CircularWavyProgressIndicator(
                    progress = { pct.coerceIn(0.04f, 1f) }, modifier = Modifier.size(300.dp),
                    color = LocalProgressBarColor.current.let { if (it == androidx.compose.ui.graphics.Color.Unspecified) MaterialTheme.colorScheme.primary else it },
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = if (circle) 210.dp else 320.dp).padding(horizontal = if (circle) 0.dp else 32.dp)) {
                    if (fill) LogoFill(level.value, 160.dp, useAppIcon = state.settings.fillUsesAppIcon)
                    else androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.thebrowser.R.drawable.ic_hydrogen_mark), null, Modifier.size(56.dp).graphicsLayer { alpha = a })
                    if (state.settings.funFacts) {
                        val fact = remember { FunFacts.random(state.settings.funFactsAllTopics) }
                        Spacer(Modifier.height(if (circle) 12.dp else 18.dp))
                        Text("Did you know?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(fact, style = if (circle) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = if (circle) 6 else Int.MAX_VALUE)
                    }
                }
            }
        }
    }
}

@Composable
private fun WebHost(vm: BrowserViewModel, tab: Tab) {
    val context = LocalContext.current
    // Re-keyed on space so a tab moved to another Profile gets a fresh engine session.
    key(tab.id, tab.spaceId) {
        val session = remember(vm.sessionEpoch) { vm.sessionFor(context, tab) }
        DisposableEffect(session) {
            session.resume()
            onDispose { }
        }
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                (session.view.parent as? android.view.ViewGroup)?.removeView(session.view)
                // Keep gesture tracking lightweight; page scrolling stays entirely in the rendering engine.
                session.view.overScrollMode = android.view.View.OVER_SCROLL_NEVER // no stretch/glow redraw while scrolling
                session.view.setOnScrollChangeListener { _, _, y, _, oy ->
                    val st = vm.state.value.settings
                    if (!st.immersiveScroll) { if (vm.chromeHidden) vm.chromeHidden = false }
                    else if (System.currentTimeMillis() - vm.chromeToggledAt > 450) { // ignore the content shift caused by the bars moving
                        val dy = y - oy
                        val want = when { y <= 8 -> false; dy > 14 -> true; dy < -14 -> false; else -> vm.chromeHidden }
                        if (want != vm.chromeHidden) { vm.chromeHidden = want; vm.chromeToggledAt = System.currentTimeMillis() }
                    }
                }
                var maxFingers = 0
                var gestureStart = 0L
                var startX = 0f
                var startY = 0f
                var moved = false
                var gestureMode = "off"
                // Pinch-in to summarise: only when the person chose "Pinch in" in Settings. It shares the touch with the page's own zoom.
                var pinchTotal = 1f
                val pinch = android.view.ScaleGestureDetector(session.view.context, object : android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    override fun onScale(d: android.view.ScaleGestureDetector): Boolean { pinchTotal *= d.scaleFactor; return false }
                    override fun onScaleEnd(d: android.view.ScaleGestureDetector) { if (pinchTotal < 0.7f) vm.summarisePageNow(); pinchTotal = 1f }
                })
                // Trackpad swipes go back and forward, but only once the page itself can't scroll that way.
                val swipe = com.thebrowser.core.features.SwipeNav(4f)
                val fingerSwipe = com.thebrowser.core.features.SwipeNav(session.view.resources.displayMetrics.density * 90f)
                fun navigateBySwipe(go: com.thebrowser.core.features.SwipeNav.Go?) {
                    if (go == com.thebrowser.core.features.SwipeNav.Go.Back && session.canGoBack) session.goBack()
                    if (go == com.thebrowser.core.features.SwipeNav.Go.Forward && session.canGoForward) session.goForward()
                }
                session.view.setOnGenericMotionListener { view, event ->
                    if (event.actionMasked == android.view.MotionEvent.ACTION_SCROLL && vm.state.value.settings.features.trackpadGestures) {
                        val h = event.getAxisValue(android.view.MotionEvent.AXIS_HSCROLL)
                        val v = event.getAxisValue(android.view.MotionEvent.AXIS_VSCROLL)
                        if (abs(h) > abs(v) && !view.canScrollHorizontally(if (h < 0) -1 else 1)) navigateBySwipe(swipe.add(h, event.eventTime))
                    }
                    false
                }
                var lastX = 0f
                var lastY = 0f
                session.view.setOnTouchListener { view, event ->
                    // Android 14 and later report a two-finger trackpad swipe as a touch marked as such.
                    if (android.os.Build.VERSION.SDK_INT >= 34 && event.classification == android.view.MotionEvent.CLASSIFICATION_TWO_FINGER_SWIPE &&
                        vm.state.value.settings.features.trackpadGestures) {
                        if (event.actionMasked == android.view.MotionEvent.ACTION_MOVE) {
                            val dx = event.x - lastX
                            if (abs(dx) > abs(event.y - lastY) && !view.canScrollHorizontally(if (dx > 0) -1 else 1)) navigateBySwipe(fingerSwipe.add(-dx, event.eventTime))
                        }
                        lastX = event.x
                        lastY = event.y
                    }
                    if (vm.state.value.settings.summaryGesture == "pinch") pinch.onTouchEvent(event)
                    when (event.actionMasked) {
                        android.view.MotionEvent.ACTION_DOWN -> {
                            vm.hub.onHumanInteraction()
                            gestureMode = vm.state.value.settings.summaryGesture
                            pinchTotal = 1f
                            maxFingers = 1
                            gestureStart = event.eventTime
                            startX = event.x
                            startY = event.y
                            moved = false
                        }
                        android.view.MotionEvent.ACTION_POINTER_DOWN -> if (gestureMode != "off") maxFingers = maxOf(maxFingers, event.pointerCount)
                        android.view.MotionEvent.ACTION_MOVE -> if (gestureMode != "off" && !moved && (abs(event.x - startX) > 40f || abs(event.y - startY) > 40f)) moved = true
                        android.view.MotionEvent.ACTION_UP -> {
                            if (gestureMode != "off") {
                                val held = event.eventTime - gestureStart
                                when (gestureMode) {
                                    "three_tap" -> if (maxFingers == 3 && !moved && held < 400) vm.summarisePageNow()
                                    "two_long" -> if (maxFingers == 2 && !moved && held >= 800) vm.summarisePageNow()
                                }
                            }
                            // Preserve accessibility click semantics for an ordinary single-finger tap.
                            if (!moved && maxFingers == 1) view.performClick()
                            maxFingers = 0
                            gestureMode = "off"
                        }
                    }
                    false
                }
                session.view
            },
            onRelease = { (it.parent as? android.view.ViewGroup)?.removeView(it) },
        )
    }
}

@Composable
private fun StartPage(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val pid = state.activeSpace.profileId
    val favourites = state.bookmarks.filter { it.profileId == pid && it.favourite }
    val recent = state.history.filter { it.profileId == pid }.take(state.settings.recentPagesCount.coerceIn(1, 10))
    val ink = onBackdropColor(vm)   // readable on light or dark custom backgrounds
    // Scrollable, so a long Recent list can always be reached.
    Column(Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(48.dp))
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.thebrowser.R.drawable.ic_hydrogen_mark), "Hydrogen", Modifier.size(110.dp))
        Text("Hydrogen", fontSize = 26.sp, color = ink)
        Text("${state.activeSpace.emoji} ${state.activeSpace.name}", fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(20.dp))
        var homeQuery by remember { mutableStateOf("") }
        val homeFocus = remember { FocusRequester() }
        val homeKeyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
        val homeFocusManager = androidx.compose.ui.platform.LocalFocusManager.current
        // Voice search on Home: the recognized words land in the box so they can be corrected before searching.
        val homeContext = androidx.compose.ui.platform.LocalContext.current
        val homeSpeech = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
            val said = r.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!said.isNullOrBlank()) { homeQuery = said; runCatching { homeFocus.requestFocus() } }
        }
        Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().height(56.dp)) {
            Row(Modifier.padding(start = 18.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, null)
                Spacer(Modifier.width(10.dp))
                androidx.compose.foundation.text.BasicTextField(
                    value = homeQuery,
                    onValueChange = { homeQuery = it },
                    modifier = Modifier.weight(1f).fillMaxHeight().focusRequester(homeFocus),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Go),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = {
                        if (homeQuery.isNotBlank()) vm.navigate(homeQuery.trim())
                        homeQuery = ""
                        homeFocusManager.clearFocus()
                    }),
                    decorationBox = { inner ->
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                            if (homeQuery.isBlank()) Text("Search", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            inner()
                        }
                    },
                )
                if (homeQuery.isNotEmpty()) {
                    IconButton(onClick = { homeQuery = ""; homeFocus.requestFocus(); homeKeyboard?.show() }) {
                        Icon(Icons.Default.Close, "Clear search")
                    }
                }
                IconButton(onClick = {
                    val i = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Say what to search for")
                    runCatching { homeSpeech.launch(i) }.onFailure { vm.message = "No speech recognition app is available on this phone." }
                }) {
                    Icon(MicIcon, "Voice search", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        LaunchedEffect(Unit) { /* Keep the Home Page field ready for direct tapping. */ }
        var newsOpen by remember { mutableStateOf(false) }
        DailyNewsHost(vm, newsOpen, { newsOpen = it }) { url -> vm.navigate(url, inNewTab = true) }
        if (DailyNewsSettings.paper) TextButton({ newsOpen = true }) { Text("📰 Daily Business News", color = ink) }
        if (favourites.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                favourites.take(6).forEach { b -> Column(Modifier.widthIn(max = 88.dp).springClickable { vm.navigate(b.url) }, horizontalAlignment = Alignment.CenterHorizontally) { Icon(Icons.Default.Star, null, tint = MaterialTheme.colorScheme.primary); Text(b.title.ifBlank { b.url }, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp, color = ink) } }
            }
        }
        RecapHomeCards(vm, ink)
        if (recent.isNotEmpty() && state.settings.showRecents) {
            Spacer(Modifier.height(24.dp))
            Row(Modifier.widthIn(max = 520.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Recent", Modifier.weight(1f), fontSize = 12.sp, color = ink.copy(alpha = 0.65f))
                // Hides this list. Turn it back on in Settings → Appearance → Show recent pages on Home.
                IconButton({ vm.updateSettings { it.copy(showRecents = false) } }, Modifier.size(28.dp)) { Icon(Icons.Default.Close, "Hide recent pages", Modifier.size(16.dp), tint = ink.copy(alpha = 0.65f)) }
            }
            recent.forEach { h ->
                Text(h.title.ifBlank { h.url }, Modifier.widthIn(max = 520.dp).fillMaxWidth().springClickable { vm.navigate(h.url) }.padding(vertical = 8.dp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, color = ink)
            }
        }
    }
}


/** Opens the sidebar only after a firm swipe to the right that starts at the screen edge. */
private fun Modifier.edgeSwipeToOpen(open: () -> Unit): Modifier = this.pointerInput(open) {
    var totalDx = 0f
    var triggered = false

    detectDragGestures(
        onDragStart = {
            totalDx = 0f
            triggered = false
        },
        onDragEnd = {
            totalDx = 0f
            triggered = false
        },
        onDragCancel = {
            totalDx = 0f
            triggered = false
        },
        onDrag = { _, dragAmount ->
            if (!triggered) {
                totalDx += dragAmount.x
                if (totalDx > 110f) {
                    triggered = true
                    open()
                }
            }
        }
    )
}


/** Material "mic" glyph (the core icon set doesn't include it). */
private val MicIcon: androidx.compose.ui.graphics.vector.ImageVector by lazy {
    androidx.compose.ui.graphics.vector.ImageVector.Builder(
        name = "Mic", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).addPath(
        pathData = androidx.compose.ui.graphics.vector.PathParser()
            .parsePathString("M12,14c1.66,0 2.99,-1.34 2.99,-3L15,5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3zM17.3,11c0,3 -2.54,5.1 -5.3,5.1S6.7,14 6.7,11L5,11c0,3.41 2.72,6.23 6,6.72L11,21h2v-3.28c3.28,-0.48 6,-3.3 6,-6.72h-1.7z")
            .toNodes(),
        fill = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Black),
    ).build()
}


/** Sees a tap without consuming it, so the text field still places the cursor and keeps its selection. */
private fun Modifier.onTapObserved(onTap: () -> Unit): Modifier = this.pointerInput(onTap) {
    awaitPointerEventScope {
        var downPosition: androidx.compose.ui.geometry.Offset? = null
        while (true) {
            val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
            val change = event.changes.firstOrNull() ?: continue
            if (change.pressed) {
                if (downPosition == null) downPosition = change.position
            } else {
                val start = downPosition
                if (start != null &&
                    (change.position - start).getDistance() < viewConfiguration.touchSlop
                ) onTap()
                downPosition = null
            }
        }
    }
}
