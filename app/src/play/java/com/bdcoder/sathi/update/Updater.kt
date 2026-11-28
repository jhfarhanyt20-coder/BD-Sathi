package com.bdcoder.sathi.update

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Google Play build: Play itself updates the app, so this does nothing (Play policy). */
object Updater {
    const val enabled = false
    val state: StateFlow<UpdateState> = MutableStateFlow(UpdateState.Idle)
    suspend fun checkIfDue(context: Context) = Unit
    suspend fun check(context: Context, quiet: Boolean = false) = Unit
    suspend fun installNow(context: Context) = Unit
    fun onResume(context: Context) = Unit
}
