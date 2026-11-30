package br.com.atriocatolico

import org.junit.Assert.assertEquals
import org.junit.Test

class AtrioNavigationPreviewTest {
    @Test fun previewIsOnlyExplicitLocalQa() {
        for (optIn in listOf(false, true)) for (remote in listOf(false, true))
            for (emulator in listOf(false, true)) for (type in listOf("release", "debug", "chatQa", "perfilQa", "qaGeral")) {
                assertEquals(optIn && !remote && emulator && type == "qaGeral",
                    atrioNavigationPreviewAllowed(optIn, type, remote, emulator))
            }
    }

    @Test fun cellularNavigationRequiresExplicitRemoteQaAndVerifiedRoundIdentity() {
        for (optIn in listOf(false, true)) for (debug in listOf(false, true))
            for (remote in listOf(false, true)) for (identity in listOf(false, true))
                for (type in listOf("release", "debug", "chatQa", "perfilQa", "qaGeral")) {
                    assertEquals(optIn && debug && remote && identity && type == "qaGeral",
                        atrioCelularNavigationAllowed(optIn, type, debug, remote, identity))
                }
    }

    @Test fun cellularShopDoesNotBypassExistingAccess() {
        for (local in listOf(false, true)) for (cellular in listOf(false, true))
            for (shopEnabled in listOf(false, true)) {
                assertEquals(local || (cellular && shopEnabled),
                    atrioNavigationShopAvailable(local, cellular, shopEnabled))
            }
        assertEquals(listOf("Início", "Chat", "Canais", "Perfil"),
            atrioNavigationDestinations(true, atrioNavigationShopAvailable(false, true, false), true).map { it.label })
        assertEquals(listOf("Início", "Chat", "Loja", "Canais", "Perfil"),
            atrioNavigationDestinations(true, atrioNavigationShopAvailable(false, true, true), true).map { it.label })
    }

    @Test fun extraDestinationCannotRemainActiveAfterRevocation() {
        for (preview in listOf(false, true)) for (shop in listOf(false, true))
            for (channels in listOf(false, true)) {
                val available = atrioNavigationDestinations(true, shop, channels)
                for (requested in listOf(null) + AtrioNavigationDestination.entries) {
                    val expected = when (requested) {
                        AtrioNavigationDestination.SHOP -> if (preview && shop) requested else null
                        AtrioNavigationDestination.CHANNELS -> if (preview && channels) requested else null
                        else -> null
                    }
                    val actual = atrioActiveExtraDestination(preview, requested, available)
                    assertEquals(expected, actual)
                    assertEquals(expected ?: AtrioNavigationDestination.HOME,
                        atrioSelectedDestination(false, actual, false))
                }
            }
    }

    @Test fun revokedChannelSelectionDoesNotReturnWhenAccessIsRestored() {
        val requested = AtrioNavigationDestination.CHANNELS
        val cleared = atrioActiveExtraDestination(true, requested, atrioNavigationDestinations(true, true, false))
        assertEquals(null, cleared)
        assertEquals(null, atrioActiveExtraDestination(true, cleared, atrioNavigationDestinations(true, true, true)))
    }

    @Test fun allDestinationsRespectPdfOrder() {
        assertEquals(listOf("Início", "Chat", "Loja", "Canais", "Perfil"),
            atrioNavigationDestinations(true, true, true).map { it.label })
    }

    @Test fun everyAvailabilityCombinationPreservesOrder() {
        for (chat in listOf(false, true)) for (shop in listOf(false, true)) for (channels in listOf(false, true)) {
            val expected = buildList {
                add("Início")
                if (chat) add("Chat")
                if (shop) add("Loja")
                if (channels) add("Canais")
                add("Perfil")
            }
            assertEquals(expected, atrioNavigationDestinations(chat, shop, channels).map { it.label })
        }
    }

    @Test fun conversationNoticeWaitsForAvailableVisibleUnlockedNavigation() {
        for (available in listOf(false, true))
            for (visible in listOf(false, true))
                for (locked in listOf(false, true)) {
                    assertEquals(available && visible && !locked,
                        atrioCanOpenConversationNotice(available, visible, locked))
                }
        assertEquals(false, atrioCanOpenConversationNotice(true, true, true))
        assertEquals(true, atrioCanOpenConversationNotice(true, true, false))
    }

    @Test fun nestedChatAndExtraDestinationsTakePriority() {
        assertEquals(AtrioNavigationDestination.CHAT, atrioSelectedDestination(true, null, true))
        assertEquals(AtrioNavigationDestination.SHOP, atrioSelectedDestination(false, AtrioNavigationDestination.SHOP, false))
        assertEquals(AtrioNavigationDestination.CHANNELS, atrioSelectedDestination(false, AtrioNavigationDestination.CHANNELS, false))
        assertEquals(AtrioNavigationDestination.PROFILE, atrioSelectedDestination(false, null, true))
        assertEquals(AtrioNavigationDestination.HOME, atrioSelectedDestination(false, null, false))
    }
}
