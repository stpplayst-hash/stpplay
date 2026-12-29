package com.stpplay.android.ui

import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.stpplay.android.R
import com.stpplay.android.data.UserInfo
import com.stpplay.android.ui.theme.*

enum class SettingsCategory(val titleRes: Int, val icon: ImageVector) {
    ACCOUNT(R.string.group_account_content, Icons.Default.AccountCircle),
    PLAYBACK(R.string.playback_settings_title, Icons.AutoMirrored.Filled.PlaylistPlay),
    APPEARANCE(R.string.appearance_settings_title, Icons.Default.Palette),
    LANGUAGE(R.string.language_label, Icons.Default.Language),
    PARENTAL(R.string.parental_control, Icons.Default.Lock),
    BEHAVIOR(R.string.behavior_settings_title, Icons.Default.Tune),
    MAINTENANCE(R.string.maintenance_settings_title, Icons.Default.Speed),
    SUPPORT(R.string.support_label, Icons.Default.SupportAgent)
}

internal val DestructiveRed = Color(0xFFFF453A)

@Composable
fun SettingsScreen(viewModel: PlayerViewModel, onNavigate: (Screen) -> Unit) {
    val context = LocalContext.current
    val layout = adaptiveLayout()
    val channels by viewModel.channels.collectAsState()
    val lockedCategories by viewModel.lockedCategories.collectAsState()
    val updateInterval by viewModel.updateInterval.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val keywordFilters by viewModel.keywordFilters.collectAsState()
    val currentLanguage by viewModel.language.collectAsState()
    val userInfo by viewModel.userInfo.collectAsState()

    var selectedCategory by remember { mutableStateOf(SettingsCategory.ACCOUNT) }

    var showPinDialog by remember { mutableStateOf(false) }
    var pinAction by remember { mutableStateOf("VERIFY") }
    var pinValue by remember { mutableStateOf("") }
    var newPinValue by remember { mutableStateOf("") }
    var pinStep by remember { mutableIntStateOf(1) }
    var pinError by remember { mutableStateOf(false) }

    var showCategoryLockDialog by remember { mutableStateOf(false) }
    var showKeywordsDialog by remember { mutableStateOf(false) }
    var showUpdateIntervalDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    val appVersion = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.2"
        } catch (e: Exception) { "1.2" }
    }
    val openPin: (String) -> Unit = { action -> pinAction = action; pinValue = ""; newPinValue = ""; pinStep = 1; pinError = false; showPinDialog = true }

    if (layout.isWideLayout) {
        Row(modifier = Modifier.fillMaxSize().background(LiveInk)) {
            Spacer(Modifier.width(layout.railReplacementWidth))
            // Coluna das categorias
            Column(
                modifier = Modifier
                    .width(if (layout.isCompactHeight) 250.dp else 300.dp)
                    .fillMaxHeight()
                    .padding(top = layout.contentTop, bottom = layout.edgeVertical(16.dp))
            ) {
                Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall, color = Color.White, modifier = Modifier.padding(start = 14.dp))
                Text(stringResource(R.string.settings_subtitle), style = MaterialTheme.typography.bodySmall, color = LiveMuted, modifier = Modifier.padding(start = 14.dp, top = 2.dp, bottom = 16.dp))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SettingsCategory.entries.forEach { category ->
                        TvCategoryItem(
                            label = stringResource(category.titleRes),
                            icon = category.icon,
                            count = null,
                            selected = selectedCategory == category,
                            onFocus = { selectedCategory = category },
                            onClick = { selectedCategory = category }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                TvCategoryItem(label = stringResource(R.string.logout), icon = Icons.AutoMirrored.Filled.Logout, count = null, selected = false, onFocus = {}, onClick = { showLogoutDialog = true })
                Text(stringResource(R.string.set_version, appVersion), style = MaterialTheme.typography.labelMedium, color = LiveMuted.copy(alpha = 0.6f), modifier = Modifier.padding(start = 14.dp, top = 10.dp))
                Text(APP_CREDIT, style = MaterialTheme.typography.labelSmall, color = LiveMuted.copy(alpha = 0.6f), modifier = Modifier.padding(start = 14.dp, top = 2.dp))
            }
            // Conteúdo da categoria
            AnimatedContent(
                targetState = selectedCategory,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
                label = "settingsContent",
                modifier = Modifier.weight(1f).fillMaxHeight()
            ) { category ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 32.dp, end = layout.edgeEnd(24.dp), top = layout.contentTop, bottom = layout.edgeVertical(24.dp))
                        .widthIn(max = 760.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    when (category) {
                        SettingsCategory.ACCOUNT -> {
                            AccountHeaderCard(userInfo) { onNavigate(Screen.Profile) }
                            AccountSettingsGroup(viewModel, isLoading, updateInterval) { showUpdateIntervalDialog = true }
                            OfflineSettingsGroup(viewModel) { onNavigate(Screen.Downloads) }
                            DeviceSettingsGroup()
                        }
                        SettingsCategory.PLAYBACK -> PlaybackSettingsGroup(viewModel)
                        SettingsCategory.APPEARANCE -> AppearanceSettingsGroup(viewModel)
                        SettingsCategory.LANGUAGE -> LanguageSettingsGroup(viewModel, currentLanguage) { showLanguageDialog = true }
                        SettingsCategory.PARENTAL -> ParentalSettingsGroup(viewModel, openPin)
                        SettingsCategory.BEHAVIOR -> BehaviorSettingsGroup(viewModel)
                        SettingsCategory.MAINTENANCE -> MaintenanceSettingsGroup(viewModel)
                        SettingsCategory.SUPPORT -> SupportSettingsGroup(viewModel, appVersion)
                    }
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(LiveInk)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Column(Modifier.padding(top = 16.dp, start = 4.dp)) {
                Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text(stringResource(R.string.settings_subtitle), style = MaterialTheme.typography.bodyMedium, color = LiveMuted)
            }
            AccountHeaderCard(userInfo) { onNavigate(Screen.Profile) }
            AccountSettingsGroup(viewModel, isLoading, updateInterval) { showUpdateIntervalDialog = true }
            OfflineSettingsGroup(viewModel) { onNavigate(Screen.Downloads) }
            PlaybackSettingsGroup(viewModel)
            AppearanceSettingsGroup(viewModel)
            LanguageSettingsGroup(viewModel, currentLanguage) { showLanguageDialog = true }
            ParentalSettingsGroup(viewModel, openPin)
            BehaviorSettingsGroup(viewModel)
            MaintenanceSettingsGroup(viewModel)
            DeviceSettingsGroup()
            SupportSettingsGroup(viewModel, appVersion)
            SettingsCard {
                SettingsItem(title = stringResource(R.string.logout), icon = Icons.AutoMirrored.Filled.Logout, destructive = true, showChevron = false) { showLogoutDialog = true }
            }
            Text(
                stringResource(R.string.set_version, appVersion),
                style = MaterialTheme.typography.labelMedium,
                color = LiveMuted.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                APP_CREDIT,
                style = MaterialTheme.typography.labelSmall,
                color = LiveMuted.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
            )
            Spacer(Modifier.height(120.dp)) // espaço da barra flutuante
        }
    }

    if (showLogoutDialog) LogoutConfirmDialog(onConfirm = { showLogoutDialog = false; viewModel.logout() }, onDismiss = { showLogoutDialog = false })

    if (showKeywordsDialog) KeywordManagerDialog(keywords = keywordFilters, onAdd = { viewModel.addKeywordFilter(it) }, onRemove = { viewModel.removeKeywordFilter(it) }, onDismiss = { showKeywordsDialog = false })

    if (showPinDialog) {
        val title = stringResource(
            when (pinAction) {
                "CREATE" -> R.string.create_pin
                "CHANGE" -> R.string.change_pin
                else -> R.string.confirm_pin
            }
        )
        val isNewPinStep = pinAction == "CHANGE" && pinStep == 2
        val currentVal = if (isNewPinStep) newPinValue else pinValue
        val onConfirm: () -> Unit = {
            fun wrong(msg: Int) {
                pinError = true
                Toast.makeText(context, context.getString(msg), Toast.LENGTH_SHORT).show()
                pinValue = ""
            }
            when (pinAction) {
                "CREATE" -> if (pinValue.length == 4) { viewModel.setParentalPin(pinValue); showPinDialog = false }
                "VERIFY" -> if (viewModel.verifyParentalPin(pinValue)) { pinError = false; showPinDialog = false; showCategoryLockDialog = true } else wrong(R.string.pin_incorrect_toast)
                "MANAGE_KEYWORDS" -> if (viewModel.verifyParentalPin(pinValue)) { pinError = false; showPinDialog = false; showKeywordsDialog = true } else wrong(R.string.pin_incorrect_toast)
                "CHANGE" -> if (pinStep == 1) {
                    if (viewModel.verifyParentalPin(pinValue)) { pinError = false; pinStep = 2 } else wrong(R.string.current_pin_incorrect)
                } else {
                    if (newPinValue.length == 4) {
                        viewModel.setParentalPin(newPinValue)
                        Toast.makeText(context, context.getString(R.string.pin_changed_success), Toast.LENGTH_SHORT).show()
                        showPinDialog = false
                    } else {
                        Toast.makeText(context, context.getString(R.string.pin_must_be_4_digits), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        StpDialog(
            title = title,
            onDismiss = { showPinDialog = false; pinError = false },
            confirm = stringResource(if (pinAction == "CHANGE" && pinStep == 1) R.string.next else R.string.confirm),
            onConfirm = onConfirm
        ) {
            OutlinedTextField(
                value = currentVal,
                onValueChange = {
                    if (it.length <= 4 && it.all { c -> c.isDigit() }) {
                        if (isNewPinStep) newPinValue = it else pinValue = it
                        if (pinError) pinError = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(if (isNewPinStep) R.string.new_pin else R.string.pin_4_digits)) },
                isError = pinError,
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                shape = RoundedCornerShape(12.dp),
                colors = stpFieldColors()
            )
            if (pinError) Text(stringResource(R.string.pin_incorrect_error), color = DestructiveRed, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
        }
    }

    if (showCategoryLockDialog) {
        var query by remember { mutableStateOf("") }
        val allCategories = remember(channels) { channels.mapNotNull { it.group?.trim() }.filter { it.isNotEmpty() }.distinct().sorted() }
        val shown = remember(allCategories, query) { if (query.isBlank()) allCategories else allCategories.filter { it.contains(query.trim(), ignoreCase = true) } }
        StpDialog(
            title = stringResource(R.string.lock_categories),
            onDismiss = { showCategoryLockDialog = false },
            confirm = stringResource(R.string.ok),
            onConfirm = { showCategoryLockDialog = false },
            dismiss = null
        ) {
            LiveSearchField(value = query, onValueChange = { query = it }, placeholder = stringResource(R.string.set_search_categories), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                items(shown, key = { it }) { category ->
                    SettingsSwitchRow(
                        title = category,
                        icon = null,
                        checked = lockedCategories.contains(category),
                        compact = true
                    ) { viewModel.toggleCategoryLock(category, it) }
                }
            }
        }
    }

    if (showUpdateIntervalDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.auto_update),
            options = listOf(
                0 to stringResource(R.string.update_never),
                6 to stringResource(R.string.update_6h),
                12 to stringResource(R.string.update_12h),
                24 to stringResource(R.string.update_24h),
                48 to stringResource(R.string.update_48h)
            ),
            currentSelected = updateInterval,
            onDismiss = { showUpdateIntervalDialog = false }
        ) { viewModel.setUpdateInterval(it); showUpdateIntervalDialog = false }
    }

    if (showLanguageDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.select_language),
            options = listOf(
                "pt" to stringResource(R.string.portuguese),
                "en" to stringResource(R.string.english),
                "es" to stringResource(R.string.spanish)
            ),
            currentSelected = currentLanguage,
            onDismiss = { showLanguageDialog = false }
        ) {
            viewModel.setLanguage(it)
            showLanguageDialog = false
        }
    }
}

/* ---------------------------------------------------------------- Grupos */

@Composable
fun AccountSettingsGroup(viewModel: PlayerViewModel, isLoading: Boolean, updateInterval: Int, onIntervalClick: () -> Unit) {
    val context = LocalContext.current
    SettingsGroup(stringResource(R.string.group_account_content)) {
        SettingsItem(
            title = stringResource(R.string.update_list),
            icon = Icons.Default.Refresh,
            subtitle = stringResource(if (isLoading) R.string.synchronizing else R.string.reload_content),
            loading = isLoading,
            showChevron = false
        ) {
            viewModel.checkSavedCredentials(force = true)
            Toast.makeText(context, context.getString(R.string.synchronizing), Toast.LENGTH_SHORT).show()
        }
        SettingsDivider()
        val intervalText = when (updateInterval) {
            0 -> stringResource(R.string.update_never)
            6 -> stringResource(R.string.update_6h)
            12 -> stringResource(R.string.update_12h)
            24 -> stringResource(R.string.update_24h)
            48 -> stringResource(R.string.update_48h)
            else -> stringResource(R.string.set_hours_n, updateInterval)
        }
        SettingsItem(stringResource(R.string.auto_update), Icons.Default.Update, value = intervalText, onClick = onIntervalClick)
    }
}

/** Entrada da página Downloads (oculta para quem não pode baixar e não tem nada guardado). */
@Composable
fun OfflineSettingsGroup(viewModel: PlayerViewModel, onOpen: () -> Unit) {
    val block by viewModel.offlineBlock.collectAsState()
    val items by viewModel.offlineItems.collectAsState()
    if (block != com.stpplay.android.data.OfflinePolicy.Block.NONE && items.isEmpty()) return
    SettingsGroup(stringResource(R.string.dl_title)) {
        SettingsItem(
            title = stringResource(R.string.dl_title),
            icon = Icons.Default.DownloadForOffline,
            subtitle = stringResource(R.string.dl_settings_subtitle),
            value = items.size.takeIf { it > 0 }?.toString(),
            onClick = onOpen
        )
    }
}

@Composable
fun DeviceSettingsGroup() {
    val context = LocalContext.current
    val deviceModel = remember { "${Build.MANUFACTURER} ${Build.MODEL}".replaceFirstChar { it.titlecase() } }
    val macAddress = remember { getMacAddress(context) }
    SettingsGroup(stringResource(R.string.set_section_device)) {
        SettingsInfoRow(stringResource(R.string.set_device_model), Icons.Default.Devices, deviceModel)
        SettingsDivider()
        SettingsInfoRow(stringResource(R.string.set_mac), Icons.Default.Dns, macAddress)
    }
}

@Composable
fun ParentalSettingsGroup(viewModel: PlayerViewModel, onAction: (String) -> Unit) {
    val shouldHideLocked by viewModel.shouldHideLockedCategories.collectAsState()
    val keywordFilters by viewModel.keywordFilters.collectAsState()
    val hasPin by viewModel.hasParentalPin.collectAsState()
    SettingsGroup(stringResource(R.string.set_section_parental)) {
        SettingsItem(
            stringResource(R.string.parental_control),
            Icons.Default.Lock,
            subtitle = stringResource(if (hasPin) R.string.manage_locks_pin else R.string.setup_pin_protection)
        ) { if (hasPin) onAction("VERIFY") else onAction("CREATE") }
        SettingsDivider()
        SettingsSwitchRow(
            title = stringResource(R.string.set_hide_locked),
            subtitle = stringResource(R.string.set_hide_locked_desc),
            icon = if (shouldHideLocked) Icons.Default.VisibilityOff else Icons.Default.Visibility,
            checked = shouldHideLocked
        ) { viewModel.setHideLockedCategories(it) }
        SettingsDivider()
        SettingsItem(
            stringResource(R.string.set_keyword_filter),
            Icons.Default.FilterAlt,
            subtitle = pluralStringResource(R.plurals.set_keyword_terms, keywordFilters.size, keywordFilters.size)
        ) { if (hasPin) onAction("MANAGE_KEYWORDS") else onAction("CREATE") }
        if (hasPin) {
            SettingsDivider()
            SettingsItem(stringResource(R.string.change_pin), Icons.Default.Password, subtitle = stringResource(R.string.change_security_code)) { onAction("CHANGE") }
        }
    }
}

@OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun PlaybackSettingsGroup(viewModel: PlayerViewModel) {
    val defaultResizeMode by viewModel.defaultResizeMode.collectAsState()
    val autoPlayNext by viewModel.autoPlayNext.collectAsState()
    val bufferSize by viewModel.bufferSize.collectAsState()
    val decodingMode by viewModel.decodingMode.collectAsState()
    var showResizeDialog by remember { mutableStateOf(false) }
    var showBufferDialog by remember { mutableStateOf(false) }
    var showDecodingDialog by remember { mutableStateOf(false) }
    val fit = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
    val zoom = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    val fill = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL
    SettingsGroup(stringResource(R.string.playback_settings_title)) {
        val resizeLabel = stringResource(when (defaultResizeMode) { zoom -> R.string.set_resize_zoom; fill -> R.string.set_resize_fill; else -> R.string.set_resize_fit })
        SettingsItem(stringResource(R.string.set_resize_default), Icons.Default.AspectRatio, value = resizeLabel) { showResizeDialog = true }
        SettingsDivider()
        SettingsItem(stringResource(R.string.set_buffer), Icons.Default.Timer, subtitle = stringResource(if (bufferSize == 0) R.string.set_buffer_short else R.string.set_buffer_long)) { showBufferDialog = true }
        SettingsDivider()
        SettingsItem(stringResource(R.string.set_decoding), Icons.Default.Memory, subtitle = stringResource(if (decodingMode == 0) R.string.set_decoding_hw else R.string.set_decoding_sw)) { showDecodingDialog = true }
        SettingsDivider()
        SettingsSwitchRow(stringResource(R.string.set_autoplay), Icons.AutoMirrored.Filled.PlaylistPlay, autoPlayNext, subtitle = stringResource(R.string.set_autoplay_desc)) { viewModel.setAutoPlayNext(it) }
    }
    if (showResizeDialog) SingleChoiceDialog(
        stringResource(R.string.set_resize_default),
        listOf(fit to stringResource(R.string.set_resize_fit_long), zoom to stringResource(R.string.set_resize_zoom_long), fill to stringResource(R.string.set_resize_fill_long)),
        defaultResizeMode,
        onDismiss = { showResizeDialog = false }
    ) { viewModel.setDefaultResizeMode(it); showResizeDialog = false }
    if (showBufferDialog) SingleChoiceDialog(
        stringResource(R.string.set_buffer),
        listOf(0 to stringResource(R.string.set_buffer_short), 1 to stringResource(R.string.set_buffer_long)),
        bufferSize,
        onDismiss = { showBufferDialog = false }
    ) { viewModel.setBufferSize(it); showBufferDialog = false }
    if (showDecodingDialog) SingleChoiceDialog(
        stringResource(R.string.set_decoding),
        listOf(0 to stringResource(R.string.set_decoding_hw), 1 to stringResource(R.string.set_decoding_sw)),
        decodingMode,
        onDismiss = { showDecodingDialog = false }
    ) { viewModel.setDecodingMode(it); showDecodingDialog = false }
}

@Composable
fun AppearanceSettingsGroup(viewModel: PlayerViewModel) {
    val showClock by viewModel.showClock.collectAsState()
    val posterSize by viewModel.posterSize.collectAsState()
    val themeColor by viewModel.themeColor.collectAsState()
    val isLargeText by viewModel.largeTextMode.collectAsState()
    var showPosterSizeDialog by remember { mutableStateOf(false) }
    var showColorDialog by remember { mutableStateOf(false) }
    val colors = listOf(
        0xFFFFD60A to stringResource(R.string.set_color_gold),
        0xFF007AFF to stringResource(R.string.set_color_blue),
        0xFFFF3B30 to stringResource(R.string.set_color_red),
        0xFF34C759 to stringResource(R.string.set_color_green)
    )
    SettingsGroup(stringResource(R.string.appearance_settings_title)) {
        SettingsSwitchRow(stringResource(R.string.set_clock), Icons.Default.AccessTime, showClock, subtitle = stringResource(R.string.set_clock_desc)) { viewModel.setShowClock(it) }
        SettingsDivider()
        SettingsSwitchRow(stringResource(R.string.large_text_mode), Icons.Default.TextFields, isLargeText, subtitle = stringResource(R.string.large_text_mode_desc)) { viewModel.setLargeTextMode(it) }
        SettingsDivider()
        val sizeLabel = stringResource(when (posterSize) { 0.8f -> R.string.set_size_small; 1.2f -> R.string.set_size_large; else -> R.string.set_size_medium })
        SettingsItem(stringResource(R.string.set_poster_size), Icons.Default.PhotoSizeSelectLarge, value = sizeLabel) { showPosterSizeDialog = true }
        SettingsDivider()
        SettingsItem(
            stringResource(R.string.set_theme_color),
            Icons.Default.Palette,
            value = colors.firstOrNull { it.first == themeColor }?.second,
            trailingDot = Color(themeColor)
        ) { showColorDialog = true }
    }
    if (showPosterSizeDialog) SingleChoiceDialog(
        stringResource(R.string.set_poster_size),
        listOf(0.8f to stringResource(R.string.set_size_small), 1.0f to stringResource(R.string.set_size_medium), 1.2f to stringResource(R.string.set_size_large)),
        posterSize,
        onDismiss = { showPosterSizeDialog = false }
    ) { viewModel.setPosterSize(it); showPosterSizeDialog = false }
    if (showColorDialog) SingleChoiceDialog(
        stringResource(R.string.set_theme_color),
        colors,
        themeColor,
        onDismiss = { showColorDialog = false },
        swatch = { Color(it) }
    ) { viewModel.setThemeColor(it); showColorDialog = false }
}

@Composable
fun BehaviorSettingsGroup(viewModel: PlayerViewModel) {
    val startOnBoot by viewModel.startOnBoot.collectAsState()
    val resumeLastChannel by viewModel.resumeLastChannel.collectAsState()
    val sleepTimerMinutes by viewModel.sleepTimerMinutes.collectAsState()
    var showSleepDialog by remember { mutableStateOf(false) }
    SettingsGroup(stringResource(R.string.behavior_settings_title)) {
        SettingsSwitchRow(stringResource(R.string.set_start_boot), Icons.Default.PowerSettingsNew, startOnBoot, subtitle = stringResource(R.string.set_start_boot_desc)) { viewModel.setStartOnBoot(it) }
        SettingsDivider()
        SettingsSwitchRow(stringResource(R.string.set_resume_last), Icons.Default.History, resumeLastChannel, subtitle = stringResource(R.string.set_resume_last_desc)) { viewModel.setResumeLastChannel(it) }
        SettingsDivider()
        SettingsItem(
            stringResource(R.string.set_sleep),
            Icons.Default.Snooze,
            value = if (sleepTimerMinutes > 0) stringResource(R.string.set_sleep_in, sleepTimerMinutes) else stringResource(R.string.set_sleep_off)
        ) { showSleepDialog = true }
    }
    if (showSleepDialog) SingleChoiceDialog(
        stringResource(R.string.set_sleep),
        listOf(0 to stringResource(R.string.set_sleep_off)) + listOf(15, 30, 60, 90).map { it to stringResource(R.string.set_minutes_n, it) },
        sleepTimerMinutes,
        onDismiss = { showSleepDialog = false }
    ) { viewModel.startSleepTimer(it); showSleepDialog = false }
}

@Composable
fun MaintenanceSettingsGroup(viewModel: PlayerViewModel) {
    val context = LocalContext.current
    val downloadSpeed by viewModel.downloadSpeed.collectAsState()
    val customUA by viewModel.customUserAgent.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    var showUADialog by remember { mutableStateOf(false) }
    SettingsGroup(stringResource(R.string.maintenance_settings_title)) {
        SettingsItem(
            stringResource(R.string.set_speed_test),
            Icons.Default.Speed,
            value = when {
                isLoading -> stringResource(R.string.set_speed_testing)
                downloadSpeed > 0 -> String.format(java.util.Locale.US, "%.1f Mbps", downloadSpeed)
                downloadSpeed < 0 -> stringResource(R.string.set_speed_error)
                else -> stringResource(R.string.set_speed_ready)
            },
            loading = isLoading,
            showChevron = false
        ) { viewModel.runSpeedTest() }
        SettingsDivider()
        SettingsItem(
            stringResource(R.string.set_user_agent),
            Icons.Default.Http,
            subtitle = if (customUA.isNullOrBlank()) stringResource(R.string.set_user_agent_default) else customUA!!
        ) { showUADialog = true }
        SettingsDivider()
        SettingsItem(stringResource(R.string.set_clear_cache), Icons.Default.DeleteSweep, subtitle = stringResource(R.string.set_clear_cache_desc), showChevron = false) {
            viewModel.clearImageCache()
            Toast.makeText(context, context.getString(R.string.set_cache_cleared), Toast.LENGTH_SHORT).show()
        }
    }
    if (showUADialog) {
        var uaValue by remember { mutableStateOf(customUA ?: "") }
        StpDialog(
            title = stringResource(R.string.set_user_agent),
            onDismiss = { showUADialog = false },
            confirm = stringResource(R.string.set_save),
            onConfirm = { viewModel.setCustomUserAgent(uaValue); showUADialog = false }
        ) {
            OutlinedTextField(
                value = uaValue,
                onValueChange = { uaValue = it },
                placeholder = { Text(stringResource(R.string.set_user_agent_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = stpFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun SupportSettingsGroup(viewModel: PlayerViewModel, appVersion: String) {
    val context = LocalContext.current
    var showAboutDialog by remember { mutableStateOf(false) }

    SettingsGroup(stringResource(R.string.support_label)) {
        SettingsItem(
            title = stringResource(R.string.contact_support),
            icon = Icons.Default.SupportAgent,
            subtitle = stringResource(R.string.contact_support_desc),
            onClick = {
                try {
                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://wa.link/k6h325"))
                    context.startActivity(intent)
                } catch (e: Exception) {
                    Toast.makeText(context, context.getString(R.string.could_not_open_link), Toast.LENGTH_SHORT).show()
                }
            }
        )
        SettingsDivider()
        SettingsItem(
            title = stringResource(R.string.about_the_app),
            icon = Icons.Default.Info,
            value = stringResource(R.string.set_version, appVersion),
            onClick = { showAboutDialog = true }
        )
        SettingsDivider()
        SettingsItem(
            title = "Procurar Atualizações",
            icon = Icons.Default.Update,
            subtitle = "Verificar se há uma nova versão",
            showChevron = false,
            onClick = {
                viewModel.manualCheckForUpdates()
                Toast.makeText(context, "Verificando...", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showAboutDialog) {
        StpDialog(
            title = null,
            onDismiss = { showAboutDialog = false },
            confirm = stringResource(R.string.set_close),
            onConfirm = { showAboutDialog = false },
            dismiss = null
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                AnimatedLogo(size = 64.dp)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(stringResource(R.string.set_version, appVersion), style = MaterialTheme.typography.bodySmall, color = LiveMuted)
                Text(APP_CREDIT, style = MaterialTheme.typography.bodySmall, color = LiveMuted)
            }
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.disclaimer_title), style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.padding(bottom = 6.dp))
            Text(stringResource(R.string.disclaimer_body), style = MaterialTheme.typography.bodySmall, color = LiveMuted)
        }
    }
}

@Composable
fun LanguageSettingsGroup(viewModel: PlayerViewModel, currentLanguage: String, onClick: () -> Unit) {
    val languageName = when (currentLanguage) {
        "en" -> stringResource(R.string.english)
        "es" -> stringResource(R.string.spanish)
        else -> stringResource(R.string.portuguese)
    }
    SettingsGroup(stringResource(R.string.language_label)) {
        SettingsItem(title = stringResource(R.string.select_language), icon = Icons.Default.Language, value = languageName, onClick = onClick)
    }
}

/* ---------------------------------------------------------------- Perfil */

@Composable
fun ProfileScreen(viewModel: PlayerViewModel, onNavigate: (Screen) -> Unit) {
    val userInfo by viewModel.userInfo.collectAsState()
    val layout = adaptiveLayout()
    var showLogoutDialog by remember { mutableStateOf(false) }
    val dash = "—"

    Box(modifier = Modifier.fillMaxSize().background(LiveInk)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (layout.isWideLayout) Modifier else Modifier.statusBarsPadding())
                .verticalScroll(rememberScrollState())
                .padding(
                    start = if (layout.isWideLayout) layout.railReplacementWidth + 16.dp else 16.dp,
                    end = layout.edgeEnd(16.dp),
                    top = if (layout.isWideLayout) layout.contentTop else 12.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsRoundButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back_label)) { onNavigate(Screen.Home) }
                    Spacer(Modifier.width(14.dp))
                    Text(stringResource(R.string.my_profile), style = MaterialTheme.typography.headlineSmall, color = Color.White)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    AvatarCircle(userInfo?.username, size = if (layout.isCompactHeight) 72.dp else 96.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(userInfo?.username ?: stringResource(R.string.prof_user), style = MaterialTheme.typography.headlineSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(8.dp))
                    StatusPill(isTrial = userInfo?.isTrial == true)
                }

                SettingsCard {
                    SettingsInfoRow(stringResource(R.string.prof_status), Icons.Default.Info, userInfo?.status?.takeIf { it.isNotBlank() } ?: stringResource(R.string.prof_active))
                    SettingsDivider()
                    SettingsInfoRow(stringResource(R.string.prof_started), Icons.Default.CalendarToday, userInfo?.createdAt?.takeIf { it.isNotBlank() } ?: dash)
                    SettingsDivider()
                    SettingsInfoRow(stringResource(R.string.prof_expiry), Icons.Default.Event, userInfo?.expiryDate?.takeIf { it.isNotBlank() } ?: dash)
                    SettingsDivider()
                    val max = userInfo?.maxConnections ?: 1
                    val maxLabel = if (max <= 0 || max > 100) stringResource(R.string.prof_unlimited) else max.toString()
                    SettingsInfoRow(stringResource(R.string.prof_connections), Icons.Default.Devices, "${userInfo?.activeConnections ?: 0} / $maxLabel")
                }

                SettingsGroup(stringResource(R.string.prof_manage)) {
                    SettingsItem(stringResource(R.string.prof_switch), Icons.Default.SwitchAccount, subtitle = stringResource(R.string.prof_switch_desc)) { viewModel.logoutProfile() }
                    SettingsDivider()
                    SettingsItem(stringResource(R.string.logout), Icons.AutoMirrored.Filled.Logout, subtitle = stringResource(R.string.prof_logout_desc), destructive = true, showChevron = false) { showLogoutDialog = true }
                }
                Spacer(Modifier.height(if (layout.isWideLayout) 32.dp else 120.dp))
            }
        }
    }

    if (showLogoutDialog) LogoutConfirmDialog(onConfirm = { showLogoutDialog = false; viewModel.logout() }, onDismiss = { showLogoutDialog = false })
}

/* ---------------------------------------------------------------- Componentes */

/** Cartão da conta no topo das definições: avatar, nome, estado e vencimento. */
@Composable
private fun AccountHeaderCard(userInfo: UserInfo?, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(if (focused) Color.White else LiveSurface, label = "accBg")
    val fg = if (focused) LiveInk else Color.White
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarCircle(userInfo?.username, size = 52.dp, inverted = focused)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(userInfo?.username ?: stringResource(R.string.prof_user), style = MaterialTheme.typography.titleMedium, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val expiry = userInfo?.expiryDate?.takeIf { it.isNotBlank() && it != "N/A" }
            val line = buildString {
                append(if (userInfo?.isTrial == true) stringResource(R.string.set_account_trial) else stringResource(R.string.set_account_active))
                if (expiry != null) append(" · ").append(stringResource(R.string.set_expires, expiry))
            }
            Text(line, style = MaterialTheme.typography.bodySmall, color = if (focused) LiveInk.copy(alpha = 0.65f) else LiveMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = if (focused) LiveInk else LiveMuted)
    }
}

@Composable
private fun AvatarCircle(name: String?, size: androidx.compose.ui.unit.Dp, inverted: Boolean = false) {
    val initial = name?.trim()?.firstOrNull()?.uppercaseChar()
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(if (inverted) LiveInk else LiveSurfaceHigh),
        contentAlignment = Alignment.Center
    ) {
        if (initial != null) {
            Text(initial.toString(), style = if (size > 64.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge, color = Color.White)
        } else {
            Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
        }
    }
}

@Composable
private fun StatusPill(isTrial: Boolean) {
    Row(
        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(LiveSurfaceHigh).padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(if (isTrial) MaterialTheme.colorScheme.primary else Color(0xFF34C759)))
        Text(stringResource(if (isTrial) R.string.set_account_trial else R.string.set_account_active), style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}

/** Seção: título discreto + cartão. */
@Composable
fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall, color = LiveMuted, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        SettingsCard(content)
    }
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(LiveSurface).padding(vertical = 4.dp), content = content)
}

@Composable
private fun SettingsDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 64.dp, end = 16.dp).height(1.dp).background(Color.White.copy(alpha = 0.06f)))
}

@Composable
private fun SettingsIconTile(icon: ImageVector, focused: Boolean, destructive: Boolean = false, loading: Boolean = false) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) LiveInk.copy(alpha = 0.08f) else if (destructive) DestructiveRed.copy(alpha = 0.14f) else LiveSurfaceHigh),
        contentAlignment = Alignment.Center
    ) {
        if (loading) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = if (focused) LiveInk else Color.White, strokeWidth = 2.dp)
        else Icon(icon, null, tint = if (destructive) DestructiveRed else if (focused) LiveInk else Color.White, modifier = Modifier.size(20.dp))
    }
}

/** Linha de definição: ícone, título, descrição ou valor à direita. Foco (TV): fundo branco. */
@Composable
fun SettingsItem(
    title: String,
    icon: ImageVector,
    subtitle: String? = null,
    value: String? = null,
    loading: Boolean = false,
    destructive: Boolean = false,
    showChevron: Boolean = true,
    trailingDot: Color? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(if (focused) Color.White else Color.Transparent, label = "setBg")
    val titleColor = when { focused -> LiveInk; destructive -> DestructiveRed; else -> Color.White }
    val mutedColor = if (focused) LiveInk.copy(alpha = 0.6f) else LiveMuted
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .onFocusChanged { focused = it.isFocused }
            .clickable(enabled = !loading, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconTile(icon, focused, destructive, loading)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = titleColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = mutedColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (trailingDot != null) {
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(14.dp).clip(CircleShape).background(trailingDot))
        }
        if (!value.isNullOrBlank()) {
            Spacer(Modifier.width(10.dp))
            Text(value, style = MaterialTheme.typography.bodyMedium, color = mutedColor, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 180.dp))
        }
        if (showChevron) {
            Spacer(Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = mutedColor, modifier = Modifier.size(20.dp))
        }
    }
}

/** Linha só de leitura (rótulo à esquerda, valor à direita). */
@Composable
private fun SettingsInfoRow(label: String, icon: ImageVector, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).heightIn(min = 36.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconTile(icon, focused = false)
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Color.White, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = LiveMuted, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.widthIn(max = 220.dp))
    }
}

/** Linha com interruptor: a linha inteira é o alvo (um só foco na TV). */
@Composable
private fun SettingsSwitchRow(
    title: String,
    icon: ImageVector?,
    checked: Boolean,
    subtitle: String? = null,
    compact: Boolean = false,
    onChange: (Boolean) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(if (focused) Color.White else Color.Transparent, label = "swBg")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .onFocusChanged { focused = it.isFocused }
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = if (compact) 48.dp else 56.dp)
            .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            SettingsIconTile(icon, focused)
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = if (focused) LiveInk else Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = if (focused) LiveInk.copy(alpha = 0.6f) else LiveMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = LiveInk,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = if (focused) LiveInk.copy(alpha = 0.5f) else LiveMuted,
                uncheckedTrackColor = if (focused) LiveInk.copy(alpha = 0.1f) else LiveSurfaceHigh,
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun SettingsRoundButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (focused) Color.White else LiveSurface)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = if (focused) LiveInk else Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun stpFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = Color.White,
    unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
    focusedLabelColor = Color.White,
    unfocusedLabelColor = LiveMuted,
    cursorColor = MaterialTheme.colorScheme.primary,
    focusedContainerColor = LiveSurfaceHigh,
    unfocusedContainerColor = LiveSurfaceHigh,
    focusedPlaceholderColor = LiveMuted,
    unfocusedPlaceholderColor = LiveMuted,
    errorBorderColor = DestructiveRed,
    errorLabelColor = DestructiveRed
)

/** Diálogo no visual do app: título, conteúdo, botões à direita. */
@Composable
internal fun StpDialog(
    title: String?,
    onDismiss: () -> Unit,
    confirm: String,
    onConfirm: () -> Unit,
    dismiss: String? = stringResource(R.string.cancel),
    confirmDestructive: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val isTv = adaptiveLayout().isTv
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(LiveSurface)
                .padding(24.dp)
        ) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                Spacer(Modifier.height(14.dp))
            }
            Column(Modifier.weight(1f, fill = false), content = content)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
                if (dismiss != null) HeroButton(text = dismiss, icon = Icons.Default.Close, primary = false, isTv = isTv, onClick = onDismiss)
                HeroButton(
                    text = confirm,
                    icon = if (confirmDestructive) Icons.AutoMirrored.Filled.Logout else Icons.Default.Check,
                    primary = !confirmDestructive,
                    isTv = isTv,
                    onClick = onConfirm
                )
            }
        }
    }
}

@Composable
private fun LogoutConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    StpDialog(
        title = stringResource(R.string.set_logout_title),
        onDismiss = onDismiss,
        confirm = stringResource(R.string.logout),
        onConfirm = onConfirm,
        confirmDestructive = true
    ) {
        Text(stringResource(R.string.set_logout_text), style = MaterialTheme.typography.bodyMedium, color = LiveMuted)
    }
}

@Composable
fun <T> SingleChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    currentSelected: T,
    onDismiss: () -> Unit = {},
    swatch: ((T) -> Color)? = null,
    onSelect: (T) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(LiveSurface)
                .padding(vertical = 20.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.padding(horizontal = 24.dp))
            Spacer(Modifier.height(10.dp))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
                options.forEach { (value, label) ->
                    val selected = currentSelected == value
                    var focused by remember { mutableStateOf(false) }
                    val bg by animateColorAsState(if (focused) Color.White else Color.Transparent, label = "choiceBg")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(bg)
                            .onFocusChanged { focused = it.isFocused }
                            .clickable { onSelect(value) }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (swatch != null) {
                            Box(Modifier.size(18.dp).clip(CircleShape).background(swatch(value)))
                            Spacer(Modifier.width(12.dp))
                        }
                        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = if (focused) LiveInk else Color.White, modifier = Modifier.weight(1f))
                        if (selected) Icon(Icons.Default.Check, null, tint = if (focused) LiveInk else MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun KeywordManagerDialog(keywords: Set<String>, onAdd: (String) -> Unit, onRemove: (String) -> Unit, onDismiss: () -> Unit) {
    var newKeyword by remember { mutableStateOf("") }
    val add = { if (newKeyword.isNotBlank()) { onAdd(newKeyword.trim()); newKeyword = "" } }
    StpDialog(
        title = stringResource(R.string.set_keyword_dialog_title),
        onDismiss = onDismiss,
        confirm = stringResource(R.string.set_close),
        onConfirm = onDismiss,
        dismiss = null
    ) {
        Text(stringResource(R.string.set_keyword_dialog_desc), style = MaterialTheme.typography.bodySmall, color = LiveMuted)
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = newKeyword,
            onValueChange = { newKeyword = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.set_keyword_hint)) },
            trailingIcon = {
                IconButton(onClick = add) { Icon(Icons.Default.Add, stringResource(R.string.set_add), tint = Color.White) }
            },
            keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { add() }),
            shape = RoundedCornerShape(12.dp),
            colors = stpFieldColors()
        )
        Spacer(Modifier.height(12.dp))
        if (keywords.isEmpty()) {
            Text(stringResource(R.string.set_keyword_empty), style = MaterialTheme.typography.bodySmall, color = LiveMuted, modifier = Modifier.padding(vertical = 8.dp))
        } else {
            LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                items(keywords.toList().sorted(), key = { it }) { keyword ->
                    var focused by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (focused) Color.White else Color.Transparent)
                            .onFocusChanged { focused = it.isFocused }
                            .clickable(onClickLabel = stringResource(R.string.set_remove)) { onRemove(keyword) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(keyword, style = MaterialTheme.typography.bodyLarge, color = if (focused) LiveInk else Color.White, modifier = Modifier.weight(1f))
                        Icon(Icons.Default.Delete, stringResource(R.string.set_remove), tint = DestructiveRed, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}
