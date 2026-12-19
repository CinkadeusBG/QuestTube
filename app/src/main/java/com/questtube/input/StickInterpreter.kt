package com.questtube.input

/** What the player is asked to do. The controller and the debug receiver both produce these. */
sealed interface PlayerIntent {
    /** [steps] of 10 seconds; negative goes back. */
    data class Seek(val steps: Int) : PlayerIntent
    /** Jump to a point, from the seek bar or previous. */
    data class SeekTo(val positionMs: Long) : PlayerIntent
    data object TogglePause : PlayerIntent
}

/** What a thumbstick push means, before anything acts on it. */
sealed interface StickEvent {
    /**
     * One sideways step: -1 back, +1 forward. Sent on the push, then on each repeat while held; [repeat] is
     * true for those held-down repeats, so a job that must happen once per push (skipping a Short) can ignore them.
     */
    data class Step(val direction: Int, val repeat: Boolean = false) : StickEvent
    /**
     * The forward and back axis: +1 forward (away from you), -1 back, 0 released. It has no job until
     * Phase 3 (screen distance, D6); it is recognised here so that it can never leak into a seek.
     */
    data class Depth(val direction: Int) : StickEvent
}

/**
 * Turns the four digital thumbstick bits into [StickEvent]s. Pure, so it is unit-tested on the PC.
 *
 * Rules (`03-architecture.md` section 7):
 * - A push belongs to one axis. The first direction to register owns the stick until every bit is clear.
 *   If a diagonal arrives with both axes in the same frame, sideways wins: seeking is what the stick
 *   is for while watching.
 * - A sideways flick is one step. Held, it repeats every [repeatIntervalMs] after [repeatDelayMs].
 */
class StickInterpreter(
    private val repeatDelayMs: Long = 500,
    private val repeatIntervalMs: Long = 250,
) {
    private enum class Axis { SIDEWAYS, DEPTH }

    private var owner: Axis? = null
    private var direction = 0
    private var nextRepeatAt = 0L

    fun update(left: Boolean, right: Boolean, up: Boolean, down: Boolean, nowMs: Long): List<StickEvent> {
        val sideways = axisValue(negative = left, positive = right)
        val depth = axisValue(negative = down, positive = up)
        if (!left && !right && !up && !down) return release()

        val axis = owner ?: (if (sideways != 0) Axis.SIDEWAYS else Axis.DEPTH).also { owner = it }
        val value = if (axis == Axis.SIDEWAYS) sideways else depth
        return when (axis) {
            Axis.SIDEWAYS -> sidewaysEvents(value, nowMs)
            Axis.DEPTH -> depthEvents(value)
        }
    }

    private fun sidewaysEvents(value: Int, nowMs: Long): List<StickEvent> {
        // Only the other axis is pushed now: the stick is still owned, so nothing happens.
        if (value == 0) { direction = 0; return emptyList() }
        if (value != direction) {
            direction = value
            nextRepeatAt = nowMs + repeatDelayMs
            return listOf(StickEvent.Step(value))
        }
        if (nowMs < nextRepeatAt) return emptyList()
        nextRepeatAt += repeatIntervalMs
        if (nextRepeatAt <= nowMs) nextRepeatAt = nowMs + repeatIntervalMs // a long frame: no burst
        return listOf(StickEvent.Step(value, repeat = true))
    }

    private fun depthEvents(value: Int): List<StickEvent> {
        if (value == direction) return emptyList()
        direction = value
        return listOf(StickEvent.Depth(value))
    }

    private fun release(): List<StickEvent> {
        val wasDepth = owner == Axis.DEPTH && direction != 0
        owner = null
        direction = 0
        return if (wasDepth) listOf(StickEvent.Depth(0)) else emptyList()
    }

    private fun axisValue(negative: Boolean, positive: Boolean) = when {
        positive && !negative -> 1
        negative && !positive -> -1
        else -> 0
    }
}
