package br.com.atriocatolico

import androidx.compose.runtime.mutableStateMapOf
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException

// Drafts belong to the authenticated QA screen. Never persist chat text or replay automatically.
internal class AtrioDirectSend(private val sameSession: () -> Boolean) {
    data class Quote(val id: String, val preview: String)
    data class Attempt(val id: String, val body: String, val quote: Quote?)
    enum class Status { Idle, Sending, Unconfirmed, Rejected, Sent }
    data class Draft(
        val text: String = "",
        val quote: Quote? = null,
        val attempt: Attempt? = null,
        val status: Status = Status.Idle,
    )

    private val drafts = mutableStateMapOf<String, Draft>()
    fun draft(chatId: String): Draft = if (sameSession()) drafts[chatId] ?: Draft() else Draft()

    fun edit(chatId: String, text: String) = change(chatId) { it.copy(text = text) }
    fun quote(chatId: String, quote: Quote?) = change(chatId) { it.copy(quote = quote) }

    private fun change(chatId: String, update: (Draft) -> Draft) {
        if (!sameSession()) return
        val current = draft(chatId)
        if (current.attempt == null) drafts[chatId] = update(current).copy(status = Status.Idle)
    }

    fun send(chatId: String, createId: () -> String, submit: (Attempt) -> Task<Unit>) {
        if (!sameSession()) return
        val current = draft(chatId)
        if (current.status == Status.Sending) return
        val body = current.text.trim()
        if (!AtrioChatPolicy.validText(body)) return
        val attempt = current.attempt ?: Attempt(createId(), body, current.quote)
        drafts[chatId] = current.copy(attempt = attempt, status = Status.Sending)
        submit(attempt).addOnCompleteListener { result ->
            if (sameSession() && draft(chatId).attempt === attempt) {
                val code = (result.exception as? FirebaseFirestoreException)?.code
                val rejected = code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                    code == FirebaseFirestoreException.Code.INVALID_ARGUMENT
                drafts[chatId] = when {
                    result.isSuccessful -> Draft(status = Status.Sent)
                    rejected && current.attempt == null -> current.copy(status = Status.Rejected)
                    else -> current.copy(attempt = attempt, status = Status.Unconfirmed)
                }
            }
        }
    }
}

// Check the exact message doc, not the room preview, which another send may already have replaced.
internal fun submitAtrioDirectText(
    room: DocumentReference, uid: String, attempt: AtrioDirectSend.Attempt,
): Task<Unit> = room.firestore.runTransaction { tx ->
    val current = tx.get(room)
    val requester = current.getString("requesterUid")
    check(requester == uid || current.getString("recipientUid") == uid)
    val message = room.collection("messages").document(attempt.id)
    val existing = tx.get(message)
    if (existing.exists()) {
        // Uma remoção mantém o documento original e substitui o texto pelo marcador.
        // Confirme a tentativa anterior sem restaurar a mensagem ou repetir os incrementos.
        val existingText = existing.getString("text")
        val removed = existing.getBoolean("deletedForAll") == true &&
            existingText == "[Mensagem removida]"
        check(existing.getString("uid") == uid && existing.getString("kind") == "text" &&
            existing.getString("replyToId") == attempt.quote?.id &&
            (existingText == attempt.body || removed))
    } else {
        check(current.getString("status") == "accepted")
        val payload = mutableMapOf<String, Any>(
            "uid" to uid, "kind" to "text", "text" to attempt.body,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        attempt.quote?.let { payload["replyToId"] = it.id }
        val counter = if (requester == uid) "unreadRecipient" else "unreadRequester"
        tx.set(message, payload)
        tx.update(room, mapOf(
            "lastMessageId" to attempt.id, "lastPreview" to attempt.body,
            "lastSenderUid" to uid, "updatedAt" to FieldValue.serverTimestamp(),
            counter to ((current.getLong(counter) ?: 0L) + 1).coerceAtMost(99L),
        ))
    }
    Unit
}
