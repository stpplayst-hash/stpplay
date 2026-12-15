package com.stpplay.android.ui

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Fonte única para decisões de layout. Separa duas perguntas que antes eram misturadas:
 *
 * - [isTv]: o aparelho é uma TV (controle remoto, vista a ~3 m, overscan)? Vem do sistema, não do tamanho.
 * - [isWideLayout]: a tela é larga o bastante para menu lateral e conteúdo lado a lado?
 *   Vale para TV, tablet e celular deitado.
 *
 * Use [isTv] para tudo que depende do controle remoto (foco automático, margens de overscan,
 * tamanho de texto lido de longe) e [isWideLayout] para a estrutura da tela.
 */
@Immutable
data class AdaptiveLayout(
    val isTv: Boolean,
    val widthDp: Int,
    val heightDp: Int,
    val isLandscape: Boolean
) {
    /** Menu lateral + conteúdo lado a lado. Mesmo critério de antes, agora centralizado. */
    val isWideLayout: Boolean get() = isTv || isLandscape || widthDp > WIDE_BREAKPOINT_DP

    /** Tela larga de verdade (TV ou tablet), não só celular deitado. */
    val isLargeScreen: Boolean get() = isTv || widthDp > WIDE_BREAKPOINT_DP

    /** Pouca altura útil (celular deitado): comprimir cabeçalhos e espaçamentos verticais. */
    val isCompactHeight: Boolean get() = heightDp < COMPACT_HEIGHT_DP

    /**
     * Margem lateral do conteúdo.
     * - TV: o menu lateral já protege a esquerda; 24dp separam o conteúdo dele.
     * - Celular deitado: 16dp (o recorte da câmera é tratado à parte, na raiz do app).
     * - Celular em pé: 20dp.
     */
    val gutter: Dp get() = when {
        isTv -> 24.dp
        isWideLayout -> 16.dp
        else -> 20.dp
    }

    /** Margem segura nas bordas da TV contra overscan (~5% da largura e da altura). Zero fora da TV. */
    val safeHorizontal: Dp get() = if (isTv) 48.dp else 0.dp
    val safeVertical: Dp get() = if (isTv) 27.dp else 0.dp

    /** Distância até a borda direita: o valor do design, mas nunca dentro da área de overscan da TV. */
    fun edgeEnd(design: Dp): Dp = maxOf(design, safeHorizontal)

    /** Distância até a borda de cima/baixo: o valor do design, mas nunca dentro da área de overscan da TV. */
    fun edgeVertical(design: Dp): Dp = maxOf(design, safeVertical)

    /** Altura das abas do topo (TV e telas largas). */
    val topNavBarHeight: Dp get() = if (isCompactHeight) 48.dp else 60.dp

    /** Onde o conteúdo começa nas telas com abas no topo: abaixo da barra, que fica por cima. */
    val contentTop: Dp get() = edgeVertical(12.dp) + topNavBarHeight + 16.dp

    /** Margem à esquerda que antes era ocupada pelo menu lateral: só a área segura da TV. */
    val railReplacementWidth: Dp get() = safeHorizontal

    companion object {
        const val WIDE_BREAKPOINT_DP = 720
        const val COMPACT_HEIGHT_DP = 500
    }
}

val LocalAdaptiveLayout = staticCompositionLocalOf<AdaptiveLayout> {
    error("LocalAdaptiveLayout não foi fornecido. Envolva o conteúdo com ProvideAdaptiveLayout { }.")
}

/** Calcula o layout atual. Recalcula quando a configuração muda (rotação, janela redimensionada). */
@Composable
fun rememberAdaptiveLayout(): AdaptiveLayout {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isTv = remember(context) { isTelevision(context) }
    return remember(isTv, configuration.screenWidthDp, configuration.screenHeightDp, configuration.orientation) {
        AdaptiveLayout(
            isTv = isTv,
            widthDp = configuration.screenWidthDp,
            heightDp = configuration.screenHeightDp,
            isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        )
    }
}

/** Atalho para as telas: `val layout = adaptiveLayout()`. */
@Composable
fun adaptiveLayout(): AdaptiveLayout = LocalAdaptiveLayout.current

private fun isTelevision(context: Context): Boolean {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    if (uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION) return true
    val pm = context.packageManager
    return pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
        pm.hasSystemFeature("amazon.hardware.fire_tv")
}
