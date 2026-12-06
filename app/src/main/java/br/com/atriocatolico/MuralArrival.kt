package br.com.atriocatolico

internal data class MuralIncomingQuestion(val id: String, val author: String, val serverTime: Long)
internal data class MuralAudience(val friends: Set<String>, val blocked: Set<String>)
internal data class MuralArrivalBatch(
    val audience: MuralAudience,
    val bySource: Map<String, List<MuralIncomingQuestion>>,
)

// Cada consulta tem sua referência, porque o Firestore pode entregar os
// eventos do canal e de linhas do tempo em ordens diferentes.
internal class MuralArrivalTracker(private val viewer: String) {
    private var audience: MuralAudience? = null
    private val cursors = mutableMapOf<String, Cursor>()
    private class Cursor {
        var newest = Long.MIN_VALUE
    }

    fun observe(batch: MuralArrivalBatch?): Boolean {
        if (batch == null) return false
        if (audience != batch.audience) {
            audience = batch.audience
            cursors.clear()
        }
        var arrival = false
        for ((source, questions) in batch.bySource) {
            val previous = cursors[source]
            val cursor = previous ?: Cursor().also { cursors[source] = it }
            if (previous != null && questions.any {
                it.author != viewer && it.author !in batch.audience.blocked && it.serverTime > cursor.newest
            }) arrival = true
            // Mesmo itens bloqueados delimitam a janela consultada. Assim um
            // item antigo que reapareça na cauda não é confundido com novidade.
            val high = questions.maxOfOrNull { it.serverTime } ?: continue
            cursor.newest = maxOf(cursor.newest, high)
        }
        return arrival
    }
}

internal class MuralMotionLatch {
    private var lastConsumed = 0
    fun take(signal: Int): Boolean {
        if (signal <= lastConsumed) return false
        lastConsumed = signal
        return true
    }
}

private val muralAngleStops = floatArrayOf(0f, -5f, 5f, -4f, 3f, -2f, 1f, 0f, 0f)
private val muralDpStops = floatArrayOf(0f, 1.3f, -1.7f, 1.3f, -1f, .7f, -.3f, 0f, 0f)
internal const val MURAL_ALERT_MOTION_MS = 320

private fun interpolateMuralStops(stops: FloatArray, progress: Float): Float {
    val position = progress.coerceIn(0f, 1f) * stops.lastIndex
    val index = position.toInt().coerceAtMost(stops.lastIndex - 1)
    val fraction = position - index
    val start = stops[index]
    val delta = stops[index + 1] - start
    return start + (delta * fraction)
}

internal fun muralAlertAngle(progress: Float) = interpolateMuralStops(muralAngleStops, progress)
internal fun muralAlertOffsetDp(progress: Float) = interpolateMuralStops(muralDpStops, progress)
