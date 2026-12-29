package com.stpplay.android.ui

import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.stpplay.android.R
import com.stpplay.android.data.AppError

/** Fundo comum do splash e do login: imagem da marca escurecida para o texto ler bem. */
@Composable
private fun LoginBackdrop(strong: Boolean) {
    AsyncImage(
        model = coil.request.ImageRequest.Builder(LocalContext.current)
            .data(R.drawable.fundo_login)
            .crossfade(true)
            .build(),
        contentDescription = null,
        modifier = Modifier.fillMaxSize().blur(radius = 3.dp),
        contentScale = ContentScale.Crop
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to LiveInk.copy(alpha = if (strong) 0.55f else 0.35f),
                    0.55f to LiveInk.copy(alpha = if (strong) 0.85f else 0.6f),
                    1f to LiveInk.copy(alpha = 0.97f)
                )
            )
    )
}

@Composable
fun SplashScreen() {
    Box(modifier = Modifier.fillMaxSize().background(LiveInk), contentAlignment = Alignment.Center) {
        LoginBackdrop(strong = false)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedLogo(size = 132.dp)
            Spacer(Modifier.height(28.dp))
            CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
        }
    }
}

@Composable
fun SetupScreen(viewModel: PlayerViewModel, isLoading: Boolean, error: AppError?) {
    val layout = adaptiveLayout()
    val context = LocalContext.current
    val macAddress = remember { getMacAddress(context) }
    var loginMode by rememberSaveable { mutableIntStateOf(0) } // 0: Xtream, 1: M3U

    Box(modifier = Modifier.fillMaxSize().background(LiveInk)) {
        LoginBackdrop(strong = true)

        if (layout.isWideLayout) {
            // TV / paisagem: marca à esquerda, formulário à direita
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = layout.edgeEnd(48.dp), vertical = layout.edgeVertical(24.dp)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(48.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    BrandMark(logoSize = if (layout.isCompactHeight) 56.dp else 72.dp)
                    Spacer(Modifier.height(if (layout.isCompactHeight) 16.dp else 28.dp))
                    Text(
                        stringResource(R.string.login_welcome),
                        style = if (layout.isCompactHeight) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
                        color = Color.White
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.login_tagline), style = MaterialTheme.typography.bodyLarge, color = LiveMuted)
                    Spacer(Modifier.height(if (layout.isCompactHeight) 16.dp else 28.dp))
                    MacAddressPill(macAddress)
                    Spacer(Modifier.height(12.dp))
                    DisclaimerSection(Modifier.offset(x = (-8).dp))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LoginCard(viewModel, isLoading, error, loginMode, { loginMode = it }, modifier = Modifier.widthIn(max = 460.dp))
                    Spacer(Modifier.height(14.dp))
                    ContactSupportSection(inline = true)
                }
            }
        } else {
            // Celular em pé
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(40.dp))
                BrandMark(logoSize = 64.dp)
                Spacer(Modifier.height(32.dp))
                Column(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.login_title), style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.login_subtitle), style = MaterialTheme.typography.bodyMedium, color = LiveMuted)
                }
                Spacer(Modifier.height(20.dp))
                LoginForm(viewModel, isLoading, error, loginMode, { loginMode = it })
                Spacer(Modifier.height(32.dp))
                ContactSupportSection()
                Spacer(Modifier.height(40.dp))
                Text(stringResource(R.string.mac_address_label, macAddress), style = MaterialTheme.typography.labelMedium, color = LiveMuted)
                DisclaimerSection()
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

/** Logotipo + nome. */
@Composable
private fun BrandMark(logoSize: androidx.compose.ui.unit.Dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AnimatedLogo(size = logoSize)
        Spacer(Modifier.width(12.dp))
        Text("STP Play", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = Color.White)
    }
}

/** Endereço MAC em destaque na TV: é o que o fornecedor costuma pedir. */
@Composable
private fun MacAddressPill(macAddress: String) {
    Column {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Dns, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.mac_address_label, macAddress), style = MaterialTheme.typography.titleSmall, color = Color.White)
        }
        Text(stringResource(R.string.login_mac_hint), style = MaterialTheme.typography.bodySmall, color = LiveMuted, modifier = Modifier.padding(top = 6.dp, start = 2.dp))
    }
}

/** Formulário dentro de um cartão escuro (TV / paisagem). */
@Composable
private fun LoginCard(
    viewModel: PlayerViewModel,
    isLoading: Boolean,
    error: AppError?,
    loginMode: Int,
    onLoginModeChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(LiveInk.copy(alpha = 0.82f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
            .padding(horizontal = 28.dp, vertical = 22.dp)
    ) {
        Text(stringResource(R.string.login_title), style = MaterialTheme.typography.titleLarge, color = Color.White)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.login_subtitle), style = MaterialTheme.typography.bodyMedium, color = LiveMuted)
        Spacer(Modifier.height(20.dp))
        LoginForm(viewModel, isLoading, error, loginMode, onLoginModeChange)
    }
}

/** Seletor Xtream / M3U + campos + erro + botão. */
@Composable
private fun LoginForm(
    viewModel: PlayerViewModel,
    isLoading: Boolean,
    error: AppError?,
    loginMode: Int,
    onLoginModeChange: (Int) -> Unit
) {
    var localError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(loginMode) { localError = null }

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            LoginModeTab(stringResource(R.string.xtream_api), loginMode == 0, Modifier.weight(1f)) { onLoginModeChange(0) }
            LoginModeTab(stringResource(R.string.m3u_list), loginMode == 1, Modifier.weight(1f)) { onLoginModeChange(1) }
        }
        Spacer(Modifier.height(16.dp))

        val fillFields = stringResource(R.string.login_fill_fields)
        AnimatedContent(
            targetState = loginMode,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
            label = "loginForm"
        ) { mode ->
            if (mode == 0) {
                XtreamLoginForm(isLoading) { user, pass ->
                    if (user.isBlank() || pass.isBlank()) localError = fillFields
                    else { localError = null; viewModel.loginXtream(user.trim(), pass) }
                }
            } else {
                M3uLoginForm(isLoading) { name, url ->
                    if (name.isBlank() || url.isBlank()) localError = fillFields
                    else { localError = null; viewModel.loginM3u(name.trim(), url.trim()) }
                }
            }
        }

        val shownError = localError ?: error?.let { appErrorText(it) }
        AnimatedVisibility(visible = shownError != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Column(Modifier.padding(top = 14.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFFF453A).copy(alpha = 0.14f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.ErrorOutline, null, tint = Color(0xFFFF6B61), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(shownError.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Color.White)
                }
                // Assinatura vencida: permite atualizar o estado depois de renovar
                if (localError == null && error?.canRefreshSubscription == true) {
                    TextButton(onClick = { viewModel.refreshSubscriptionStatus() }, enabled = !isLoading, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(Icons.Default.Refresh, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.login_renewed), style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginModeTab(text: String, isSelected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        when {
            isSelected -> Color.White
            focused -> Color.White.copy(alpha = 0.18f)
            else -> Color.Transparent
        },
        label = "tabBg"
    )
    Box(
        modifier = modifier
            .height(44.dp)
            .then(if (focused && isSelected) Modifier.border(2.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(999.dp)) else Modifier)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .onFocusChanged { focused = it.isFocused }
            .clickable(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (isSelected) LiveInk else Color.White.copy(alpha = if (focused) 1f else 0.75f))
    }
}

@Composable
private fun XtreamLoginForm(isLoading: Boolean, onSubmit: (String, String) -> Unit) {
    var user by rememberSaveable { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    val passwordFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val submit = { focusManager.clearFocus(); onSubmit(user, pass) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LoginTextField(
            value = user,
            onValueChange = { user = it },
            label = stringResource(R.string.username),
            icon = Icons.Default.Person,
            enabled = !isLoading,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() })
        )
        LoginTextField(
            value = pass,
            onValueChange = { pass = it },
            label = stringResource(R.string.password),
            icon = Icons.Default.Lock,
            enabled = !isLoading,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            focusRequester = passwordFocus,
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = stringResource(if (showPassword) R.string.login_hide_password else R.string.login_show_password),
                        tint = LiveMuted
                    )
                }
            }
        )
        Spacer(Modifier.height(4.dp))
        LoginButton(stringResource(R.string.login_now), isLoading, onClick = submit)
    }
}

@Composable
private fun M3uLoginForm(isLoading: Boolean, onSubmit: (String, String) -> Unit) {
    var listName by rememberSaveable { mutableStateOf("") }
    var url by rememberSaveable { mutableStateOf("") }
    val urlFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val submit = { focusManager.clearFocus(); onSubmit(listName, url) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LoginTextField(
            value = listName,
            onValueChange = { listName = it },
            label = stringResource(R.string.login_list_name),
            icon = Icons.Default.Description,
            enabled = !isLoading,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { urlFocus.requestFocus() })
        )
        LoginTextField(
            value = url,
            onValueChange = { url = it },
            label = stringResource(R.string.list_url),
            icon = Icons.Default.Link,
            enabled = !isLoading,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            focusRequester = urlFocus
        )
        Spacer(Modifier.height(4.dp))
        LoginButton(stringResource(R.string.login_now), isLoading, onClick = submit)
    }
}

@Composable
private fun LoginTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    enabled: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingIcon: @Composable (() -> Unit)? = null,
    focusRequester: FocusRequester? = null
) {
    var focused by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        label = { Text(label) },
        leadingIcon = { Icon(icon, null, tint = if (focused) Color.White else LiveMuted, modifier = Modifier.size(20.dp)) },
        trailingIcon = trailingIcon,
        enabled = enabled,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = LiveSurfaceHigh,
            unfocusedContainerColor = LiveSurface.copy(alpha = 0.9f),
            disabledContainerColor = LiveSurface.copy(alpha = 0.6f),
            focusedBorderColor = Color.White,
            unfocusedBorderColor = Color.Transparent,
            disabledBorderColor = Color.Transparent,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            disabledTextColor = Color.White.copy(alpha = 0.5f),
            focusedLabelColor = Color.White,
            unfocusedLabelColor = LiveMuted,
            disabledLabelColor = LiveMuted,
            cursorColor = MaterialTheme.colorScheme.primary
        )
    )
}

/** Botão principal: branco com texto escuro; foco (TV) com anel branco afastado. */
@Composable
private fun LoginButton(text: String, isLoading: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, if (focused) Color.White else Color.Transparent, RoundedCornerShape(18.dp))
            .padding(4.dp)
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .onFocusChanged { focused = it.isFocused }
            .clickable(enabled = !isLoading, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = LiveInk, strokeWidth = 2.5.dp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text, style = MaterialTheme.typography.labelLarge, color = LiveInk)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.Login, null, tint = LiveInk, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
fun DisclaimerSection(modifier: Modifier = Modifier) {
    var showDialog by remember { mutableStateOf(false) }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.disclaimer_link),
            style = MaterialTheme.typography.labelMedium,
            color = LiveMuted,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { showDialog = true }
                .padding(horizontal = 8.dp, vertical = 8.dp)
        )
        Text("·  $APP_CREDIT", style = MaterialTheme.typography.labelMedium, color = LiveMuted.copy(alpha = 0.7f), maxLines = 1)
    }
    if (showDialog) {
        Dialog(onDismissRequest = { showDialog = false }) {
            Column(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(LiveSurface)
                    .padding(24.dp)
            ) {
                Text(stringResource(R.string.disclaimer_title), style = MaterialTheme.typography.titleLarge, color = Color.White)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.disclaimer_body), style = MaterialTheme.typography.bodyMedium, color = LiveMuted)
                Spacer(Modifier.height(20.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    HeroButton(text = stringResource(R.string.ok), icon = Icons.Default.Check, primary = true, isTv = adaptiveLayout().isTv) { showDialog = false }
                }
            }
        }
    }
}

@Composable
fun ContactSupportSection(inline: Boolean = false) {
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    // Na TV mostra só o botão (o texto dele já diz tudo), para caber no ecrã
    val content: @Composable () -> Unit = {
        if (!inline) Text(stringResource(R.string.no_account_q), style = MaterialTheme.typography.bodyMedium, color = LiveMuted)
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (focused) Color.White else Color.White.copy(alpha = 0.1f))
                .onFocusChanged { focused = it.isFocused }
                .clickable {
                    try {
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse("https://wa.link/k6h325")))
                    } catch (e: Exception) {
                        Toast.makeText(context, context.getString(R.string.could_not_open_link), Toast.LENGTH_SHORT).show()
                    }
                }
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(22.dp).clip(RoundedCornerShape(percent = 24)), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.logo), null, tint = Color.Unspecified, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.click_here_to_activate), style = MaterialTheme.typography.labelLarge, color = if (focused) LiveInk else Color.White, maxLines = 1, softWrap = false)
        }
    }
    if (inline) {
        content()
    } else {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

/** Frase do erro no idioma do app. */
@Composable
fun appErrorText(error: AppError): String = when (error) {
    AppError.FillCredentials -> stringResource(R.string.login_fill_fields)
    AppError.FillM3u -> stringResource(R.string.err_fill_m3u)
    AppError.InvalidM3u -> stringResource(R.string.err_invalid_m3u)
    is AppError.M3uRetrying -> stringResource(R.string.err_m3u_retrying, error.attempt, error.max)
    AppError.M3uFailed -> stringResource(R.string.err_m3u_failed)
    AppError.WrongCredentials -> stringResource(R.string.err_wrong_credentials)
    AppError.WrongCredentialsOrServerDown -> stringResource(R.string.err_wrong_or_unavailable)
    AppError.NoConnection -> stringResource(R.string.err_no_connection)
    AppError.SubscriptionExpired -> stringResource(R.string.err_subscription_expired)
    is AppError.NotRenewedYet -> stringResource(R.string.err_not_renewed, error.expiryDate)
    AppError.ServerUnreachable -> stringResource(R.string.err_server_unreachable)
    AppError.VerifyFailed -> stringResource(R.string.err_verify_failed)
}
