package com.suitefish.suitefishapk.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ImageLoaderTest {

    @Test
    public void largePicturesAreShrunk() {
        assertEquals(1, ImageLoader.sampleSize(192, 192));
        assertEquals(1, ImageLoader.sampleSize(512, 512));
        assertEquals(2, ImageLoader.sampleSize(1024, 500));
        // The largest picture the web interface accepts would need 256 MB otherwise.
        int s = ImageLoader.sampleSize(8000, 8000);
        assertTrue(8000 / s < 768);
    }
}
