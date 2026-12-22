package com.example.nuki_sesami_app.base

import java.util.concurrent.CopyOnWriteArrayList

class ObservableState<ValueType>(initialState: ValueType) {
    private val stateLock = Any()

    @Volatile
    private var state: ValueType = initialState

    var value: ValueType
        get() = state
        set(value) {
            val changed = synchronized(stateLock) {
                val isChanged = (state != value)
                state = value
                isChanged
            }
            if (changed) {
                notify(value)
            }
        }

    private val observers = CopyOnWriteArrayList<(ValueType) -> Unit>()

    fun subscribe(observer: (ValueType) -> Unit): () -> Unit {
        observers.add(observer)
        return { unsubscribe(observer) }
    }

    fun unsubscribe(observer: (ValueType) -> Unit) {
        observers.remove(observer)
    }

    internal fun observerCount(): Int = observers.size

    private fun notify(value: ValueType) {
        observers.forEach {
            it.invoke(value) // notifies the observer of the changed value
        }
    }
}
