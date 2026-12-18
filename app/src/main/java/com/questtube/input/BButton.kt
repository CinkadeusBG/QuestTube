package com.questtube.input

/**
 * B's two meanings (`03-architecture.md` 7, D7 default). A short press acts on release, so holding B to
 * leave a video never flashes the menus first. Held for [holdMs], it fires [Event.HOLD] once and the
 * release that follows does nothing. Pure, so it is unit-tested.
 */
class BButton(private val holdMs: Long = 500) {
    enum class Event { PRESS, HOLD }

    private var downAt = -1L
    private var held = false

    fun update(pressed: Boolean, nowMs: Long): Event? {
        if (pressed) {
            if (downAt < 0) { downAt = nowMs; held = false; return null }
            if (!held && nowMs - downAt >= holdMs) { held = true; return Event.HOLD }
            return null
        }
        if (downAt < 0) return null
        val wasHeld = held
        downAt = -1
        held = false
        return if (wasHeld) null else Event.PRESS
    }
}
