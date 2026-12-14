package net.starkfusion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SmokeTest {
    @Test
    void modIdIsStable() {
        assertEquals("stark_fusion", StarkFusion.MOD_ID);
    }
}
