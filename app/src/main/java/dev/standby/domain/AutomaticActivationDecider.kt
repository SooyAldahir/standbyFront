package dev.standby.domain

data class AutomaticActivationState(
    val blockedUntilInactive: Boolean = false,
    val openedForCurrentActivation: Boolean = false,
)

data class AutomaticActivationDecision(
    val state: AutomaticActivationState,
    val shouldOpen: Boolean,
)

/** Pure state machine for opening Standby from MainActivity without reopening after a manual exit. */
object AutomaticActivationDecider {
    fun update(
        state: AutomaticActivationState,
        autoActivation: Boolean,
        conditionUpdate: StandbyConditionUpdate,
    ): AutomaticActivationDecision {
        if (conditionUpdate.isInitial) return AutomaticActivationDecision(state, shouldOpen = false)

        if (!conditionUpdate.condition.isActive) {
            return AutomaticActivationDecision(state = AutomaticActivationState(), shouldOpen = false)
        }

        if (!autoActivation || state.blockedUntilInactive || state.openedForCurrentActivation) {
            return AutomaticActivationDecision(state, shouldOpen = false)
        }

        return AutomaticActivationDecision(
            state = state.copy(openedForCurrentActivation = true),
            shouldOpen = true,
        )
    }

    fun manualExit(state: AutomaticActivationState): AutomaticActivationState =
        state.copy(blockedUntilInactive = true, openedForCurrentActivation = false)

    fun automaticExit(state: AutomaticActivationState): AutomaticActivationState =
        state.copy(blockedUntilInactive = false, openedForCurrentActivation = false)
}
