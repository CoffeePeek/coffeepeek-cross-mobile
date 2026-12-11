package com.coffeepeek.core.designsystem.component

/** One native deferred request; replacing or disposing it completes the previous callback once. */
internal class CoffeePeekDeferredMenuState<T> {
    private var completion: ((List<T>) -> Unit)? = null
    private var closed = false

    fun request(next: (List<T>) -> Unit, load: () -> Unit) {
        if (closed) { next(emptyList()); return }
        val previous = completion
        completion = next
        previous?.invoke(emptyList())
        load()
    }

    fun update(items: List<T>?) {
        if (closed || items == null) return
        val callback = completion ?: return
        completion = null
        callback(items)
    }

    fun close() {
        closed = true
        val callback = completion
        completion = null
        callback?.invoke(emptyList())
    }
}
