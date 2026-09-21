package com.rusty.sofa.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.rusty.sofa.data.model.ConnState
import com.rusty.sofa.data.model.HomeCardConfig
import com.rusty.sofa.data.model.HomeCardIds
import com.rusty.sofa.data.model.HomeLayout
import com.rusty.sofa.data.model.SofaMode
import com.rusty.sofa.music.NowPlaying
import com.rusty.sofa.timer.TimerRunState
import com.rusty.sofa.util.renderQrBitmap
import com.rusty.sofa.util.wifiQrContent
import com.rusty.sofa.weather.HourlyForecast
import com.rusty.sofa.ui.components.BigActionButton
import com.rusty.sofa.ui.components.IconBadge
import com.rusty.sofa.ui.components.RemoteButton
import com.rusty.sofa.ui.components.SofaCard
import com.rusty.sofa.ui.components.SofaDivider
import com.rusty.sofa.ui.components.StatusRow
import com.rusty.sofa.ui.theme.Dimens
import com.rusty.sofa.ui.theme.SofaColors
import com.rusty.sofa.weather.weatherCodeLabel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenSchool: () -> Unit,
    onOpenTv: () -> Unit,
    onOpenCoding: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    // Saved settings haven't arrived yet - draw nothing instead of the
    // placeholder defaults (see HomeUiState.loaded).
    if (!state.loaded) {
        Box(Modifier.fillMaxSize())
        return
    }
    var now by remember { mutableStateOf(Date()) }
    var showWifiQr by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1000)
        }
    }

    // Automation rules can DISPLAY_MESSAGE/NOTIFICATION (see AutomationEngine)
    // with nowhere to actually show up until now - a rule firing silently had
    // no visible effect anywhere in the UI.
    var noticeBanner by remember { mutableStateOf<com.rusty.sofa.notifications.Notice?>(null) }
    LaunchedEffect(Unit) {
        // Forwarded laptop notifications (see NoticeBoard) - held longer than
        // an automation message since there's real content to read.
        viewModel.noticeBoard.incoming.collect { notice ->
            noticeBanner = notice
            delay(7000)
            if (noticeBanner?.id == notice.id) noticeBanner = null
        }
    }
    var automationBanner by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        viewModel.automationEngine.displayMessages.collect { message ->
            automationBanner = message
            delay(5000)
            if (automationBanner == message) automationBanner = null
        }
    }

    // --- Layout editing -------------------------------------------------
    // Edits go to a local copy (dragging a boundary fires every frame - far
    // too chatty for DataStore) and are saved on Done / when leaving Home.
    // localLayout keeps showing until the saved flow catches up with it, so
    // Done doesn't flash the old layout for a beat.
    val savedLayout = remember(state.settings.homeLayout) { state.settings.homeLayout.normalized() }
    var localLayout by remember { mutableStateOf<HomeLayout?>(null) }
    var editing by remember { mutableStateOf(false) }
    val layout = localLayout ?: savedLayout
    LaunchedEffect(savedLayout) { if (!editing) localLayout = null }

    fun edit(transform: (HomeLayout) -> HomeLayout) {
        localLayout = transform(localLayout ?: savedLayout).normalized()
    }
    fun finishEditing() {
        localLayout?.let { viewModel.saveHomeLayout(it) }
        editing = false
    }
    val currentLocal by rememberUpdatedState(localLayout)
    val currentlyEditing by rememberUpdatedState(editing)
    DisposableEffect(Unit) {
        onDispose { if (currentlyEditing) currentLocal?.let { viewModel.saveHomeLayout(it) } }
    }

    var rowWidthPx by remember { mutableStateOf(1f) }
    val leftCards = layout.visible(0)
    val rightCards = layout.visible(1)

    val cardContent: @Composable (String) -> Unit = { id ->
        when (id) {
            HomeCardIds.CLOCK -> ClockCard(state, now)
            HomeCardIds.STATUS -> StatusCard(state)
            HomeCardIds.NOW -> NowCard(state, viewModel)
            HomeCardIds.MODES -> ModesCard(
                onSchool = { viewModel.setMode(SofaMode.SCHOOL); onOpenSchool() },
                onTv = { viewModel.setMode(SofaMode.TV); onOpenTv() },
                onCoding = { viewModel.setMode(SofaMode.CODING); onOpenCoding() },
            )
            HomeCardIds.NOTICES -> NoticesCard(state.notices, now.time, onClear = { viewModel.noticeBoard.clear() })
            HomeCardIds.QUICK -> QuickCard(
                viewModel = viewModel,
                onOpenSettings = onOpenSettings,
                onEditLayout = { editing = true },
                onWifi = { if (state.settings.wifiSsid.isBlank()) onOpenSettings() else showWifiQr = true },
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Long-press on any non-interactive spot enters edit mode
            // (buttons/sliders consume their own presses first).
            .pointerInput(editing) {
                if (!editing) detectTapGestures(onLongPress = { editing = true })
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(Dimens.screenPadding)
                .onSizeChanged { rowWidthPx = it.width.toFloat() },
        ) {
            val bothColumns = leftCards.isNotEmpty() && rightCards.isNotEmpty()
            if (leftCards.isNotEmpty()) {
                HomeColumn(
                    cards = leftCards,
                    editing = editing,
                    modifier = Modifier.weight(if (bothColumns) layout.leftFraction else 1f).fillMaxHeight(),
                    onEdit = ::edit,
                    cardContent = cardContent,
                )
            }
            if (bothColumns) {
                ResizeHandle(
                    vertical = true,
                    editing = editing,
                    onDrag = { dx -> edit { it.withLeftFraction(it.leftFraction + dx / rowWidthPx) } },
                )
            }
            if (rightCards.isNotEmpty()) {
                HomeColumn(
                    cards = rightCards,
                    editing = editing,
                    modifier = Modifier.weight(if (bothColumns) 1f - layout.leftFraction else 1f).fillMaxHeight(),
                    onEdit = ::edit,
                    cardContent = cardContent,
                )
            }
            if (leftCards.isEmpty() && rightCards.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Text(
                        "Everything's hidden - long-press to bring cards back",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (editing) {
            EditBar(
                hidden = layout.hiddenCards,
                onShow = { id -> edit { it.show(id) } },
                onReset = { localLayout = HomeLayout() },
                onDone = ::finishEditing,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
            )
        }

        val notice = noticeBanner
        if (notice != null) {
            NoticeBanner(notice, modifier = Modifier.align(Alignment.TopCenter).padding(top = Dimens.gapMedium))
        } else {
            automationBanner?.let { message ->
                AutomationBanner(message, modifier = Modifier.align(Alignment.TopCenter).padding(top = Dimens.gapMedium))
            }
        }

        if (showWifiQr) {
            WifiQrOverlay(
                ssid = state.settings.wifiSsid,
                password = state.settings.wifiPassword,
                onDismiss = { showWifiQr = false },
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Layout scaffolding
// ---------------------------------------------------------------------------

@Composable
private fun HomeColumn(
    cards: List<HomeCardConfig>,
    editing: Boolean,
    modifier: Modifier,
    onEdit: ((HomeLayout) -> HomeLayout) -> Unit,
    cardContent: @Composable (String) -> Unit,
) {
    var heightPx by remember { mutableStateOf(1f) }
    Column(modifier.onSizeChanged { heightPx = it.height.toFloat() }) {
        cards.forEachIndexed { index, card ->
            if (index > 0) {
                val above = cards[index - 1].id
                ResizeHandle(
                    vertical = false,
                    editing = editing,
                    onDrag = { dy -> onEdit { it.resizeBoundary(above, card.id, dy / heightPx) } },
                )
            }
            Box(Modifier.fillMaxWidth().weight(card.weight)) {
                cardContent(card.id)
                if (editing) {
                    EditOverlay(
                        label = HomeCardIds.LABELS[card.id].orEmpty(),
                        canMoveUp = index > 0,
                        canMoveDown = index < cards.lastIndex,
                        onMoveUp = { onEdit { it.moveUp(card.id) } },
                        onMoveDown = { onEdit { it.moveDown(card.id) } },
                        onSwitchColumn = { onEdit { it.moveToOtherColumn(card.id) } },
                        onHide = { onEdit { it.hide(card.id) } },
                    )
                }
            }
        }
    }
}

/**
 * The gap between two cards / columns. Ordinary 8dp spacing normally; in edit
 * mode it widens and becomes a draggable split-pane divider.
 */
@Composable
private fun ResizeHandle(vertical: Boolean, editing: Boolean, onDrag: (Float) -> Unit) {
    val thickness = if (editing) 22.dp else Dimens.gapMedium
    if (!editing) {
        Spacer(if (vertical) Modifier.width(thickness).fillMaxHeight() else Modifier.height(thickness).fillMaxWidth())
        return
    }
    val dragState = rememberDraggableState { delta -> onDrag(delta) }
    val orientation = if (vertical) Orientation.Horizontal else Orientation.Vertical
    Box(
        modifier = (if (vertical) Modifier.width(thickness).fillMaxHeight() else Modifier.height(thickness).fillMaxWidth())
            .draggable(dragState, orientation),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .then(if (vertical) Modifier.width(4.dp).height(40.dp) else Modifier.height(4.dp).width(40.dp))
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.EditOverlay(
    label: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onSwitchColumn: () -> Unit,
    onHide: () -> Unit,
) {
    val shape = RoundedCornerShape(Dimens.cardCorner)
    Box(
        modifier = Modifier
            .matchParentSize()
            .clip(shape)
            .border(1.5.dp, MaterialTheme.colorScheme.primary, shape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
            // Swallow taps so the card underneath doesn't act while editing.
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {},
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 6.dp, top = 4.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        Row(
            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (canMoveUp) EditIcon(Icons.Filled.KeyboardArrowUp, "Move up", onMoveUp)
            if (canMoveDown) EditIcon(Icons.Filled.KeyboardArrowDown, "Move down", onMoveDown)
            EditIcon(Icons.Filled.SwapHoriz, "Move to the other column", onSwitchColumn)
            EditIcon(Icons.Filled.Close, "Hide", onHide)
        }
    }
}

@Composable
private fun EditIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun EditBar(
    hidden: List<HomeCardConfig>,
    onShow: (String) -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SofaCard(modifier = modifier.padding(horizontal = Dimens.gapLarge), padding = androidx.compose.foundation.layout.PaddingValues(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            hidden.forEach { card ->
                OutlinedButton(onClick = { onShow(card.id) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                    Text("+ ${HomeCardIds.LABELS[card.id].orEmpty()}", style = MaterialTheme.typography.labelMedium)
                }
            }
            OutlinedButton(onClick = onReset, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                Text("Reset", style = MaterialTheme.typography.labelMedium)
            }
            Button(onClick = onDone, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                Text("Done", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Cards. Each one fills whatever box the layout gives it and decides what to
// show from the room it actually has (BoxWithConstraints), rather than
// assuming the default size - a card resized small degrades to its essentials
// and one resized large grows extras (forecast, more sliders, album art).
// ---------------------------------------------------------------------------

@Composable
private fun ClockCard(state: HomeUiState, now: Date) {
    SofaCard(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val h = maxHeight
            val w = maxWidth
            val clockFmt = if (state.settings.clockFormat == "H24") "HH:mm" else "h:mm a"
            Column {
                val timeStyle = when {
                    w < 190.dp -> MaterialTheme.typography.headlineLarge
                    w > 380.dp && h > 150.dp -> MaterialTheme.typography.displayLarge.copy(fontSize = 84.sp, lineHeight = 88.sp)
                    else -> MaterialTheme.typography.displayLarge
                }
                Text(
                    SimpleDateFormat(clockFmt, Locale.getDefault()).format(now),
                    style = timeStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
                if (h >= 86.dp) {
                    Text(
                        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (h >= 112.dp) {
                    Spacer(Modifier.height(Dimens.gapSmall))
                    val weather = state.weather
                    if (weather != null) {
                        val temp = if (state.settings.tempUnit == "C") "${weather.tempC.toInt()}°C" else "${weather.tempF.toInt()}°F"
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                weatherIconFor(weather.conditionCode),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                "$temp · ${weatherCodeLabel(weather.conditionCode)}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (h >= 132.dp && state.forecast.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(state.forecast, key = { it.hour }) { hourly ->
                                    HourlyForecastChip(hourly, celsius = state.settings.tempUnit == "C")
                                }
                            }
                        }
                    } else if (state.settings.weatherLat == null) {
                        Text(
                            "Set location in Settings",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text("Weather unavailable", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCard(state: HomeUiState) {
    SofaCard(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Rows in priority order; as many as fit are shown (~22dp each).
            val rows = buildList<@Composable () -> Unit> {
                add {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            if (state.network.online) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                            contentDescription = null,
                            tint = if (state.network.online) SofaColors.current.success else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            if (state.network.online) "Online" else "Offline",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                add {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BatteryIcon(percent = state.batteryPercent, charging = state.charging)
                        // Mode shares this line - the Laptop row below needed the vertical space.
                        Text(
                            "${state.batteryPercent}%" + (if (state.charging) " · charging" else "") +
                                " · ${state.mode.name.lowercase().replaceFirstChar { it.uppercase() }} mode",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                state.activeRoku?.let {
                    add { StatusRow("Roku: ${it.displayName}", if (state.mode == SofaMode.TV) ConnState.CONNECTED else ConnState.OFFLINE) }
                }
                state.laptop?.let { laptop ->
                    add {
                        val detail = laptop.status?.takeIf { laptop.online }?.let {
                            " · " + if (it.muted) "muted" else "vol ${it.volumePercent}%"
                        }.orEmpty()
                        StatusRow("Laptop" + detail, if (laptop.online) ConnState.CONNECTED else ConnState.OFFLINE)
                    }
                }
            }
            val fit = ((maxHeight + 6.dp) / 22.dp).toInt().coerceIn(1, rows.size)
            val withDivider = maxHeight >= (rows.size * 22).dp + 12.dp
            Column {
                rows.take(fit).forEachIndexed { index, row ->
                    if (index > 0) Spacer(Modifier.height(6.dp))
                    row()
                    if (index == 0 && withDivider && fit > 1) {
                        Spacer(Modifier.height(6.dp))
                        SofaDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun NowCard(state: HomeUiState, viewModel: HomeViewModel) {
    SofaCard(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val h = maxHeight
            val w = maxWidth
            val nowPlaying = state.nowPlaying
            val timerRunning = state.timer.runState == TimerRunState.RUNNING
            if (nowPlaying != null && !timerRunning) {
                when {
                    // Big enough for cover art: tall, or wide with some height.
                    h >= 150.dp || (w >= 300.dp && h >= 110.dp) -> ExpandedMusic(nowPlaying, w, h, viewModel)
                    h >= 64.dp -> Column {
                        if (h >= 84.dp) {
                            Text("Now", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(Dimens.gapSmall))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
                            IconBadge(Icons.Filled.MusicNote, size = 34.dp)
                            TrackText(nowPlaying, titleStyle = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.height(Dimens.gapSmall))
                        TransportRow(nowPlaying, viewModel, size = 36.dp)
                    }
                    else -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                        Box(Modifier.weight(1f)) { TrackText(nowPlaying, titleStyle = MaterialTheme.typography.bodyMedium) }
                        RemoteButton(
                            if (nowPlaying.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            if (nowPlaying.isPlaying) "Pause" else "Play",
                            size = 36.dp,
                            filled = true,
                            onClick = { viewModel.playPauseTrack() },
                        )
                    }
                }
            } else {
                val (nowIcon, nowText) = when {
                    timerRunning -> Icons.Filled.Timer to "${state.timer.label} running"
                    state.nextAssignmentName != null -> Icons.AutoMirrored.Filled.MenuBook to "Next: ${state.nextAssignmentName}"
                    else -> Icons.Filled.TaskAlt to "Nothing active"
                }
                if (h >= 84.dp) {
                    Column {
                        Text("Now", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(Dimens.gapSmall))
                        IconBadge(nowIcon, size = 44.dp)
                        Spacer(Modifier.height(Dimens.gapSmall))
                        Text(nowText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium)) {
                        IconBadge(nowIcon, size = 30.dp)
                        Text(nowText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackText(nowPlaying: NowPlaying, titleStyle: androidx.compose.ui.text.TextStyle) {
    Column {
        Text(nowPlaying.title, style = titleStyle, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (nowPlaying.artist.isNotBlank()) {
            Text(
                nowPlaying.artist,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TransportRow(nowPlaying: NowPlaying, viewModel: HomeViewModel, size: Dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
        RemoteButton(Icons.Filled.SkipPrevious, "Previous track", size = size, onClick = { viewModel.previousTrack() })
        RemoteButton(
            if (nowPlaying.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            if (nowPlaying.isPlaying) "Pause" else "Play",
            size = size,
            filled = true,
            onClick = { viewModel.playPauseTrack() },
        )
        RemoteButton(Icons.Filled.SkipNext, "Next track", size = size, onClick = { viewModel.nextTrack() })
    }
}

/** Album art layout - shown once the Now card has been made big enough. Falls back to a large music-note tile when the player exposes no cover. */
@Composable
private fun ExpandedMusic(nowPlaying: NowPlaying, w: Dp, h: Dp, viewModel: HomeViewModel) {
    val art = remember(nowPlaying.art) { nowPlaying.art?.asImageBitmap() }
    val artShape = RoundedCornerShape(10.dp)
    @Composable
    fun Art(side: Dp) {
        if (art != null) {
            Image(art, contentDescription = "Album art", contentScale = ContentScale.Crop, modifier = Modifier.size(side).clip(artShape))
        } else {
            Box(
                Modifier.size(side).clip(artShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(side * 0.4f))
            }
        }
    }
    if (w >= 280.dp) {
        val side = min(h, w * 0.45f).coerceAtMost(280.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapLarge)) {
            Art(side)
            Column(Modifier.weight(1f).height(side), verticalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(nowPlaying.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (nowPlaying.artist.isNotBlank()) {
                        Text(nowPlaying.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                TransportRow(nowPlaying, viewModel, size = 40.dp)
            }
        }
    } else {
        // Narrow column: cover on top, text and transport underneath.
        val side = min(w, h - 88.dp).coerceIn(44.dp, 260.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Art(side)
            Spacer(Modifier.height(Dimens.gapSmall))
            Text(nowPlaying.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (nowPlaying.artist.isNotBlank()) {
                Text(nowPlaying.artist, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(Dimens.gapSmall))
            TransportRow(nowPlaying, viewModel, size = 34.dp)
        }
    }
}

@Composable
private fun NoticesCard(notices: List<com.rusty.sofa.notifications.Notice>, nowMillis: Long, onClear: () -> Unit) {
    SofaCard(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val h = maxHeight
            val showHeader = h >= 70.dp
            Column {
                if (showHeader) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Notifications",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        if (notices.isNotEmpty()) {
                            Text(
                                "Clear",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onClear)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(Dimens.gapSmall))
                }
                if (notices.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall)) {
                        Icon(Icons.Filled.NotificationsNone, contentDescription = null, tint = SofaColors.current.faintText, modifier = Modifier.size(18.dp))
                        Text("Nothing new", style = MaterialTheme.typography.bodyMedium, color = SofaColors.current.faintText)
                    }
                } else {
                    val rowHeight = 46.dp
                    val room = h - (if (showHeader) 30.dp else 0.dp)
                    val count = (room / rowHeight).toInt().coerceIn(1, notices.size)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        notices.asReversed().take(count).forEach { notice -> NoticeRow(notice, nowMillis) }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoticeRow(notice: com.rusty.sofa.notifications.Notice, nowMillis: Long) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                notice.app.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(noticeAge(notice.atMillis, nowMillis), style = MaterialTheme.typography.labelSmall, color = SofaColors.current.faintText)
        }
        if (notice.title.isNotBlank()) {
            Text(notice.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (notice.body.isNotBlank()) {
            Text(notice.body, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun noticeAge(atMillis: Long, nowMillis: Long): String {
    val minutes = ((nowMillis - atMillis) / 60_000).coerceAtLeast(0)
    return when {
        minutes < 1 -> "now"
        minutes < 60 -> "${minutes}m"
        else -> "${minutes / 60}h"
    }
}

@Composable
private fun ModesCard(onSchool: () -> Unit, onTv: () -> Unit, onCoding: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val showIcon = maxHeight >= 56.dp
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium), modifier = Modifier.fillMaxSize()) {
            BigActionButton(
                label = "School Mode",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                modifier = Modifier.weight(1f),
                accent = MaterialTheme.colorScheme.primaryContainer,
                onAccent = MaterialTheme.colorScheme.onPrimaryContainer,
                fillHeight = true,
                showIcon = showIcon,
                onClick = onSchool,
            )
            BigActionButton(
                label = "TV Mode",
                icon = Icons.Filled.Tv,
                modifier = Modifier.weight(1f),
                accent = MaterialTheme.colorScheme.tertiaryContainer,
                onAccent = MaterialTheme.colorScheme.onTertiaryContainer,
                fillHeight = true,
                showIcon = showIcon,
                onClick = onTv,
            )
            BigActionButton(
                label = "Coding Mode",
                icon = Icons.Filled.Code,
                modifier = Modifier.weight(1f),
                accent = MaterialTheme.colorScheme.surfaceContainerHighest,
                onAccent = MaterialTheme.colorScheme.primary,
                fillHeight = true,
                showIcon = showIcon,
                onClick = onCoding,
            )
        }
    }
}

@Composable
private fun QuickCard(
    viewModel: HomeViewModel,
    onOpenSettings: () -> Unit,
    onEditLayout: () -> Unit,
    onWifi: () -> Unit,
) {
    SofaCard(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val h = maxHeight
            // Priority when short: the button row, then brightness, then
            // volume, then the title (~70dp / 52dp / 52dp / 30dp).
            Column {
                if (h >= 235.dp) {
                    Text("Quick Controls", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(Dimens.gapMedium))
                }
                if (h >= 135.dp) {
                    QuickSliderRow(
                        icon = Icons.Filled.BrightnessMedium,
                        label = "Brightness",
                        value = remember { viewModel.getBrightness() },
                        onChange = { viewModel.setBrightness(it) },
                    )
                    Spacer(Modifier.height(Dimens.gapSmall))
                }
                if (h >= 195.dp) {
                    QuickSliderRow(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        label = "Volume",
                        value = remember { viewModel.getVolume() },
                        onChange = { viewModel.setVolume(it) },
                    )
                    Spacer(Modifier.height(Dimens.gapMedium))
                }
                if (h >= 160.dp) {
                    SofaDivider()
                    Spacer(Modifier.height(Dimens.gapMedium))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gapMedium),
                ) {
                    QuickIconButton(
                        icon = if (viewModel.isMuted()) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        label = "Mute",
                        onClick = { viewModel.toggleMute() },
                    )
                    QuickIconButton(icon = Icons.Filled.NightlightRound, label = "Night", onClick = { viewModel.toggleNightMode() })
                    QuickIconButton(icon = Icons.Filled.Settings, label = "Settings", onClick = onOpenSettings)
                    QuickIconButton(icon = Icons.Filled.QrCode, label = "Wifi", onClick = onWifi)
                    val holding by viewModel.holding.collectAsState()
                    QuickIconButton(
                        icon = Icons.Filled.Visibility,
                        label = if (holding) "Staying on" else "Stay on",
                        active = holding,
                        onClick = { viewModel.toggleHolding() },
                    )
                    QuickIconButton(icon = Icons.Filled.Dashboard, label = "Layout", onClick = onEditLayout)
                }
            }
        }
    }
}

@Composable
private fun NoticeBanner(notice: com.rusty.sofa.notifications.Notice, modifier: Modifier = Modifier) {
    SofaCard(modifier = modifier.padding(horizontal = Dimens.gapLarge).width(360.dp)) {
        Text(notice.app.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary, maxLines = 1)
        if (notice.title.isNotBlank()) {
            Text(notice.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (notice.body.isNotBlank()) {
            Text(notice.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AutomationBanner(message: String, modifier: Modifier = Modifier) {
    SofaCard(modifier = modifier.padding(horizontal = Dimens.gapLarge)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun WifiQrOverlay(ssid: String, password: String, onDismiss: () -> Unit) {
    val qrBitmap = remember(ssid, password) {
        renderQrBitmap(wifiQrContent(ssid, password), 480).asImageBitmap()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.75f))
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        SofaCard(
            modifier = Modifier
                .width(300.dp)
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {},
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text("Scan to join Wifi", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(Dimens.gapMedium))
                Image(
                    bitmap = qrBitmap,
                    contentDescription = "Wifi QR code",
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(Dimens.cardCorner))
                        .background(Color.White)
                        .padding(12.dp),
                )
                Spacer(Modifier.height(Dimens.gapMedium))
                Text(ssid, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(4.dp))
                Text("Tap anywhere to close", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun QuickSliderRow(
    icon: ImageVector,
    label: String,
    value: Float,
    onChange: (Float) -> Unit,
) {
    var sliderValue by remember(value) { mutableStateOf(value) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp).weight(1f),
            )
            Text(
                "${(sliderValue * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it; onChange(it) },
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
        )
    }
}

@Composable
private fun QuickIconButton(icon: ImageVector, label: String, active: Boolean = false, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.width(64.dp),
    ) {
        com.rusty.sofa.ui.components.RemoteButton(
            icon = icon,
            contentDescription = label,
            size = 44.dp,
            filled = active,
            onClick = onClick,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun HourlyForecastChip(hourly: HourlyForecast, celsius: Boolean) {
    val temp = if (celsius) "${hourly.tempC.toInt()}°" else "${hourly.tempF.toInt()}°"
    val label = when (hourly.hour) {
        0 -> "12A"
        12 -> "12P"
        in 1..11 -> "${hourly.hour}A"
        else -> "${hourly.hour - 12}P"
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(
            weatherIconFor(hourly.conditionCode),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(16.dp).padding(vertical = 2.dp),
        )
        Text(temp, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Maps Open-Meteo's WMO weather codes to a representative icon - same code groups as [weatherCodeLabel]. */
private fun weatherIconFor(code: Int): ImageVector = when (code) {
    0 -> Icons.Filled.WbSunny
    1, 2 -> Icons.Filled.CloudQueue
    3 -> Icons.Filled.Cloud
    45, 48 -> Icons.Filled.CloudQueue
    51, 53, 55, 61, 63, 65, 80, 81, 82 -> Icons.Filled.Grain
    71, 73, 75, 77 -> Icons.Filled.Cloud
    95, 96, 99 -> Icons.Filled.Thunderstorm
    else -> Icons.Filled.WbSunny
}

@Composable
private fun BatteryIcon(percent: Int, charging: Boolean) {
    val icon = when {
        charging -> Icons.Filled.BatteryChargingFull
        percent <= 15 -> Icons.Filled.BatteryAlert
        else -> Icons.Filled.BatteryFull
    }
    Icon(
        icon,
        contentDescription = null,
        tint = if (percent <= 15 && !charging) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp),
    )
}
