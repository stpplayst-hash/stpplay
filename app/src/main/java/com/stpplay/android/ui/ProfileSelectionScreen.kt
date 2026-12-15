package com.stpplay.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.stpplay.android.R
import com.stpplay.android.database.ProfileEntity

/** Cores dos avatares. O índice + 1 fica guardado em [ProfileEntity.iconResId]; 0 = cor automática. */
private val ProfilePalette = listOf(
    Color(0xFFE5484D), // vermelho
    Color(0xFF3E8BFF), // azul
    Color(0xFF30A46C), // verde
    Color(0xFFF5A524), // âmbar
    Color(0xFF8E4EC6), // roxo
    Color(0xFF12A594)  // verde-água
)

fun getColorForProfile(id: String): Color = ProfilePalette[Math.abs(id.hashCode()) % ProfilePalette.size]

private fun profileColor(profile: ProfileEntity): Color =
    ProfilePalette.getOrNull(profile.iconResId - 1) ?: getColorForProfile(profile.id)

private const val MAX_PROFILES = 5

@Composable
fun ProfileSelectionScreen(
    profiles: List<ProfileEntity>,
    hasParentalPin: Boolean,
    onVerifyPin: (String) -> Boolean,
    onSelect: (ProfileEntity) -> Unit,
    onCreate: (String, Boolean, Int) -> Unit,
    onUpdate: (ProfileEntity) -> Unit,
    onDelete: (ProfileEntity) -> Unit
) {
    val layout = adaptiveLayout()
    var editMode by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<ProfileEntity?>(null) }
    var deletingProfile by remember { mutableStateOf<ProfileEntity?>(null) }

    var selectedProfileForPin by remember { mutableStateOf<ProfileEntity?>(null) }
    // Ação que espera o PIN (criar perfil ou entrar no modo de edição)
    var pinThen by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun withPin(action: () -> Unit) { if (hasParentalPin) pinThen = action else action() }

    LaunchedEffect(profiles.isEmpty()) { if (profiles.isEmpty()) editMode = false }

    val tileSize = when {
        layout.isTv -> 128.dp
        layout.isCompactHeight -> 84.dp
        else -> 96.dp
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LiveInk)
            .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.06f), Color.Transparent), radius = 1400f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .systemBarsPadding()
                .padding(horizontal = layout.edgeEnd(24.dp), vertical = layout.edgeVertical(24.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedLogo(size = if (layout.isCompactHeight) 36.dp else 44.dp)
                Spacer(Modifier.width(10.dp))
                Text("STP Play", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Color.White)
            }
            Spacer(Modifier.height(if (layout.isCompactHeight) 20.dp else 36.dp))
            Text(
                stringResource(if (editMode) R.string.profile_manage else R.string.who_is_watching),
                style = if (layout.isTv) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(if (layout.isCompactHeight) 20.dp else 32.dp))

            if (profiles.isEmpty()) {
                Text(
                    stringResource(R.string.profile_empty_text),
                    style = MaterialTheme.typography.bodyLarge,
                    color = LiveMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 420.dp)
                )
                Spacer(Modifier.height(28.dp))
                HeroButton(text = stringResource(R.string.create_first_profile), icon = Icons.Default.Add, primary = true, isTv = layout.isTv) {
                    withPin { showCreateDialog = true }
                }
            } else {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.widthIn(max = if (layout.isTv) 900.dp else 560.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (layout.isTv) 32.dp else 20.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    profiles.forEach { profile ->
                        ProfileTile(
                            name = profile.name,
                            initial = profile.name.trim().firstOrNull()?.uppercaseChar()?.toString(),
                            color = profileColor(profile),
                            isKids = profile.isKids,
                            size = tileSize,
                            editMode = editMode
                        ) {
                            when {
                                editMode -> editingProfile = profile
                                !profile.isKids && hasParentalPin -> selectedProfileForPin = profile
                                else -> onSelect(profile)
                            }
                        }
                    }
                    if (profiles.size < MAX_PROFILES && !editMode) {
                        ProfileTile(
                            name = stringResource(R.string.add_label),
                            initial = null,
                            color = null,
                            isKids = false,
                            size = tileSize,
                            editMode = false
                        ) { withPin { showCreateDialog = true } }
                    }
                }
                Spacer(Modifier.height(if (layout.isCompactHeight) 24.dp else 40.dp))
                ManageButton(editMode) {
                    if (editMode) editMode = false else withPin { editMode = true }
                }
            }
        }
    }

    // PIN para entrar num perfil adulto
    selectedProfileForPin?.let { profile ->
        ParentalPinDialog(
            onDismiss = { selectedProfileForPin = null },
            onVerify = { onVerifyPin(it) },
            onSuccess = {
                selectedProfileForPin = null
                onSelect(profile)
            },
            title = stringResource(R.string.protected_profile),
            description = stringResource(R.string.enter_pin_to_access, profile.name)
        )
    }

    // PIN para criar ou gerenciar perfis
    pinThen?.let { action ->
        ParentalPinDialog(
            onDismiss = { pinThen = null },
            onVerify = { onVerifyPin(it) },
            onSuccess = {
                pinThen = null
                action()
            },
            title = stringResource(R.string.restricted_access),
            description = stringResource(R.string.confirm_pin)
        )
    }

    if (showCreateDialog) {
        ProfileEditorDialog(
            title = stringResource(R.string.new_profile),
            initialName = "",
            initialKids = false,
            initialColor = profiles.size % ProfilePalette.size,
            confirm = stringResource(R.string.create_label),
            onDismiss = { showCreateDialog = false },
            onDelete = null
        ) { name, kids, colorIndex ->
            onCreate(name, kids, colorIndex + 1)
            showCreateDialog = false
        }
    }

    editingProfile?.let { profile ->
        ProfileEditorDialog(
            title = stringResource(R.string.profile_edit),
            initialName = profile.name,
            initialKids = profile.isKids,
            initialColor = ProfilePalette.indexOf(profileColor(profile)).coerceAtLeast(0),
            confirm = stringResource(R.string.set_save),
            onDismiss = { editingProfile = null },
            onDelete = { editingProfile = null; deletingProfile = profile }
        ) { name, kids, colorIndex ->
            onUpdate(profile.copy(name = name, isKids = kids, iconResId = colorIndex + 1))
            editingProfile = null
        }
    }

    deletingProfile?.let { profile ->
        Dialog(onDismissRequest = { deletingProfile = null }) {
            Column(
                modifier = Modifier.widthIn(max = 420.dp).clip(RoundedCornerShape(20.dp)).background(LiveSurface).padding(24.dp)
            ) {
                Text(stringResource(R.string.profile_delete_title, profile.name), style = MaterialTheme.typography.titleLarge, color = Color.White)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.profile_delete_text), style = MaterialTheme.typography.bodyMedium, color = LiveMuted)
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
                    HeroButton(text = stringResource(R.string.cancel), icon = Icons.Default.Close, primary = false, isTv = layout.isTv) { deletingProfile = null }
                    HeroButton(text = stringResource(R.string.profile_delete), icon = Icons.Default.Delete, primary = false, isTv = layout.isTv) {
                        onDelete(profile)
                        deletingProfile = null
                    }
                }
            }
        }
    }
}

/**
 * Avatar do perfil: quadrado arredondado com a inicial sobre a cor do perfil.
 * Foco (TV): anel branco afastado + leve ampliação. Modo edição: lápis por cima.
 */
@Composable
private fun ProfileTile(
    name: String,
    initial: String?,
    color: Color?,
    isKids: Boolean,
    size: Dp,
    editMode: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, label = "tileScale")
    val shape = RoundedCornerShape(size * 0.26f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(size + 16.dp)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClickLabel = name, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .border(3.dp, if (focused) Color.White else Color.Transparent, RoundedCornerShape(size * 0.26f + 6.dp))
                .padding(6.dp)
                .size(size)
                .clip(shape)
                .background(
                    if (color != null) Brush.linearGradient(listOf(color, color.copy(alpha = 0.7f).compositeOver(Color.Black)))
                    else Brush.linearGradient(listOf(LiveSurfaceHigh, LiveSurface))
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                initial != null -> Text(initial, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.ExtraBold, color = Color.White)
                color == null -> Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(size * 0.4f))
                else -> Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
            }
            if (isKids) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Outlined.ChildCare, null, tint = Color.White, modifier = Modifier.size(12.dp))
                    Text("Kids", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
            androidx.compose.animation.AnimatedVisibility(visible = editMode, enter = fadeIn() + scaleIn(initialScale = 0.8f), exit = fadeOut() + scaleOut(targetScale = 0.8f)) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.9f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Edit, stringResource(R.string.profile_edit), tint = LiveInk, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
            color = if (focused) Color.White else Color.White.copy(alpha = 0.75f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

private fun Color.compositeOver(background: Color): Color {
    val a = alpha
    return Color(red * a + background.red * (1 - a), green * a + background.green * (1 - a), blue * a + background.blue * (1 - a), 1f)
}

@Composable
private fun ManageButton(editMode: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        when { editMode -> Color.White; focused -> Color.White; else -> Color.Transparent }, label = "manageBg"
    )
    val fg = if (editMode || focused) LiveInk else Color.White
    Row(
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(999.dp))
            .border(1.dp, if (editMode || focused) Color.Transparent else Color.White.copy(alpha = 0.3f), RoundedCornerShape(999.dp))
            .background(bg)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(if (editMode) Icons.Default.Check else Icons.Default.Edit, null, tint = fg, modifier = Modifier.size(18.dp))
        Text(stringResource(if (editMode) R.string.profile_done else R.string.profile_manage), style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

/** Criar ou editar: nome, cor do avatar, modo Kids e (ao editar) apagar. */
@Composable
private fun ProfileEditorDialog(
    title: String,
    initialName: String,
    initialKids: Boolean,
    initialColor: Int,
    confirm: String,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onConfirm: (String, Boolean, Int) -> Unit
) {
    val isTv = adaptiveLayout().isTv
    var name by remember { mutableStateOf(initialName) }
    var kids by remember { mutableStateOf(initialKids) }
    var colorIndex by remember { mutableIntStateOf(initialColor) }
    val submit = { if (name.isNotBlank()) onConfirm(name.trim(), kids, colorIndex) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(LiveSurface)
                .padding(24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(ProfilePalette[colorIndex]),
                    contentAlignment = Alignment.Center
                ) {
                    Text(name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
                Spacer(Modifier.width(14.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
            }
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 20) name = it },
                label = { Text(stringResource(R.string.profile_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                    focusedLabelColor = Color.White,
                    unfocusedLabelColor = LiveMuted,
                    cursorColor = MaterialTheme.colorScheme.primary,
                    focusedContainerColor = LiveSurfaceHigh,
                    unfocusedContainerColor = LiveSurfaceHigh
                )
            )
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.profile_color), style = MaterialTheme.typography.titleSmall, color = LiveMuted)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProfilePalette.forEachIndexed { i, c ->
                    var focused by remember { mutableStateOf(false) }
                    val selected = i == colorIndex
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .border(2.dp, if (selected || focused) Color.White else Color.Transparent, CircleShape)
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(c)
                            .onFocusChanged { focused = it.isFocused }
                            .clickable(role = Role.RadioButton) { colorIndex = i },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            var kidsFocused by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (kidsFocused) Color.White else Color.Transparent)
                    .onFocusChanged { kidsFocused = it.isFocused }
                    .toggleable(value = kids, role = Role.Switch) { kids = it }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.ChildCare, null, tint = if (kidsFocused) LiveInk else Color.White, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.kids_profile), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = if (kidsFocused) LiveInk else Color.White)
                    Text(stringResource(R.string.kids_profile_desc), style = MaterialTheme.typography.bodySmall, color = if (kidsFocused) LiveInk.copy(alpha = 0.6f) else LiveMuted)
                }
                Switch(
                    checked = kids,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = LiveInk,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        checkedBorderColor = Color.Transparent,
                        uncheckedThumbColor = LiveMuted,
                        uncheckedTrackColor = LiveSurfaceHigh,
                        uncheckedBorderColor = Color.Transparent
                    )
                )
            }
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                if (onDelete != null) {
                    var delFocused by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (delFocused) Color.White else Color(0xFFFF453A).copy(alpha = 0.14f))
                            .onFocusChanged { delFocused = it.isFocused }
                            .clickable(onClickLabel = stringResource(R.string.profile_delete), onClick = onDelete),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Delete, stringResource(R.string.profile_delete), tint = Color(0xFFFF453A), modifier = Modifier.size(22.dp))
                    }
                }
                Spacer(Modifier.weight(1f))
                HeroButton(text = stringResource(R.string.cancel), icon = Icons.Default.Close, primary = false, isTv = isTv, onClick = onDismiss)
                Spacer(Modifier.width(10.dp))
                HeroButton(text = confirm, icon = Icons.Default.Check, primary = name.isNotBlank(), isTv = isTv, onClick = submit)
            }
        }
    }
}
