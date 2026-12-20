package com.qingshu.securitycenter.floating

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner

/**
 * 给「挂在 `WindowManager` 系统窗口上的 `ComposeView`」提供一个最小生命周期宿主。
 *
 * `ComposeView` 挂窗时要求视图树里能取到 `ViewTreeLifecycleOwner`，否则抛
 * `IllegalStateException: Composed into the View which doesn't propagate ViewTreeLifecycleOwner!`。
 * 直接 `addView` 到 `TYPE_APPLICATION_OVERLAY` 不经过 Activity 视图树，故须自建一个常驻
 * `RESUMED` 的 [LifecycleOwner]，并附带 [SavedStateRegistryOwner] 以兼容 `rememberSaveable`。
 *
 * 用法：窗口创建时 [create]，在 `addView` 之前经 `View.setViewTreeLifecycleOwner` /
 * `View.setViewTreeSavedStateRegistryOwner` 挂到 ComposeView 上；窗口移除时 [destroy]，
 * 让 WindowRecomposer 随之停止，避免泄漏。
 */
class ComposeWindowLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {

    private val registry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    /** 窗口创建时调用：恢复保存状态并把生命周期推进到 RESUMED（系统窗口始终可见）。 */
    fun create() {
        savedStateController.performRestore(null)
        registry.currentState = Lifecycle.State.CREATED
        registry.currentState = Lifecycle.State.RESUMED
    }

    /** 窗口移除时调用：推进到 DESTROYED，让 WindowRecomposer 停止并回收资源。 */
    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}
