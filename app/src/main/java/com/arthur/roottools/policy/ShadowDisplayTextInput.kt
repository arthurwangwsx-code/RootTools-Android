package com.arthur.roottools.policy

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.arthur.roottools.core.shadow.ShadowDisplayPolicy
import com.arthur.roottools.core.shadow.ShadowDisplayTextStrategy
import com.arthur.roottools.model.PrivilegeRouteBackend
import com.arthur.roottools.model.ShadowDisplayActionResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import com.arthur.roottools.core.shadow.ShadowClipboardTransaction
import com.arthur.roottools.core.shadow.ShadowClipboardReadPolicy
import java.util.UUID

/** Shared typed text route for the shadow UI and authorized automation. */
object ShadowDisplayTextInput {
    suspend fun send(
        context: Context,
        controller: ShadowDisplayController,
        text: String,
        expectedSessionId: String? = null,
    ): ShadowDisplayActionResult = when (ShadowDisplayPolicy.textStrategy(text)) {
        ShadowDisplayTextStrategy.KEY_EVENTS -> controller.typeText(text, expectedSessionId)
        ShadowDisplayTextStrategy.CLIPBOARD_PASTE -> paste(context, controller, text, expectedSessionId)
        null -> failure("Text is too long or contains unsupported control data")
    }

    private suspend fun paste(
        context: Context,
        controller: ShadowDisplayController,
        text: String,
        expectedSessionId: String?,
    ): ShadowDisplayActionResult {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
            ?: return failure("Clipboard service unavailable")
        val marker = "RootTools-shadow-" + UUID.randomUUID().toString()
        return try {
            transaction.run(
            read = {
                val previous = clipboard.primaryClip
                check(ShadowClipboardReadPolicy.canPublish(previous != null, hasFocusedWindow)) {
                    "Clipboard read unavailable; bring RootTools to the foreground before text input"
                }
                previous
            },
            publish = { clipboard.setPrimaryClip(ClipData.newPlainText(marker, text)) },
            stillOwned = {
                val current = clipboard.primaryClip
                current?.description?.label?.toString() == marker && current.itemCount == 1 &&
                    current.getItemAt(0).text?.toString() == text
            },
            restore = { previous ->
                if (previous != null) clipboard.setPrimaryClip(previous) else clipboard.clearPrimaryClip()
            },
        ) {
            try {
                val action = controller.paste(expectedSessionId)
                delay(CLIPBOARD_SETTLE_MS)
                action
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                failure(error.message?.take(160) ?: "Unable to paste shadow text")
            }
        }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            failure(error.message?.take(160) ?: "Clipboard operation unavailable")
        }
    }

    @Volatile var hasFocusedWindow: Boolean = false
        internal set

    private val transaction = ShadowClipboardTransaction()

    private fun failure(detail: String) =
        ShadowDisplayActionResult(false, PrivilegeRouteBackend.NONE, detail)

    private const val CLIPBOARD_SETTLE_MS = 300L
}
