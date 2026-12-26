@file:OptIn(ExperimentalWasmJsInterop::class)

package com.example.platform

import kotlin.js.ExperimentalWasmJsInterop

private fun jsPerformanceNow(): Double =
    js("typeof performance !== 'undefined' ? performance.now() : Date.now()")

actual fun currentUptimeMillis(): Long = jsPerformanceNow().toLong()
