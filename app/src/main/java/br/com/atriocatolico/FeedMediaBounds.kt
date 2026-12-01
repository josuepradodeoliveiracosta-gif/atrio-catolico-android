package br.com.atriocatolico

// Contrato do documento de mídia + limite de decodificação no feed.
// Sem cache de bytes ou bitmap entre contas, posts ou inscrições.
internal const val FEED_IMAGE_MAX_BYTES = 524_288
internal const val FEED_IMAGE_MAX_EDGE = 1024
private const val MAX_SOURCE_EDGE = 16_384
private const val MAX_SOURCE_PIXELS = 64L * 1024 * 1024

internal fun feedImageSampleSize(width: Int, height: Int, byteCount: Int): Int? {
    if (byteCount !in 1..FEED_IMAGE_MAX_BYTES ||
        width !in 1..MAX_SOURCE_EDGE || height !in 1..MAX_SOURCE_EDGE ||
        width.toLong() * height.toLong() > MAX_SOURCE_PIXELS) return null
    var sample = 1
    val edge = maxOf(width, height)
    while ((edge.toLong() + sample - 1) / sample > FEED_IMAGE_MAX_EDGE) sample *= 2
    return sample
}
