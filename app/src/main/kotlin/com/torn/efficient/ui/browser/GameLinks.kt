package com.torn.efficient.ui.browser

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Opens the in-app browser on a [GameTarget]. Provided once by the app shell
 * so leaf composables do not need callbacks threaded through five layers.
 */
fun interface GameLinkHandler {
    fun open(target: GameTarget)
}

/**
 * No-op default: previews and tests render without a browser. The real
 * handler is provided in [com.torn.efficient.ui.AppRoot].
 */
val LocalGameLinks = staticCompositionLocalOf<GameLinkHandler> { GameLinkHandler { } }
