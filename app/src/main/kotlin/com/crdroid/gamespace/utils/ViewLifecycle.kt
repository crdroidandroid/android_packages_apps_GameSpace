/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.gamespace.utils

import android.view.View
import android.view.ViewTreeObserver
import androidx.annotation.MainThread
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.launch

// Runs block in a lifecycle bound to the view's window, for views added through WindowManager
@MainThread
fun View.repeatWhenAttached(block: suspend LifecycleOwner.(View) -> Unit): DisposableHandle {
    var owner: WindowLifecycleOwner? = null

    fun start() {
        owner?.destroy()
        owner = WindowLifecycleOwner(this).also { o ->
            o.create()
            o.lifecycleScope.launch(Dispatchers.Main) { o.block(this@repeatWhenAttached) }
        }
    }

    val listener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) = start()

        override fun onViewDetachedFromWindow(v: View) {
            owner?.destroy()
            owner = null
        }
    }

    addOnAttachStateChangeListener(listener)
    if (isAttachedToWindow) start()

    return DisposableHandle {
        owner?.destroy()
        owner = null
        removeOnAttachStateChangeListener(listener)
    }
}

private class WindowLifecycleOwner(private val view: View) : SavedStateRegistryOwner,
    ViewModelStoreOwner {

    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)
    private val visibilityListener =
        ViewTreeObserver.OnWindowVisibilityChangeListener { update() }
    private val focusListener = ViewTreeObserver.OnWindowFocusChangeListener { update() }

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry get() = savedState.savedStateRegistry
    override val viewModelStore = ViewModelStore()

    fun create() {
        savedState.performRestore(null)
        registry.currentState = Lifecycle.State.CREATED
        view.viewTreeObserver.addOnWindowVisibilityChangeListener(visibilityListener)
        view.viewTreeObserver.addOnWindowFocusChangeListener(focusListener)
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
        view.setViewTreeViewModelStoreOwner(this)
        update()
    }

    fun destroy() {
        view.viewTreeObserver.removeOnWindowVisibilityChangeListener(visibilityListener)
        view.viewTreeObserver.removeOnWindowFocusChangeListener(focusListener)
        view.setViewTreeLifecycleOwner(null)
        view.setViewTreeSavedStateRegistryOwner(null)
        view.setViewTreeViewModelStoreOwner(null)
        registry.currentState = Lifecycle.State.DESTROYED
        viewModelStore.clear()
    }

    private fun update() {
        registry.currentState = when {
            view.windowVisibility != View.VISIBLE -> Lifecycle.State.CREATED
            !view.hasWindowFocus() -> Lifecycle.State.STARTED
            else -> Lifecycle.State.RESUMED
        }
    }
}
