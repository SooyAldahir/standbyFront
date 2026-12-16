package dev.standby.domain

enum class DarkScreenState { Awake, Blanked, WakePeek }

/**
 * Pure state machine deciding when Standby blanks the screen in darkness and when it wakes
 * temporarily (WakePeek) or fully (Awake) on light, motion, touch, or live activity changes.
 */
class DarkScreenStateMachine(
    private val enterLux: Float = DEFAULT_ENTER_LUX,
    private val exitLux: Float = DEFAULT_EXIT_LUX,
    private val enterDelayMillis: Long = DEFAULT_ENTER_DELAY_MILLIS,
    private val exitDelayMillis: Long = DEFAULT_EXIT_DELAY_MILLIS,
    private val peekMillis: Long = DEFAULT_PEEK_MILLIS,
) {
    init {
        require(enterLux >= 0f && enterLux.isFinite()) { "Enter lux must be finite and non-negative" }
        require(exitLux > enterLux && exitLux.isFinite()) { "Exit lux must be finite and greater than enter lux" }
        require(enterDelayMillis >= 0L) { "Enter delay must not be negative" }
        require(exitDelayMillis >= 0L) { "Exit delay must not be negative" }
        require(peekMillis >= 0L) { "Peek duration must not be negative" }
    }

    var state: DarkScreenState = DarkScreenState.Awake
        private set

    val isBlanked: Boolean
        get() = state == DarkScreenState.Blanked

    private var darkSinceMillis: Long? = null
    private var brightSinceMillis: Long? = null
    private var peekUntilMillis: Long? = null

    fun onLux(lux: Float, nowMillis: Long) {
        if (!lux.isFinite()) return
        val value = lux.coerceAtLeast(0f)
        when (state) {
            DarkScreenState.Awake -> {
                brightSinceMillis = null
                if (value < enterLux) {
                    if (darkSinceMillis == null) {
                        darkSinceMillis = nowMillis
                    }
                } else {
                    darkSinceMillis = null
                }
            }

            DarkScreenState.Blanked,
            DarkScreenState.WakePeek -> {
                darkSinceMillis = null
                if (value > exitLux) {
                    if (brightSinceMillis == null) {
                        brightSinceMillis = nowMillis
                    }
                } else {
                    brightSinceMillis = null
                }
            }
        }
        onTick(nowMillis)
    }

    fun onWakeEvent(nowMillis: Long) {
        when (state) {
            DarkScreenState.Awake -> {
                if (darkSinceMillis != null) {
                    darkSinceMillis = nowMillis
                }
            }

            DarkScreenState.Blanked -> {
                state = DarkScreenState.WakePeek
                peekUntilMillis = nowMillis + peekMillis
                darkSinceMillis = null
                onTick(nowMillis)
            }

            DarkScreenState.WakePeek -> {
                val extended = nowMillis + peekMillis
                val current = peekUntilMillis
                peekUntilMillis = if (current == null) extended else maxOf(current, extended)
                onTick(nowMillis)
            }
        }
    }

    fun onTick(nowMillis: Long) {
        when (state) {
            DarkScreenState.Awake -> {
                val since = darkSinceMillis
                if (since != null && nowMillis - since >= enterDelayMillis) {
                    state = DarkScreenState.Blanked
                    darkSinceMillis = null
                    brightSinceMillis = null
                    peekUntilMillis = null
                }
            }

            DarkScreenState.Blanked -> {
                val since = brightSinceMillis
                if (since != null && nowMillis - since >= exitDelayMillis) {
                    state = DarkScreenState.Awake
                    darkSinceMillis = null
                    brightSinceMillis = null
                    peekUntilMillis = null
                }
            }

            DarkScreenState.WakePeek -> {
                val since = brightSinceMillis
                val peekEnd = peekUntilMillis
                if (since != null && nowMillis - since >= exitDelayMillis) {
                    state = DarkScreenState.Awake
                    darkSinceMillis = null
                    brightSinceMillis = null
                    peekUntilMillis = null
                } else if (peekEnd != null && nowMillis >= peekEnd) {
                    state = DarkScreenState.Blanked
                    darkSinceMillis = null
                    peekUntilMillis = null
                }
            }
        }
    }

    fun nextDeadlineMillis(): Long? = when (state) {
        DarkScreenState.Awake -> darkSinceMillis?.let { it + enterDelayMillis }
        DarkScreenState.Blanked -> brightSinceMillis?.let { it + exitDelayMillis }
        DarkScreenState.WakePeek -> {
            val peekDeadline = peekUntilMillis
            val exitDeadline = brightSinceMillis?.let { it + exitDelayMillis }
            when {
                peekDeadline == null -> exitDeadline
                exitDeadline == null -> peekDeadline
                else -> minOf(peekDeadline, exitDeadline)
            }
        }
    }

    fun reset() {
        state = DarkScreenState.Awake
        darkSinceMillis = null
        brightSinceMillis = null
        peekUntilMillis = null
    }

    companion object {
        const val DEFAULT_ENTER_LUX = 1f
        const val DEFAULT_EXIT_LUX = 15f
        const val DEFAULT_ENTER_DELAY_MILLIS = 60_000L
        const val DEFAULT_EXIT_DELAY_MILLIS = 3_000L
        const val DEFAULT_PEEK_MILLIS = 10_000L
    }
}
