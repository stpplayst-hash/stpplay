package com.stpplay.android.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stpplay.android.R

private val Ink = Color(0xFF0B0B0C)
private val Muted = Color(0xFFA1A1AA)

/**
 * Navegação da TV (e de telas largas): abas no topo, no lugar do menu lateral de emojis.
 * - Aba selecionada: texto branco + ponto dourado.
 * - Aba em foco (controle remoto): pílula branca com texto escuro e leve ampliação.
 * Fica por cima do conteúdo; as telas reservam o espaço com [AdaptiveLayout.contentTop].
 */
@Composable
fun TvTopNavigation(
    currentScreen: Screen,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val layout = adaptiveLayout()
    val compact = layout.isCompactHeight
    val tabs = listOf(
        Screen.Home to stringResource(R.string.nav_home),
        Screen.Live to stringResource(R.string.nav_live),
        Screen.Movies to stringResource(R.string.movies_title),
        Screen.Series to stringResource(R.string.series_title)
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            // Escurece só o topo, para as abas ficarem legíveis sobre a imagem de fundo
            .background(Brush.verticalGradient(listOf(Ink.copy(alpha = 0.85f), Ink.copy(alpha = 0.45f), Color.Transparent)))
            .padding(
                start = layout.edgeEnd(24.dp),
                end = layout.edgeEnd(24.dp),
                top = layout.edgeVertical(12.dp),
                bottom = 12.dp
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(layout.topNavBarHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Marca
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(
                    painter = painterResource(R.drawable.logo),
                    contentDescription = null,
                    modifier = Modifier.size(if (compact) 30.dp else 36.dp).clip(RoundedCornerShape(percent = 24))
                )
                if (!compact) {
                    Text("STP Play", style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold, color = Color.White)
                }
            }

            // Abas
            val navLabel = stringResource(R.string.nav_main)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .selectableGroup()
                    .semantics { contentDescription = navLabel },
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { (screen, label) ->
                    TopTab(label = label, selected = currentScreen == screen, compact = compact) { onNavigate(screen) }
                }
            }

            // Ações
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TopIconButton(Icons.Outlined.Search, stringResource(R.string.nav_search), currentScreen == Screen.Search, compact) { onNavigate(Screen.Search) }
                TvClock(modifier = Modifier.padding(horizontal = 6.dp))
                TopIconButton(Icons.Outlined.Person, stringResource(R.string.my_profile), currentScreen == Screen.Profile, compact) { onNavigate(Screen.Profile) }
                TopIconButton(Icons.Outlined.Settings, stringResource(R.string.settings_title), currentScreen == Screen.Settings, compact) { onNavigate(Screen.Settings) }
            }
        }
    }
}

@Composable
private fun TopTab(label: String, selected: Boolean, compact: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, label = "tabScale")
    val bg by animateColorAsState(if (focused) Color.White else Color.Transparent, label = "tabBg")
    val fg = when {
        focused -> Ink
        selected -> Color.White
        else -> Muted
    }
    Column(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .onFocusChanged { focused = it.isFocused }
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = if (compact) 14.dp else 18.dp, vertical = if (compact) 6.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.titleSmall,
            fontSize = if (compact) 15.sp else 18.sp,
            fontWeight = if (selected || focused) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.SemiBold
        )
        Spacer(Modifier.height(3.dp))
        Box(
            Modifier.size(4.dp).clip(CircleShape)
                .background(if (selected && !focused) MaterialTheme.colorScheme.primary else Color.Transparent)
        )
    }
}

@Composable
private fun TopIconButton(icon: ImageVector, label: String, selected: Boolean, compact: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, label = "iconScale")
    val size = if (compact) 40.dp else 48.dp
    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .size(size)
            .clip(CircleShape)
            .background(if (focused) Color.White else Color.White.copy(alpha = 0.12f))
            .border(2.dp, if (selected && !focused) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
            .onFocusChanged { focused = it.isFocused }
            .selectable(selected = selected, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = if (focused) Ink else Color.White, modifier = Modifier.size(if (compact) 20.dp else 22.dp))
    }
}
