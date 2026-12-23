package dev.voomix.clawd.pet

enum class OverlayState {
    STOPPED,
    STARTING,
    VISIBLE,
}

class OverlayLifecycle {
    var state: OverlayState = OverlayState.STOPPED
        private set

    fun beginStart(hasOverlayPermission: Boolean): Boolean {
        if (!hasOverlayPermission || state != OverlayState.STOPPED) return false
        state = OverlayState.STARTING
        return true
    }

    fun markVisible() {
        check(state == OverlayState.STARTING) { "Overlay must be attached before it becomes visible." }
        state = OverlayState.VISIBLE
    }

    fun stop(): Boolean {
        val wasVisible = state == OverlayState.VISIBLE
        state = OverlayState.STOPPED
        return wasVisible
    }
}
