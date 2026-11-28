package br.com.atriocatolico

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import com.google.firebase.firestore.Blob

// Mesmo limite do JPEG produzido por ProfilePhotoStore.encodeUpload.
// Uma única imagem compactada; não criar arquivo permanente nem incluir
// imagens de outras contas no estado restaurado pelo Android.
internal const val ATRIO_PREVIEW_ATTACHMENT_MAX = 180 * 1024

internal fun atrioPreviewAttachmentSaver(uid: String): Saver<MutableState<Blob?>, Bundle> =
    Saver(
        save = { state ->
            val bytes = state.value?.toBytes()
            if (bytes == null || bytes.isEmpty() || bytes.size > ATRIO_PREVIEW_ATTACHMENT_MAX) null
            else Bundle().apply {
                putString("owner", uid)
                putByteArray("jpeg", bytes)
            }
        },
        restore = { saved ->
            val bytes = saved.getByteArray("jpeg")
            if (saved.getString("owner") != uid || bytes == null ||
                bytes.isEmpty() || bytes.size > ATRIO_PREVIEW_ATTACHMENT_MAX) null
            else mutableStateOf<Blob?>(Blob.fromBytes(bytes))
        }
    )

/** Estado de sessão e recriação com saved instance state, não um rascunho permanente. */
@Composable
internal fun rememberAtrioPreviewAttachment(uid: String): MutableState<Blob?> =
    rememberSaveable(uid, saver = atrioPreviewAttachmentSaver(uid)) {
        mutableStateOf<Blob?>(null)
    }
