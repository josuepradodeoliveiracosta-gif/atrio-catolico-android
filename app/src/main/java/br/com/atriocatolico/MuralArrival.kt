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
        val seenAtNewest = hashSetOf<String>()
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
            val visible = questions.filterNot { it.author in batch.audience.blocked }
            if (previous != null && visible.any {
                it.author != viewer && (it.serverTime > cursor.newest ||
                    it.serverTime == cursor.newest && it.id !in cursor.seenAtNewest)
            }) arrival = true
            val high = visible.maxOfOrNull { it.serverTime } ?: continue
            if (high > cursor.newest) {
                cursor.newest = high
                cursor.seenAtNewest.clear()
            }
            for (entry in visible) if (entry.serverTime == cursor.newest) cursor.seenAtNewest += entry.id
        }
        return arrival
    }
}

private val muralAngleStops = floatArrayOf(0f, -5f, 5f, -4f, 3f, -2f, 1f, 0f, 0f)
private val muralDpStops = floatArrayOf(0f, 1.3f, -1.7f, 1.3f, -1f, .7f, -.3f, 0f, 0f)
internal const val MURAL_ALERT_MOTION_MS = 320

private fun interpolateMuralStops(stops: FloatArray, progress: Float): Float {
    val position = progress.coerceIn(0f, 1f) * stops.lastIndex
    val index = position.toInt().coerceAtMost(stops.lastIndex - 1)
    return stops[index] + (stops[index + 1] - stops[index]) * (position - index)
}

internal fun muralAlertAngle(progress: Float) = interpolateMuralStops(muralAngleStops, progress)
internal fun muralAlertOffsetDp(progress: Float) = interpolateMuralStops(muralDpStops, progress)
