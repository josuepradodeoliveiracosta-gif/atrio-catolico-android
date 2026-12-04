package br.com.atriocatolico

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AtrioChatReadingTest {
    @Test fun anchorsSurvivePrependingAndTheLoadOlderButton() {
        val anchor = AtrioChatAnchor("current", 13)
        assertEquals(AtrioChatReadingPosition(3, 13),
            atrioChatReadingPosition(listOf("older", "old", "current", "new"), true, anchor))
        assertEquals(AtrioChatReadingPosition(1, 13),
            atrioChatReadingPosition(listOf("old", "current", "new"), false, anchor))
    }

    @Test fun missingOrRevokedAnchorDoesNotRevealOldData() {
        val ids = listOf("old", "latest")
        assertEquals(AtrioChatReadingPosition(2, 0),
            atrioChatReadingPosition(ids, true, AtrioChatAnchor("revoked", 13)))
        assertEquals(AtrioChatReadingPosition(1, 0), atrioChatReadingPosition(ids, false, null))
        assertEquals(AtrioChatReadingPosition(0, 0), atrioChatReadingPosition(emptyList(), false, null))
    }

    @Test fun viewportMemoryIsBoundedAndSeparatedBySession() {
        val a = AtrioChatReadingMemory()
        val b = AtrioChatReadingMemory()
        a.setAnchor("same-chat", AtrioChatAnchor("m1", 4))
        a.setLimit("same-chat", 80)
        assertEquals(80, a.limit("same-chat"))
        assertEquals(AtrioChatAnchor("m1", 4), a.anchor("same-chat"))
        assertEquals(40, b.limit("same-chat"))
        assertNull(b.anchor("same-chat"))
        a.forget("same-chat")
        assertNull(a.anchor("same-chat"))
        repeat(25) { a.setLimit("room-" + it, 80) }
        assertEquals(40, a.limit("room-0"))
        assertEquals(80, a.limit("room-24"))
    }
}
