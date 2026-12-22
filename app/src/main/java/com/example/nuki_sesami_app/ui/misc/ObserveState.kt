package com.example.nuki_sesami_app.ui.misc

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.example.nuki_sesami_app.base.ObservableState

@Composable
fun <T> ObservableState<T>.observeAsState(): State<T> {
    val state = remember(this) { mutableStateOf(value) }
    DisposableEffect(this) {
        val unsubscribe = subscribe { newValue ->
            state.value = newValue
        }
        state.value = value
        onDispose {
            unsubscribe()
        }
    }
    return state
}
