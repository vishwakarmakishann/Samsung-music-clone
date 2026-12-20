package com.example.smusic.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import com.example.smusic.data.model.Track

/**
 * Target ringtone slot for Samsung Music's "Set as" action.
 */
enum class SetAsTarget(val label: String) {
    PHONE_RINGTONE("Phone ringtone"),
    ALARM_TONE("Alarm tone"),
    NOTIFICATION_SOUND("Notification sound"),
}

sealed interface SetAsResult {
    data object Applied : SetAsResult
    data object NeedsWriteSettingsPermission : SetAsResult
    data class Failed(val message: String) : SetAsResult
}

/**
 * Launches Android's system share sheet for one or more local audio tracks using MediaStore URIs.
 */
fun shareTracks(context: Context, tracks: List<Track>) {
    if (tracks.isEmpty()) return
    val uris = ArrayList<Uri>(tracks.map { it.contentUri })
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = "audio/*"
            putExtra(Intent.EXTRA_STREAM, uris.first())
            putExtra(Intent.EXTRA_TITLE, tracks.first().title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "audio/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    try {
        context.startActivity(Intent.createChooser(intent, if (uris.size == 1) "Share track" else "Share ${uris.size} tracks"))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No app available to share audio files", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Applies [track] as the selected default ringtone/alarm/notification via [RingtoneManager],
 * redirecting to system Modify System Settings when permission has not yet been granted.
 */
fun applySetAsRingtone(
    context: Context,
    track: Track,
    target: SetAsTarget,
): SetAsResult {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.System.canWrite(context)) {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            return SetAsResult.Failed("Cannot open system settings permission page")
        }
        return SetAsResult.NeedsWriteSettingsPermission
    }

    val type = when (target) {
        SetAsTarget.PHONE_RINGTONE -> RingtoneManager.TYPE_RINGTONE
        SetAsTarget.ALARM_TONE -> RingtoneManager.TYPE_ALARM
        SetAsTarget.NOTIFICATION_SOUND -> RingtoneManager.TYPE_NOTIFICATION
    }
    return try {
        RingtoneManager.setActualDefaultRingtoneUri(context, type, track.contentUri)
        SetAsResult.Applied
    } catch (e: Exception) {
        SetAsResult.Failed(e.localizedMessage ?: "Failed to set audio")
    }
}
