package com.chetan.gesturebridge.navigation

import com.chetan.gesturebridge.protocol.CommandActionHandler
import com.chetan.gesturebridge.protocol.CommandExecutionOutcome
import com.chetan.gesturebridge.protocol.ProtocolCommand

/**
 * Maps a navigation [ProtocolCommand] to the existing [NavigationAction],
 * or returns `null` for non-navigation commands such as [ProtocolCommand.PING].
 */
fun ProtocolCommand.toNavigationAction(): NavigationAction? = when (this) {
    ProtocolCommand.BACK -> NavigationAction.BACK
    ProtocolCommand.HOME -> NavigationAction.HOME
    ProtocolCommand.RECENTS -> NavigationAction.RECENTS
    ProtocolCommand.SCREENSHOT -> NavigationAction.SCREENSHOT
    ProtocolCommand.PING -> null
}

/**
 * Maps an existing [NavigationAction] to its wire [ProtocolCommand].
 */
fun NavigationAction.toProtocolCommand(): ProtocolCommand = when (this) {
    NavigationAction.BACK -> ProtocolCommand.BACK
    NavigationAction.HOME -> ProtocolCommand.HOME
    NavigationAction.RECENTS -> ProtocolCommand.RECENTS
    NavigationAction.SCREENSHOT -> ProtocolCommand.SCREENSHOT
}

/**
 * Adapts the existing [NavigationActionDispatcher] to the pure-Kotlin
 * [CommandActionHandler] interface without duplicating any global-action logic.
 */
class NavigationActionCommandAdapter(
    private val dispatcher: NavigationActionDispatcher
) : CommandActionHandler {
    override fun execute(command: ProtocolCommand): CommandExecutionOutcome {
        val action = command.toNavigationAction() ?: return CommandExecutionOutcome.ACCEPTED
        return when (dispatcher.dispatch(action)) {
            is NavigationActionResult.Accepted -> CommandExecutionOutcome.ACCEPTED
            is NavigationActionResult.ServiceDisabled,
            is NavigationActionResult.ServiceNotConnected,
            is NavigationActionResult.ServiceUnavailable,
            is NavigationActionResult.ServiceDisconnected -> CommandExecutionOutcome.ACCESSIBILITY_UNAVAILABLE

            is NavigationActionResult.Rejected,
            is NavigationActionResult.Debounced -> CommandExecutionOutcome.ACTION_REJECTED

            is NavigationActionResult.Error -> CommandExecutionOutcome.INTERNAL_ERROR
        }
    }
}
