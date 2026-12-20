package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.net.URI

/**
 * Central URL & Intent sanitization helper.
 * Rejects unsafe schemes (javascript:, file:, content:, intent:, data:) and provides
 * consistent user feedback when no external handler exists on the device.
 */
object ExternalUrlHelper {

    fun sanitizeWebUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        if (trimmed.any { it.isISOControl() || it.isWhitespace() }) return null
        return runCatching {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase() ?: return null
            if (scheme != "http" && scheme != "https") return null
            val host = uri.host?.trim().orEmpty()
            if (host.isBlank()) return null
            trimmed
        }.getOrNull()
    }

    fun openWebUrl(
        context: Context,
        rawUrl: String?,
        fallbackMessage: String = "No browser available to open this link"
    ): Boolean {
        val safeUrl = sanitizeWebUrl(rawUrl)
        if (safeUrl == null) {
            Toast.makeText(context, fallbackMessage, Toast.LENGTH_SHORT).show()
            return false
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            Toast.makeText(context, fallbackMessage, Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun dialPhone(
        context: Context,
        rawNumber: String?,
        fallbackNumber: String = "112",
        fallbackMessage: String = "No phone app available on this device"
    ): Boolean {
        val clean = rawNumber.orEmpty()
            .filter { it.isDigit() || it == '+' }
            .ifBlank { fallbackNumber }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            Toast.makeText(context, fallbackMessage, Toast.LENGTH_SHORT).show()
            false
        }
    }
}
