package br.com.atriocatolico

import org.junit.Assert.*
import org.junit.Test

class FeedMediaBoundsTest {
    @Test fun acceptsSmallImagesWithoutUpscaling() {
        assertEquals(1, feedImageSampleSize(1, 1, 1))
        assertEquals(1, feedImageSampleSize(1024, 512, FEED_IMAGE_MAX_BYTES))
    }
    @Test fun roundsSamplingUpToPowerOfTwo() {
        assertEquals(2, feedImageSampleSize(1025, 512, 100))
        assertEquals(4, feedImageSampleSize(1024, 3001, 100))
        assertEquals(16, feedImageSampleSize(16_384, 512, 100))
    }
    @Test fun rejectsEmptyOversizedOrInvalidDimensions() {
        for (bytes in listOf(-1, 0, FEED_IMAGE_MAX_BYTES + 1, Int.MAX_VALUE)) {
            assertNull(feedImageSampleSize(512, 512, bytes))
        }
        assertNull(feedImageSampleSize(0, 512, 100))
        assertNull(feedImageSampleSize(512, -1, 100))
        assertNull(feedImageSampleSize(Int.MAX_VALUE, Int.MAX_VALUE, 100))
        assertNull(feedImageSampleSize(16_385, 1, 100))
    }
    @Test fun rejectsDecompressionBombBeforeAllocatingPixels() {
        assertEquals(8, feedImageSampleSize(8192, 8192, 100))
        assertNull(feedImageSampleSize(8193, 8192, 100))
        assertNull(feedImageSampleSize(16_384, 16_384, 100))
    }
}
