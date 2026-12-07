package com.multiclone.app.util

import android.content.ActivityNotFoundException
import android.database.sqlite.SQLiteFullException
import com.multiclone.app.data.Compat
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Pure decision logic so it can be unit-tested without Android. */
object CompatibilityChecker {
    fun decide(
        packageName: String,
        ownPackage: String,
        deviceSupportsProfiles: Boolean,
        isSystemApp: Boolean
    ): Compat = when {
        packageName == ownPackage -> Compat.SELF
        !deviceSupportsProfiles -> Compat.DEVICE_UNSUPPORTED
        isSystemApp -> Compat.LIMITED
        else -> Compat.SUPPORTED
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}

fun formatDate(millis: Long?): String =
    if (millis == null) "Never"
    else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))

/** Turns exceptions into messages a person can act on. */
fun Throwable.friendly(): String = when (this) {
    is SecurityException ->
        "Android denied permission for this action. ${message.orEmpty()}".trim()
    is ActivityNotFoundException ->
        "The work profile did not respond. Open the Work tab in your launcher, start MultiClone once there, then try again."
    is SQLiteFullException -> "Not enough free storage on this device."
    else -> message ?: "Something went wrong."
}
