package br.com.atriocatolico

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteAvatarSamplingTest {
    @Test fun ordinaryPhotoKeepsItsOriginalResolution() {
        assertEquals(1, remoteAvatarSampleSize(400, 400))
        assertEquals(1, remoteAvatarSampleSize(512, 512))
    }

    @Test fun largerPhotosUseTheSmallestPowerOfTwoWithinTheBound() {
        assertEquals(2, remoteAvatarSampleSize(513, 512))
        assertEquals(2, remoteAvatarSampleSize(1024, 400))
        assertEquals(4, remoteAvatarSampleSize(400, 1025))
        assertEquals(4, remoteAvatarSampleSize(2000, 2000))
        for (side in 1..2000) {
            val sample = remoteAvatarSampleSize(side, 400)
            assertTrue((maxOf(side, 400) + sample - 1) / sample <= 512)
        }
    }

    @Test fun invalidDimensionsAreRejectedBeforeDecoding() {
        for ((width, height) in listOf(0 to 400, 400 to 0, 2001 to 400, 400 to 2001, -1 to 400)) {
            assertTrue(runCatching { remoteAvatarSampleSize(width, height) }.isFailure)
        }
    }
}
