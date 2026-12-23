package com.expenseless.app.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Mutable Compose state holder wrapping an immutable [SheetStack].
 *
 * Replaces scattered `var showXSheet by remember { mutableStateOf(false) }` booleans
 * in `MainActivity.kt` while keeping navigation transitions strictly typed and testable.
 */
@Stable
class SheetCoordinator(initial: SheetStack = SheetStack()) {
    var stack by mutableStateOf(initial)
        private set

    val current: SheetRoute? get() = stack.current
    val isEmpty: Boolean get() = stack.isEmpty

    fun open(route: SheetRoute) {
        stack = stack.push(route)
    }

    fun replace(route: SheetRoute) {
        stack = stack.replaceTop(route)
    }

    fun dismiss() {
        stack = stack.pop()
    }

    fun closeAll() {
        stack = stack.clear()
    }

    fun isShowing(predicate: (SheetRoute) -> Boolean): Boolean = stack.contains(predicate)
}

@Composable
fun rememberSheetCoordinator(initial: SheetStack = SheetStack()): SheetCoordinator {
    return remember { SheetCoordinator(initial) }
}

/**
 * Typed modal sheet host that dispatches the top [SheetRoute] on [coordinator]
 * and automatically intercepts system Back to pop nested sheets cleanly.
 */
@Composable
fun ExpenselessSheetHost(
    coordinator: SheetCoordinator,
    renderRoute: @Composable (route: SheetRoute, onDismiss: () -> Unit) -> Unit
) {
    val activeRoute = coordinator.current
    BackHandler(enabled = activeRoute != null) {
        coordinator.dismiss()
    }
    if (activeRoute != null) {
        renderRoute(activeRoute) { coordinator.dismiss() }
    }
}
