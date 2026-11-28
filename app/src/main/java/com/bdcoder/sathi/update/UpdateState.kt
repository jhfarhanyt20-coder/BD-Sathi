package com.bdcoder.sathi.update

/** What the in-app updater is doing (only the GitHub/test build updates itself; Play updates through Play). */
sealed class UpdateState {
    object Idle : UpdateState()
    object Checking : UpdateState()
    object UpToDate : UpdateState()
    data class Available(val version: String) : UpdateState()
    data class Downloading(val version: String, val progress: Float) : UpdateState()
    /** downloaded and checked: one tap installs it */
    data class Ready(val version: String) : UpdateState()
    /** Android needs "Install unknown apps" allowed for BD Sathi first */
    data class NeedsPermission(val version: String) : UpdateState()
    data class Installing(val version: String) : UpdateState()
    data class Problem(val bangla: String, val english: String) : UpdateState()
}

/** 1.2.3 > 1.2.2, 0.1.10 > 0.1.9 */
fun isNewerVersion(candidate: String, current: String): Boolean {
    fun parts(v: String) = v.trim().removePrefix("v").split(".").map { p -> p.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
    val a = parts(candidate)
    val b = parts(current)
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}
