package jm.droid.lib.smartadapter.compose

import androidx.compose.runtime.Composable

fun interface SmartComposeItemExtension {
    @Composable
    fun Content(
        scope: SmartComposeItemScope,
        content: @Composable () -> Unit,
    )
}

infix fun SmartComposeItemExtension.then(
    next: SmartComposeItemExtension,
): SmartComposeItemExtension = SmartComposeItemExtension { scope, content ->
    Content(scope) {
        next.Content(scope, content)
    }
}
