package com.example.nuki_sesami_app.base

class ObservableState<ValueType>(initialState: ValueType) {
    private var state: ValueType = initialState
    var value: ValueType
        get() = state
        set(value) {
            val changed = (state != value)
            state = value
            if (changed) {
                notify(value)
            }
        }

    private val observers = ArrayList<(ValueType) -> Unit>()

    fun subscribe(observer: (ValueType) -> Unit) {
        observers.add(observer)
    }

    private fun notify(value: ValueType) {
        observers.forEach {
            it.invoke(value) // notifies the observer of the changed value
        }
    }
}
