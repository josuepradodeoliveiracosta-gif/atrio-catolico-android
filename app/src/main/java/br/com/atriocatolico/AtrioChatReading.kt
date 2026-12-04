package br.com.atriocatolico

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collect

internal const val AtrioChatOlderKey = "atrio-chat-history-action"

internal data class AtrioChatAnchor(val messageId: String, val offset: Int)
internal data class AtrioChatReadingPosition(val index: Int, val offset: Int)

internal fun atrioChatReadingPosition(
    ids: List<String>, hasOlder: Boolean, anchor: AtrioChatAnchor?
): AtrioChatReadingPosition {
    val anchorIndex = if (anchor == null) -1 else ids.indexOf(anchor.messageId)
    val headerOffset = if (hasOlder) 1 else 0
    return if (anchor != null && anchorIndex >= 0) AtrioChatReadingPosition(anchorIndex + headerOffset, anchor.offset)
        else AtrioChatReadingPosition((ids.size - 1 + headerOffset).coerceAtLeast(0), 0)
}

// Apenas ID, posição e tamanho da janela em memória, por sessão. Nenhum conteúdo persistido.
internal class AtrioChatReadingMemory {
    private data class Entry(val limit: Int, val anchor: AtrioChatAnchor? = null)
    private val entries = linkedMapOf<String, Entry>()

    fun anchor(chatId: String) = entries[chatId]?.anchor
    fun limit(chatId: String) = entries[chatId]?.limit ?: 40
    fun forget(chatId: String) { entries.remove(chatId) }
    fun setLimit(chatId: String, limit: Int) = update(chatId, Entry(limit, anchor(chatId)))
    fun setAnchor(chatId: String, anchor: AtrioChatAnchor) = update(chatId, Entry(limit(chatId), anchor))

    private fun update(chatId: String, value: Entry) {
        entries.remove(chatId)
        entries[chatId] = value
        if (entries.size > 24) entries.remove(entries.keys.first())
    }
}

@Composable
internal fun rememberAtrioChatReadingState(
    memory: AtrioChatReadingMemory?, chatId: String, ids: List<String>, hasOlder: Boolean
): LazyListState {
    val list = remember(memory, chatId) { LazyListState() }
    val previous = remember(memory, chatId) { memory?.anchor(chatId) }
    var restored by remember(list) { mutableStateOf(false) }
    LaunchedEffect(list, ids.isNotEmpty()) {
        if (memory != null && !restored && ids.isNotEmpty()) {
            val position = atrioChatReadingPosition(ids, hasOlder, previous)
            list.scrollToItem(position.index, position.offset)
            restored = true
        }
    }
    LaunchedEffect(list, restored) {
        if (memory != null && restored) snapshotFlow {
            val first = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key != AtrioChatOlderKey }
            first?.let { item ->
                (item.key as? String)?.let { id ->
                    AtrioChatAnchor(id,
                        if (item.index == list.firstVisibleItemIndex) list.firstVisibleItemScrollOffset else 0)
                }
            }
        }.collect { if (it != null) memory.setAnchor(chatId, it) }
    }
    return list
}
