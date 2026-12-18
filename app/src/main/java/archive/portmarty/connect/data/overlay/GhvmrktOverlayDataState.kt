package archive.portmarty.connect.data.overlay

/** Runtime state of the WebView overlay. Always starts Pending; never persisted directly. */
sealed class GhvmrktOverlayDataState {
    /** Collecting device data — WebView is mounted but transparent. */
    object Pending : GhvmrktOverlayDataState()
    /** Server redirected to a real URL — user stays in WebView. */
    object Active : GhvmrktOverlayDataState()
    /** Server signalled rejection (title "app") — show WebView with close button. */
    object Preview : GhvmrktOverlayDataState()
    /** Overlay dismissed — show native app. */
    object Closed : GhvmrktOverlayDataState()
}
