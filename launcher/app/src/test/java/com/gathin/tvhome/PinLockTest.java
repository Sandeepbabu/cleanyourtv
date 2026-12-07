package com.gathin.tvhome;

import android.view.KeyEvent;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PinLockTest {
    @Test public void aPinIsFourToEightDigits() {
        assertTrue(HomeKeyService.validPin("0127"));
        assertTrue(HomeKeyService.validPin("12345678"));
    }

    @Test public void anythingElseLeavesTheLockOff() {
        assertFalse(HomeKeyService.validPin(""));
        assertFalse(HomeKeyService.validPin("123"));
        assertFalse(HomeKeyService.validPin("123456789"));
        assertFalse(HomeKeyService.validPin("12a4"));
        assertFalse(HomeKeyService.validPin("12 4"));
    }

    @Test public void remoteAndNumpadDigits() {
        assertEquals(0, PinLockActivity.digitOf(KeyEvent.KEYCODE_0));
        assertEquals(7, PinLockActivity.digitOf(KeyEvent.KEYCODE_7));
        assertEquals(9, PinLockActivity.digitOf(KeyEvent.KEYCODE_NUMPAD_9));
        assertEquals(-1, PinLockActivity.digitOf(KeyEvent.KEYCODE_DPAD_CENTER));
        assertEquals(-1, PinLockActivity.digitOf(KeyEvent.KEYCODE_BACK));
    }
}
