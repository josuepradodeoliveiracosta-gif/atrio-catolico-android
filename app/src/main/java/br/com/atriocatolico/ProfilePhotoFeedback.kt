package br.com.atriocatolico

internal enum class ProfilePhotoProblem(val userMessage: String) {
    UNSUPPORTED_FORMAT("Escolha uma imagem JPG, PNG ou WebP."),
    TOO_LARGE("A imagem deve ter até 5 MB."),
    INVALID_IMAGE("Não foi possível usar essa imagem. Escolha outra foto."),
    SIGN_IN("Entre novamente na sua conta e tente de novo."),
    UNAVAILABLE("O serviço de fotos está indisponível. Tente novamente mais tarde."),
    BUSY("Já há uma alteração da foto em andamento. Tente novamente."),
    RATE_LIMIT("Aguarde um minuto para tentar de novo."),
    PERMISSION("Não foi possível fazer essa alteração com sua conta.")
}

internal class ProfilePhotoInputException(val problem: ProfilePhotoProblem) : IllegalArgumentException()
internal class ProfilePhotoServiceException(val problem: ProfilePhotoProblem) : IllegalStateException()

internal fun profilePhotoProblemForResponse(code: Int, invalidUpload: Boolean = false): ProfilePhotoProblem =
    when {
        code == 401 -> ProfilePhotoProblem.SIGN_IN
        code == 403 -> ProfilePhotoProblem.PERMISSION
        code == 409 -> ProfilePhotoProblem.BUSY
        code == 413 -> ProfilePhotoProblem.TOO_LARGE
        code == 429 -> ProfilePhotoProblem.RATE_LIMIT
        invalidUpload -> ProfilePhotoProblem.INVALID_IMAGE
        else -> ProfilePhotoProblem.UNAVAILABLE
    }

// Nunca usar Throwable.message como texto de interface, nem quando não há conexão.
internal fun profilePhotoFeedback(failure: Throwable, fallback: String): String = when (failure) {
    is ProfilePhotoInputException -> failure.problem.userMessage
    is ProfilePhotoServiceException -> failure.problem.userMessage
    else -> fallback
}
