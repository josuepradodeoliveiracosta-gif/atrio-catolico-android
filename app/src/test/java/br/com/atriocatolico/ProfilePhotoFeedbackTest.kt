package br.com.atriocatolico

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ProfilePhotoFeedbackTest {
    @Test fun unknownExceptionNeverBecomesPublicFeedback() {
        val fallback = "Não foi possível enviar a foto. Tente novamente."
        assertEquals(fallback, profilePhotoFeedback(IOException("provider://test-record/raw"), fallback))
        assertEquals(fallback, profilePhotoFeedback(IllegalStateException("internal_status_demo"), fallback))
    }

    @Test fun knownFailuresPreserveUsefulNextStepsWithoutNamingTheService() {
        assertEquals(ProfilePhotoProblem.SIGN_IN, profilePhotoProblemForResponse(401))
        assertEquals(ProfilePhotoProblem.RATE_LIMIT, profilePhotoProblemForResponse(429))
        assertEquals(ProfilePhotoProblem.TOO_LARGE, profilePhotoProblemForResponse(413))
        assertEquals(ProfilePhotoProblem.INVALID_IMAGE, profilePhotoProblemForResponse(502, invalidUpload = true))
        val internal = ProfilePhotoServiceException(profilePhotoProblemForResponse(502))
        assertEquals(ProfilePhotoProblem.UNAVAILABLE.userMessage, profilePhotoFeedback(internal, "Falha"))
        assertFalse(profilePhotoFeedback(internal, "Falha").contains("Cloudinary"))
    }
}
