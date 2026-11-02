package com.example.mobilebanking.domain.model.identity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class ModelLayoutTest {

    @Test
    public void singleNhwcInput_isDetected() {
        ModelLayout layout = ModelLayout.detect(Collections.singletonList(new int[]{1, 112, 112, 3}),
                new int[]{1, 192});
        assertNotNull(layout);
        assertFalse(layout.channelsFirst);
        assertEquals(1, layout.inputCount);
        assertEquals(112, layout.size);
        assertEquals(192, layout.dimension);
        assertEquals(1, layout.outputRows());
        assertEquals("tflite-112-192", layout.version());
    }

    @Test
    public void qualcommTwoInputNchw_isDetected() {
        ModelLayout layout = ModelLayout.detect(
                Arrays.asList(new int[]{1, 3, 112, 112}, new int[]{1, 3, 112, 112}), new int[]{2, 128});
        assertNotNull(layout);
        assertTrue(layout.channelsFirst);
        assertEquals(2, layout.inputCount);
        assertEquals(112, layout.size);
        assertEquals(128, layout.dimension);
        assertEquals(2, layout.outputRows());
        assertEquals("tflite-112-128-nchw-x2", layout.version());
    }

    @Test
    public void singleNchwInput_isDetected() {
        ModelLayout layout = ModelLayout.detect(Collections.singletonList(new int[]{1, 3, 160, 160}),
                new int[]{1, 512});
        assertNotNull(layout);
        assertTrue(layout.channelsFirst);
        assertEquals(160, layout.size);
    }

    @Test
    public void wrongShapes_areRejected() {
        // đầu ra không khớp số đầu vào
        assertNull(ModelLayout.detect(Arrays.asList(new int[]{1, 3, 112, 112}, new int[]{1, 3, 112, 112}),
                new int[]{1, 128}));
        // hai đầu vào khác nhau
        assertNull(ModelLayout.detect(Arrays.asList(new int[]{1, 3, 112, 112}, new int[]{1, 3, 96, 96}),
                new int[]{2, 128}));
        // không phải ảnh 3 kênh vuông
        assertNull(ModelLayout.detect(Collections.singletonList(new int[]{1, 112, 96, 3}), new int[]{1, 128}));
        assertNull(ModelLayout.detect(Collections.singletonList(new int[]{1, 4, 112, 112}), new int[]{1, 128}));
        // batch khác 1, thiếu chiều, ba đầu vào
        assertNull(ModelLayout.detect(Collections.singletonList(new int[]{2, 112, 112, 3}), new int[]{2, 128}));
        assertNull(ModelLayout.detect(Collections.singletonList(new int[]{112, 112, 3}), new int[]{1, 128}));
        assertNull(ModelLayout.detect(Arrays.asList(new int[]{1, 3, 112, 112}, new int[]{1, 3, 112, 112},
                new int[]{1, 3, 112, 112}), new int[]{3, 128}));
        // đầu ra không phải [k,D] hoặc D vô lý
        assertNull(ModelLayout.detect(Collections.singletonList(new int[]{1, 112, 112, 3}), new int[]{1, 1, 128}));
        assertNull(ModelLayout.detect(Collections.singletonList(new int[]{1, 112, 112, 3}), new int[]{1, 2}));
        assertNull(ModelLayout.detect(Collections.<int[]>emptyList(), new int[]{1, 128}));
    }
}
