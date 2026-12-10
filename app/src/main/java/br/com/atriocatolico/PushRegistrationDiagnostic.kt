package br.com.atriocatolico

/**
 * Diagnóstico público e seguro do cadastro FCM.
 * Não expor UID, token, endpoint, credenciais ou mensagens de exceção.
 */
internal enum class PushRegistrationProblem {
    SESSION_CHANGED,
    TOKEN_UNAVAILABLE,
    PLAY_SERVICES_UNAVAILABLE,
    TOKEN_SERVICE_UNAVAILABLE,
    TOKEN_CONFIG_OR_AUTH,
    FIRESTORE_PERMISSION_DENIED,
    FIRESTORE_UNAVAILABLE,
    FIRESTORE_WRITE_FAILED,
    TOPIC_SUBSCRIPTION_FAILED
}

/** Mensagens de interface; as categorias técnicas permanecem no diagnóstico interno. */
internal fun pushRegistrationMessage(problem: PushRegistrationProblem?): String = when (problem) {
    PushRegistrationProblem.SESSION_CHANGED,
    PushRegistrationProblem.TOKEN_CONFIG_OR_AUTH ->
        "Entre novamente na sua conta e tente ativar os avisos."
    PushRegistrationProblem.PLAY_SERVICES_UNAVAILABLE ->
        "Atualize os Serviços do Google Play e tente ativar os avisos novamente."
    PushRegistrationProblem.TOKEN_UNAVAILABLE,
    PushRegistrationProblem.TOKEN_SERVICE_UNAVAILABLE,
    PushRegistrationProblem.FIRESTORE_UNAVAILABLE ->
        "Não foi possível ativar os avisos. Confira a conexão e tente novamente."
    PushRegistrationProblem.FIRESTORE_PERMISSION_DENIED,
    PushRegistrationProblem.FIRESTORE_WRITE_FAILED ->
        "Não foi possível ativar os avisos neste aparelho. Tente novamente mais tarde."
    PushRegistrationProblem.TOPIC_SUBSCRIPTION_FAILED ->
        "Não foi possível ativar os comunicados. Tente novamente."
    null -> "A ativação dos avisos foi interrompida. Tente novamente."
}
