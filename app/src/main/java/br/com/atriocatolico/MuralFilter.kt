package br.com.atriocatolico

internal enum class MuralFilter(val label: String) {
    RECENT("Recentes"),
    ANSWERED("Respondidas"),
    UNANSWERED("Sem respostas");

    fun includes(visibleAnswers: Long?): Boolean = when (this) {
        RECENT -> true
        ANSWERED -> visibleAnswers != null && visibleAnswers > 0L
        UNANSWERED -> visibleAnswers == 0L
    }
}
