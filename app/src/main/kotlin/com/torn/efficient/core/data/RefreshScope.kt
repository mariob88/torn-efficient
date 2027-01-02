package com.torn.efficient.core.data

/**
 * The slices of data that the in-app browser can make stale by letting the
 * player act on Torn.
 *
 * Declared next to the model because [com.torn.efficient.ui.browser.GameTarget]
 * carries the mapping (`target.refresh`), while the emission side
 * (`RefreshBus`, plan Phase 2) lives in this package and is consumed by the
 * ViewModels. Keeping the enum here avoids a `core → ui` dependency.
 */
enum class RefreshScope {
    STATUS,
    EVENTS,
    CHAIN,
    STOCKS,
}
