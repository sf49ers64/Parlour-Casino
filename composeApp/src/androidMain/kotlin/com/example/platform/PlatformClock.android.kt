package com.example.platform

import android.os.SystemClock

actual fun currentUptimeMillis(): Long = SystemClock.uptimeMillis()
