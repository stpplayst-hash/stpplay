package com.stpplay.android.ui

import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.res.stringResource
import com.stpplay.android.R
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stpplay.android.ui.theme.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.key.*

// Barra de navegação flutuante do celular.

@Composable
fun PremiumBottomNavigation(currentScreen: Screen, onScreenSelected: (Screen) -> Unit) {
    val items = listOf(
        Triple(Screen.Home, stringResource(R.string.nav_home), Icons.Outlined.Home),
        Triple(Screen.Live, stringResource(R.string.nav_live), Icons.Outlined.Tv),
        Triple(Screen.Movies, stringResource(R.string.movies_title), Icons.Outlined.Movie),
        Triple(Screen.Series, stringResource(R.string.series_title), Icons.Outlined.VideoLibrary),
        Triple(Screen.Settings, stringResource(R.string.settings_title), Icons.Outlined.Settings)
    )
    val navLabel = stringResource(R.string.nav_main)
    val pill = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .shadow(24.dp, pill, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(pill)
                .background(Color(0xFF1C1C1F).copy(alpha = 0.94f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), pill)
                .padding(horizontal = 6.dp)
                .semantics { contentDescription = navLabel },
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (screen, label, outlinedIcon) ->
                val selected = currentScreen == screen
                val tint by animateColorAsState(
                    if (selected) Color.White else Color(0xFFA1A1AA), label = "navTint"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                        .selectable(
                            selected = selected,
                            role = androidx.compose.ui.semantics.Role.Tab,
                            onClick = { onScreenSelected(screen) }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (selected) screen.icon else outlinedIcon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = label,
                        color = tint,
                        style = MaterialTheme.typography.labelMedium,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    )
                }
            }
        }
    }
}
