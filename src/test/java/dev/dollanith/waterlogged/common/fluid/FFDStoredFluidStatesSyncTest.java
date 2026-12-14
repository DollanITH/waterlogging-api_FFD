package dev.dollanith.waterlogged.common.fluid;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FFDStoredFluidStatesSyncTest {
    @Test
    void dryPaletteOnlyRejectsStoredRecordOnServer() {
        assertTrue(FFDStoredFluidStates.shouldRejectDryHostRecord(
                false, true, false));
        assertFalse(FFDStoredFluidStates.shouldRejectDryHostRecord(
                true, true, false));
    }

    @Test
    void clientPaletteChangesDoNotDeleteServerSynchronizedRecord() {
        assertFalse(FFDStoredFluidStates.shouldRemoveOnStateChange(
                true, false, true, false, true, false));
        assertTrue(FFDStoredFluidStates.shouldRemoveOnStateChange(
                false, false, true, false, true, false));
        assertFalse(FFDStoredFluidStates.shouldRemoveOnStateChange(
                false, true, true, false, true, false));
    }
}
