package br.com.atriocatolico

/** Mantém a resolução normal de 400 px e limita o lado decodificado a 512 px. */
internal fun remoteAvatarSampleSize(width: Int, height: Int): Int {
    require(width in 1..2000 && height in 1..2000)
    val longest = maxOf(width, height)
    var sample = 1
    while ((longest + sample - 1) / sample > 512) sample *= 2
    return sample
}
