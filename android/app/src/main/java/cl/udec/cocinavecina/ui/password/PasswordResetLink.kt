package cl.udec.cocinavecina.ui.password

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object PasswordResetLink {
    private const val PATH = "/v1/auth/reset-password"

    /** Token del enlace del correo (`/v1/auth/reset-password?token=...`), o null si el intent es otra cosa. */
    fun tokenFrom(intent: Intent?): String? {
        val uri = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data ?: return null
        if (uri.path != PATH) return null
        return uri.getQueryParameter("token")?.takeIf { it.isNotBlank() }
    }
}

/** Token de restablecimiento recibido por el enlace del correo. Vive en [cl.udec.cocinavecina.AppContainer] para sobrevivir a rotaciones. */
class PendingPasswordReset {
    private val mutableToken = MutableStateFlow<String?>(null)
    val token: StateFlow<String?> = mutableToken.asStateFlow()

    fun open(token: String) {
        mutableToken.value = token
    }

    fun clear() {
        mutableToken.value = null
    }
}
