package br.com.atriocatolico

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PushRegistrationDiagnosticTest {
    @Test fun actionableGuidanceDistinguishesSessionServicesAndConnection() {
        assertTrue(pushRegistrationMessage(PushRegistrationProblem.SESSION_CHANGED).contains("Entre novamente"))
        assertTrue(pushRegistrationMessage(PushRegistrationProblem.PLAY_SERVICES_UNAVAILABLE).contains("Google Play"))
        assertTrue(pushRegistrationMessage(PushRegistrationProblem.FIRESTORE_UNAVAILABLE).contains("conexão"))
        assertTrue(pushRegistrationMessage(PushRegistrationProblem.TOPIC_SUBSCRIPTION_FAILED).contains("comunicados"))
        assertTrue(pushRegistrationMessage(null).contains("interrompida"))
    }

    @Test fun publicMessagesNeverExposeInfrastructureOrSecrets() {
        for (problem in PushRegistrationProblem.entries + listOf(null)) {
            val message = pushRegistrationMessage(problem)
            assertFalse(message.isBlank())
            for (internalTerm in listOf("Etapa", "token", "Firebase", "Firestore", "Cloudflare",
                "permissão negada", "Bearer", "AIza", "projects/", "https://")) {
                assertFalse("$problem trouxe um detalhe interno: $message", message.contains(internalTerm, ignoreCase = true))
            }
        }
    }
}
