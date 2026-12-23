package dev.artin.silicon.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.artin.silicon.MonitorUiState
import dev.artin.silicon.ProcessExtrasState
import dev.artin.silicon.ProcessUiState
import dev.artin.silicon.core.AccessMode
import dev.artin.silicon.core.AppIconCache
import dev.artin.silicon.core.Fmt
import dev.artin.silicon.data.ProcessExtras
import dev.artin.silicon.data.ProcessInfo
import dev.artin.silicon.data.ProcessOwner
import dev.artin.silicon.ui.components.ActionButton
import dev.artin.silicon.ui.components.ButtonTone
import dev.artin.silicon.ui.components.EmptyState
import dev.artin.silicon.ui.components.IconActionButton
import dev.artin.silicon.ui.components.IconBadge
import dev.artin.silicon.ui.components.Overline
import dev.artin.silicon.ui.components.Panel
import dev.artin.silicon.ui.components.Pill
import dev.artin.silicon.ui.components.ShimmerBox
import dev.artin.silicon.ui.components.InfoRow
import dev.artin.silicon.ui.components.TileBox
import dev.artin.silicon.ui.components.UsageBar
import dev.artin.silicon.ui.icons.SiIcons
import dev.artin.silicon.ui.theme.DataText
import dev.artin.silicon.ui.theme.Metric
import dev.artin.silicon.ui.theme.Space
import dev.artin.silicon.ui.theme.loadColor
import dev.artin.silicon.ui.theme.isDarkUi
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class OwnerFilter(val label: String) { ALL("All"), APPS("Apps"), SYSTEM("System") }

private enum class SortKey(val label: String) { MEMORY("Memory"), CPU("CPU"), NAME("Name"), PID("PID") }

@Composable
fun ProcessesScreen(
    state: ProcessUiState,
    monitor: MonitorUiState,
    onRefresh: () -> Unit,
    onRequestShizuku: () -> Unit,
    onRecheckAccess: () -> Unit,
    onKill: (ProcessInfo) -> Unit,
    modifier: Modifier = Modifier,
    extrasState: ProcessExtrasState = ProcessExtrasState(),
    onLoadExtras: (ProcessInfo) -> Unit = {},
    onClearExtras: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val wideLayout = LocalConfiguration.current.screenWidthDp >= 780
    val ramTotalBytes = monitor.telemetry?.memory?.totalBytes
        ?: monitor.hardware?.ramTotalBytes
        ?: 0L

    var query by rememberSaveable { mutableStateOf("") }
    var filterIndex by rememberSaveable { mutableIntStateOf(0) }
    var sortIndex by rememberSaveable { mutableIntStateOf(0) }
    var ascending by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<ProcessInfo?>(null) }
    var confirmKill by remember { mutableStateOf<ProcessInfo?>(null) }

    val filter = OwnerFilter.entries[filterIndex.coerceIn(0, OwnerFilter.entries.lastIndex)]
    val sort = SortKey.entries[sortIndex.coerceIn(0, SortKey.entries.lastIndex)]

    val counts = remember(state.items) {
        val all = state.items.size
        val apps = state.items.count { it.owner == ProcessOwner.APP }
        intArrayOf(all, apps, all - apps)
    }

    val filtered = remember(state.items, query, filterIndex, sortIndex, ascending) {
        val q = query.trim()
        val base = state.items.filter { p ->
            val ownerOk = when (filter) {
                OwnerFilter.ALL -> true
                OwnerFilter.APPS -> p.owner == ProcessOwner.APP
                OwnerFilter.SYSTEM -> p.owner != ProcessOwner.APP
            }
            val queryOk = q.isEmpty() ||
                p.label.contains(q, ignoreCase = true) ||
                p.name.contains(q, ignoreCase = true) ||
                (p.packageName?.contains(q, ignoreCase = true) == true) ||
                p.pid.toString() == q
            ownerOk && queryOk
        }
        val comparator: Comparator<ProcessInfo> = when (sort) {
            SortKey.MEMORY -> compareBy<ProcessInfo> { it.rssBytes }.thenBy { it.pid }
            SortKey.CPU -> compareBy<ProcessInfo> { it.cpuPercent }.thenBy { it.rssBytes }
            SortKey.NAME -> compareBy<ProcessInfo, String>(String.CASE_INSENSITIVE_ORDER) { it.label }.thenBy { it.pid }
            SortKey.PID -> compareBy<ProcessInfo> { it.pid }
        }
        val ordered = base.sortedWith(comparator)
        if (ascending) ordered else ordered.reversed()
    }

    val now by produceState(initialValue = System.currentTimeMillis(), key1 = state.lastUpdatedMs) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val freshness = if (state.lastUpdatedMs > 0L) {
        Fmt.timeAgo(((now - state.lastUpdatedMs) / 1000L).coerceAtLeast(0L))
    } else "never"

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        // ── Fixed header block ───────────────────────────────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = Space.sm),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Space.gutter),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Overline("Processes")
                        Spacer(Modifier.width(Space.sm))
                        AccessPill(mode = monitor.accessMode)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "What's running",
                        style = MaterialTheme.typography.headlineLarge,
                        color = scheme.onSurface,
                    )
                }
                IconActionButton(
                    icon = SiIcons.RefreshCw,
                    contentDescription = "Refresh process list",
                    onClick = onRefresh,
                    loading = state.refreshing && !state.loading,
                    tint = scheme.primary,
                    container = scheme.primary.copy(alpha = 0.12f),
                    borderColor = scheme.primary.copy(alpha = 0.28f),
                )
            }

            if (monitor.accessMode == AccessMode.LIMITED) {
                Spacer(Modifier.height(Space.md))
                LimitedBanner(
                    shizukuRunning = monitor.shizukuRunning,
                    busy = monitor.accessBusy,
                    onGrant = onRequestShizuku,
                    onRecheck = onRecheckAccess,
                    modifier = Modifier.padding(horizontal = Space.gutter),
                )
            }

            Spacer(Modifier.height(Space.md))
            SearchField(
                query = query,
                onQueryChange = { query = it },
                modifier = Modifier.padding(horizontal = Space.gutter),
            )
            Spacer(Modifier.height(Space.sm))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = Space.gutter),
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OwnerFilter.entries.forEachIndexed { index, item ->
                    FilterPill(
                        label = item.label,
                        count = counts.getOrElse(index) { 0 },
                        selected = index == filterIndex,
                        onClick = { filterIndex = index },
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(start = Space.xs)
                        .width(1.dp)
                        .height(28.dp)
                        .background(scheme.outline.copy(alpha = 0.6f)),
                )
                SortControl(
                    sort = sort,
                    ascending = ascending,
                    onSortSelected = { key ->
                        sortIndex = key.ordinal
                        ascending = key == SortKey.NAME || key == SortKey.PID
                    },
                    onToggleDirection = { ascending = !ascending },
                )
            }
            Spacer(Modifier.height(Space.sm))
            Text(
                text = buildString {
                    append("${filtered.size} of ${state.items.size} processes")
                    append(" · updated $freshness")
                    append(" · ${sort.label.lowercase()} ${if (ascending) "ascending" else "descending"}")
                },
                style = DataText.tiny.copy(fontSize = 10.5.sp),
                color = scheme.onSurfaceVariant.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = Space.gutter),
            )
        }

        // ── Scrollable list / states (two-pane on wide screens) ──────────────
        Box(modifier = Modifier.fillMaxSize()) {
            val listPadding = PaddingValues(
                start = Space.gutter,
                end = Space.gutter,
                top = Space.sm,
                bottom = Space.dockClearance + Space.xxl + navBottom,
            )
            Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(if (wideLayout) 0.46f else 1f)
                    .fillMaxHeight(),
            ) {
            when {
                state.loading && state.items.isEmpty() -> {
                    ProcessListSkeleton(modifier = Modifier.padding(top = Space.sm))
                }
                state.items.isEmpty() && state.error != null -> {
                    EmptyState(
                        icon = SiIcons.CircleAlert,
                        title = "Couldn't read processes",
                        message = state.error,
                        tint = Metric.colors.danger,
                        actionLabel = "Try again",
                        onAction = onRefresh,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                }
                state.items.isEmpty() -> {
                    val limited = monitor.accessMode == AccessMode.LIMITED
                    EmptyState(
                        icon = if (limited) SiIcons.Lock else SiIcons.Layers,
                        title = if (limited) "Processes are hidden" else "No processes found",
                        message = if (limited) {
                            "Without root or Shizuku, Android only shows Silicon its own processes. Grant Shizuku access above to unlock the full list."
                        } else {
                            "The process table came back empty. Tap refresh to scan again."
                        },
                        tint = if (limited) Metric.colors.warning else scheme.onSurfaceVariant,
                        actionLabel = if (limited) null else "Refresh",
                        onAction = if (limited) null else onRefresh,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                }
                filtered.isEmpty() -> {
                    EmptyState(
                        icon = SiIcons.Search,
                        title = "No matches",
                        message = "Nothing matches your search and filters. Try a different name, package, or PID.",
                        actionLabel = "Clear search & filters",
                        onAction = {
                            query = ""
                            filterIndex = 0
                        },
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = listPadding,
                        verticalArrangement = Arrangement.spacedBy(Space.sm),
                    ) {
                        items(
                            items = filtered,
                            key = { it.pid },
                        ) { process ->
                            ProcessRow(
                                item = process,
                                onClick = { selected = process },
                                onKillClick = { confirmKill = process },
                            )
                        }
                    }
                }
            }
            }
            if (wideLayout) {
                Box(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight()
                        .padding(
                            start = Space.sm,
                            end = Space.gutter,
                            top = Space.sm,
                            bottom = Space.dockClearance + Space.xxl + navBottom,
                        ),
                ) {
                    selected?.let { process ->
                        Panel(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            ProcessDetailBody(
                                item = process,
                                accessMode = monitor.accessMode,
                                ramTotalBytes = ramTotalBytes,
                                extrasState = extrasState.takeIf { it.pid == process.pid },
                                onDismiss = {
                                    selected = null
                                    onClearExtras()
                                },
                                onKill = {
                                    selected = null
                                    onClearExtras()
                                    onKill(process)
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = Space.lg, vertical = Space.lg),
                            )
                        }
                    } ?: ProcessDetailPlaceholder(modifier = Modifier.fillMaxSize())
                }
            }
            }
        }
    }

    LaunchedEffect(selected?.pid, monitor.accessMode) {
        selected?.let { onLoadExtras(it) }
    }

    if (!wideLayout) {
        selected?.let { process ->
            ProcessDetailSheet(
                item = process,
                accessMode = monitor.accessMode,
                ramTotalBytes = ramTotalBytes,
                extrasState = extrasState.takeIf { it.pid == process.pid },
                onDismiss = {
                    selected = null
                    onClearExtras()
                },
                onKill = {
                    selected = null
                    onClearExtras()
                    onKill(process)
                },
            )
        }
    }

    confirmKill?.let { process ->
        KillConfirmDialog(
            item = process,
            onConfirm = {
                confirmKill = null
                onKill(process)
            },
            onDismiss = { confirmKill = null },
        )
    }
}

// ── Header pieces ────────────────────────────────────────────────────────────

@Composable
private fun AccessPill(mode: AccessMode) {
    when (mode) {
        AccessMode.ROOT -> Pill(text = "Root", icon = SiIcons.ShieldCheck, tint = Metric.colors.success)
        AccessMode.SHIZUKU -> Pill(text = "Shizuku", icon = SiIcons.ShieldCheck, tint = Metric.colors.gpu)
        AccessMode.LIMITED -> Pill(text = "Limited", icon = SiIcons.Lock, tint = Metric.colors.warning)
    }
}

@Composable
private fun LimitedBanner(
    shizukuRunning: Boolean,
    busy: Boolean,
    onGrant: () -> Unit,
    onRecheck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val tint = Metric.colors.warning
    Panel(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(Space.md),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            IconBadge(icon = SiIcons.Lock, tint = tint, size = 34.dp, iconSize = 16.dp)
            Spacer(Modifier.width(Space.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (shizukuRunning) "Shizuku is running" else "Limited visibility",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (shizukuRunning) {
                        "Grant Silicon shell access through Shizuku to see every process and stop apps reliably."
                    } else {
                        "Android hides other apps' processes from unprivileged apps. Start Shizuku over wireless ADB debugging, then recheck."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Space.sm))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (shizukuRunning) {
                        ActionButton(
                            text = "Grant access",
                            onClick = onGrant,
                            icon = SiIcons.ShieldCheck,
                        )
                        ActionButton(
                            text = "Recheck",
                            onClick = onRecheck,
                            tone = ButtonTone.GHOST,
                            enabled = !busy,
                        )
                    } else {
                        ActionButton(
                            text = if (busy) "Checking…" else "Recheck access",
                            onClick = onRecheck,
                            icon = SiIcons.RefreshCw,
                            tone = ButtonTone.TONAL,
                            enabled = !busy,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    val focusManager = LocalFocusManager.current
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
        cursorBrush = SolidColor(scheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(shape)
                    .background(scheme.surfaceContainerHigh.copy(alpha = 0.62f))
                    .border(
                        width = 1.dp,
                        color = if (query.isNotEmpty()) scheme.primary.copy(alpha = 0.55f) else scheme.outline.copy(alpha = 0.5f),
                        shape = shape,
                    )
                    .padding(start = Space.md, end = if (query.isNotEmpty()) 2.dp else Space.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = SiIcons.Search,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(Space.sm))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search name, package or PID",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .clickable { onQueryChange("") },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = SiIcons.X,
                            contentDescription = "Clear search",
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun FilterPill(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(shape)
            .background(if (selected) scheme.primary else scheme.surfaceContainerHigh.copy(alpha = 0.62f))
            .border(1.dp, if (selected) Color.Transparent else scheme.outline.copy(alpha = 0.5f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) scheme.onPrimary else scheme.onSurface,
            maxLines = 1,
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = count.toString(),
            style = DataText.tiny,
            color = if (selected) scheme.onPrimary.copy(alpha = 0.78f) else scheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun SortControl(
    sort: SortKey,
    ascending: Boolean,
    onSortSelected: (SortKey) -> Unit,
    onToggleDirection: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var menuOpen by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clip(shape)
                    .background(scheme.surfaceContainerHigh.copy(alpha = 0.62f))
                    .border(1.dp, scheme.outline.copy(alpha = 0.5f), shape)
                    .clickable { menuOpen = true }
                    .padding(start = 12.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = SiIcons.ListFilter,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Sort · ${sort.label}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = SiIcons.ChevronDown,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = scheme.surfaceContainerHigh,
            ) {
                SortKey.entries.forEach { key ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = key.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (key == sort) scheme.primary else scheme.onSurface,
                            )
                        },
                        leadingIcon = {
                            if (key == sort) {
                                Icon(
                                    imageVector = SiIcons.CircleCheck,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Spacer(Modifier.size(18.dp))
                            }
                        },
                        onClick = {
                            menuOpen = false
                            onSortSelected(key)
                        },
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(scheme.surfaceContainerHigh.copy(alpha = 0.62f))
                .border(1.dp, scheme.outline.copy(alpha = 0.5f), CircleShape)
                .clickable(onClick = onToggleDirection),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (ascending) SiIcons.ArrowUpNarrowWide else SiIcons.ArrowDownWideNarrow,
                contentDescription = if (ascending) "Ascending order. Tap for descending." else "Descending order. Tap for ascending.",
                tint = scheme.onSurface,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

// ── Rows ─────────────────────────────────────────────────────────────────────

@Composable
private fun ProcessRow(
    item: ProcessInfo,
    onClick: () -> Unit,
    onKillClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val dark = isDarkUi()
    val context = LocalContext.current
    val icon = remember(item.packageName) { AppIconCache.icon(context, item.packageName) }
    val shape = RoundedCornerShape(18.dp)
    val bg = if (dark) scheme.surfaceContainer.copy(alpha = 0.86f) else scheme.surfaceContainerLowest
    val borderColor = if (dark) scheme.outlineVariant.copy(alpha = 0.9f) else scheme.outline.copy(alpha = 0.55f)
    val fallbackTint = when (item.owner) {
        ProcessOwner.APP -> m.cpu
        ProcessOwner.SYSTEM -> m.gpu
        ProcessOwner.NATIVE -> m.thermal
    }
    val fallbackIcon: ImageVector = when (item.owner) {
        ProcessOwner.APP -> SiIcons.Layers
        ProcessOwner.SYSTEM -> SiIcons.Shield
        ProcessOwner.NATIVE -> SiIcons.Terminal
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(start = 10.dp, top = 9.dp, bottom = 9.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(fallbackTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = null,
                    tint = fallbackTint,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = item.packageName ?: item.name,
                style = DataText.tiny,
                color = scheme.onSurfaceVariant.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OwnerTag(item.owner)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "PID ${item.pid} · ${item.threads} thr",
                    style = DataText.tiny.copy(fontSize = 10.sp),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = Fmt.bytesShort(item.rssBytes),
                style = DataText.small,
                color = scheme.onSurface,
                maxLines = 1,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "${Fmt.percent(item.cpuPercent, 1)} cpu",
                style = DataText.tiny.copy(fontSize = 10.sp),
                color = if (item.cpuPercent >= 0.05f) loadColor(item.cpuPercent) else scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(enabled = !item.protected, onClick = onKillClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (item.protected) SiIcons.Lock else SiIcons.CircleStop,
                contentDescription = if (item.protected) "${item.label} is protected" else "Stop ${item.label}",
                tint = if (item.protected) scheme.onSurfaceVariant.copy(alpha = 0.38f) else m.danger.copy(alpha = 0.92f),
                modifier = Modifier.size(if (item.protected) 14.dp else 21.dp),
            )
        }
    }
}

@Composable
private fun OwnerTag(owner: ProcessOwner) {
    val m = Metric.colors
    val (label, tint) = when (owner) {
        ProcessOwner.APP -> "APP" to m.cpu
        ProcessOwner.SYSTEM -> "SYSTEM" to m.gpu
        ProcessOwner.NATIVE -> "NATIVE" to m.thermal
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 8.5.sp,
            letterSpacing = 0.9.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        color = tint,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(tint.copy(alpha = 0.14f))
            .padding(horizontal = 5.dp, vertical = 2.dp),
        maxLines = 1,
    )
}

@Composable
private fun ProcessListSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Space.gutter),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        repeat(6) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShimmerBox(Modifier.size(42.dp), RoundedCornerShape(12.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    ShimmerBox(Modifier.fillMaxWidth(0.5f).height(12.dp))
                    Spacer(Modifier.height(7.dp))
                    ShimmerBox(Modifier.fillMaxWidth(0.72f).height(9.dp))
                }
                Spacer(Modifier.width(12.dp))
                ShimmerBox(Modifier.width(44.dp).height(11.dp))
            }
        }
    }
}

// ── Detail sheet & confirm dialog ────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProcessDetailSheet(
    item: ProcessInfo,
    accessMode: AccessMode,
    ramTotalBytes: Long,
    extrasState: ProcessExtrasState?,
    onDismiss: () -> Unit,
    onKill: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = scheme.surfaceContainer,
        contentColor = scheme.onSurface,
        tonalElevation = 0.dp,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(scheme.onSurfaceVariant.copy(alpha = 0.4f)),
            )
        },
    ) {
        ProcessDetailBody(
            item = item,
            accessMode = accessMode,
            ramTotalBytes = ramTotalBytes,
            extrasState = extrasState,
            onDismiss = onDismiss,
            onKill = onKill,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = Space.xl, end = Space.xl, bottom = Space.xl),
        )
    }
}

@Composable
private fun ProcessDetailPlaceholder(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    Column(
        modifier = modifier.padding(Space.lg),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(icon = SiIcons.Layers, tint = m.gpu, size = 54.dp, iconSize = 24.dp)
        Spacer(Modifier.height(Space.md))
        Text(
            text = "Pick a process",
            style = MaterialTheme.typography.titleMedium,
            color = scheme.onSurface,
        )
        Spacer(Modifier.height(Space.xs))
        Text(
            text = "Select any row on the left to inspect its CPU time, services and wake locks here without leaving the list.",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ProcessDetailBody(
    item: ProcessInfo,
    accessMode: AccessMode,
    ramTotalBytes: Long,
    extrasState: ProcessExtrasState?,
    onDismiss: () -> Unit,
    onKill: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val context = LocalContext.current
    val icon = remember(item.packageName) { AppIconCache.icon(context, item.packageName) }
    val share = if (ramTotalBytes > 0L) (item.rssBytes.toFloat() / ramTotalBytes).coerceIn(0f, 1f) else 0f
    val fallbackTint = when (item.owner) {
        ProcessOwner.APP -> m.cpu
        ProcessOwner.SYSTEM -> m.gpu
        ProcessOwner.NATIVE -> m.thermal
    }

    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(fallbackTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Icon(
                        imageVector = SiIcons.Terminal,
                        contentDescription = null,
                        tint = fallbackTint,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Spacer(Modifier.width(Space.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.packageName ?: item.name,
                    style = DataText.tiny,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(Space.md))
        Row(
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OwnerTag(item.owner)
            Pill(text = "PID ${item.pid}", tint = scheme.onSurfaceVariant)
            Pill(text = item.state, tint = m.gpu)
        }

        Spacer(Modifier.height(Space.lg))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            SheetStat(
                label = "Memory",
                value = Fmt.bytes(item.rssBytes),
                modifier = Modifier.weight(1f),
            )
            SheetStat(
                label = "CPU now",
                value = Fmt.percent(item.cpuPercent, 1),
                valueColor = loadColor(item.cpuPercent),
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(Space.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            SheetStat(
                label = "Threads",
                value = item.threads.toString(),
                modifier = Modifier.weight(1f),
            )
            SheetStat(
                label = "User ID",
                value = item.uid.toString(),
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(Space.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            SheetStat(
                label = "CPU time",
                value = Fmt.cpuTime(item.cpuTimeMs),
                modifier = Modifier.weight(1f),
            )
            SheetStat(
                label = "Started",
                value = item.startedAtMs?.let {
                    DateUtils.getRelativeTimeSpanString(
                        it,
                        System.currentTimeMillis(),
                        DateUtils.MINUTE_IN_MILLIS,
                    ).toString()
                } ?: "—",
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(Space.lg))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Overline("Share of RAM")
            Spacer(Modifier.weight(1f))
            Text(
                text = if (ramTotalBytes > 0L) {
                    "${Fmt.percent(share * 100f, 1)} of ${Fmt.bytes(ramTotalBytes)}"
                } else "—",
                style = DataText.tiny,
                color = scheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(Space.sm))
        UsageBar(
            fraction = share,
            color = m.ram,
            height = 8.dp,
        )

        Spacer(Modifier.height(Space.lg))
        ProcessExtrasSection(
            extrasState = extrasState,
            accessMode = accessMode,
        )

        if (item.protected) {
            Spacer(Modifier.height(Space.lg))
            TileBox(tint = m.warning, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = SiIcons.Lock,
                        contentDescription = null,
                        tint = m.warning,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(14.dp),
                    )
                    Spacer(Modifier.width(Space.sm))
                    Text(
                        text = "This is a core system process. Stopping it can destabilise the device, so Silicon keeps it locked.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        } else if (accessMode == AccessMode.LIMITED) {
            Spacer(Modifier.height(Space.lg))
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = SiIcons.Info,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(14.dp),
                )
                Spacer(Modifier.width(Space.sm))
                Text(
                    text = "Without root or Shizuku, Android only lets Silicon ask apps to stop in the background. For a guaranteed kill, use the system Recents screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(Space.xl))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            ActionButton(
                text = "Close",
                onClick = onDismiss,
                tone = ButtonTone.TONAL,
                modifier = Modifier.weight(1f),
            )
            ActionButton(
                text = if (accessMode == AccessMode.LIMITED) "Ask to stop" else "Stop process",
                onClick = onKill,
                icon = SiIcons.PowerOff,
                tone = ButtonTone.DANGER,
                enabled = !item.protected,
                modifier = Modifier.weight(1.25f),
            )
        }
    }
}

@Composable
private fun ProcessExtrasSection(
    extrasState: ProcessExtrasState?,
    accessMode: AccessMode,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val loading = extrasState?.loading == true
    val extras = extrasState?.extras

    Row(verticalAlignment = Alignment.CenterVertically) {
        Overline("Services & wake locks")
        Spacer(Modifier.weight(1f))
        if (loading) {
            Pill(text = "Loading…", tint = scheme.onSurfaceVariant)
        } else if (accessMode == AccessMode.LIMITED) {
            Pill(text = "Limited", tint = m.warning)
        } else {
            Pill(
                text = when {
                    extras == null -> "—"
                    else -> "${extras.services.size} services · ${extras.wakelocks.size} locks"
                },
                tint = m.gpu,
            )
        }
    }
    Spacer(Modifier.height(Space.sm))

    when {
        loading && extras == null -> {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(14.dp),
            )
        }
        extras == null -> {
            Text(
                text = "No extra process details available.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        else -> {
            extras.note?.let { note ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(scheme.surfaceContainerHigh.copy(alpha = 0.5f))
                        .padding(horizontal = Space.md, vertical = 9.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = SiIcons.Info,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(14.dp),
                    )
                    Spacer(Modifier.width(Space.sm))
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            if (extras.services.isNotEmpty()) {
                if (extras.note != null) Spacer(Modifier.height(Space.sm))
                Overline("Services", color = m.gpu)
                Spacer(Modifier.height(5.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    extras.services.take(8).forEach { service ->
                        TileBox(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = Space.md, vertical = 8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = SiIcons.Layers2,
                                    contentDescription = null,
                                    tint = m.gpu,
                                    modifier = Modifier.size(13.dp),
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = service,
                                    style = DataText.tiny,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            if (extras.wakelocks.isNotEmpty()) {
                Spacer(Modifier.height(Space.sm))
                Overline("Wake locks", color = m.thermal)
                Spacer(Modifier.height(5.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    extras.wakelocks.take(6).forEach { lock ->
                        TileBox(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = Space.md, vertical = 8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = SiIcons.Zap,
                                    contentDescription = null,
                                    tint = m.thermal,
                                    modifier = Modifier.size(13.dp),
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = lock,
                                    style = DataText.tiny,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            if (extras.services.isEmpty() && extras.wakelocks.isEmpty() && extras.note == null) {
                Text(
                    text = "None reported right now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SheetStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    TileBox(modifier = modifier, contentPadding = PaddingValues(horizontal = Space.md, vertical = 10.dp)) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                letterSpacing = 1.1.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = DataText.medium,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun KillConfirmDialog(
    item: ProcessInfo,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = scheme.surfaceContainerHigh,
        titleContentColor = scheme.onSurface,
        textContentColor = scheme.onSurfaceVariant,
        shape = RoundedCornerShape(26.dp),
        icon = {
            IconBadge(
                icon = SiIcons.TriangleAlert,
                tint = Metric.colors.danger,
                size = 46.dp,
                iconSize = 22.dp,
                circle = true,
            )
        },
        title = {
            Text(
                text = "Stop ${item.label}?",
                style = MaterialTheme.typography.headlineSmall,
                color = scheme.onSurface,
            )
        },
        text = {
            Text(
                text = "This force-stops the app and frees up to ${Fmt.bytes(item.rssBytes)} of memory. Unsaved work in the app may be lost.",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            ActionButton(
                text = "Stop process",
                onClick = onConfirm,
                icon = SiIcons.PowerOff,
                tone = ButtonTone.DANGER,
            )
        },
        dismissButton = {
            ActionButton(
                text = "Cancel",
                onClick = onDismiss,
                tone = ButtonTone.GHOST,
            )
        },
    )
}
