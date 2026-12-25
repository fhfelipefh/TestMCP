package com.fhfelipefh.testmcp.security;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ControlStateTest {

    @Test
    void pauseReadOnlyAndHumanInputBlockOnlyMutations() {
        AtomicLong now = new AtomicLong();
        ControlState state = new ControlState(now::get);
        state.setPaused(true);
        assertTrue(state.refusal(true, Consent.NONE).isPresent());
        assertFalse(state.refusal(false, Consent.NONE).isPresent());
        state.setPaused(false);
        state.setReadOnly(true);
        assertTrue(state.refusal(true, Consent.NONE).isPresent());
        state.setReadOnly(false);
        state.humanInput();
        assertTrue(state.refusal(true, Consent.NONE).isPresent());
        now.addAndGet(ControlState.HUMAN_COOLDOWN_MILLIS);
        assertFalse(state.refusal(true, Consent.NONE).isPresent());
    }

    @Test
    void consentIsDeniedByDefault() {
        ControlState state = new ControlState(() -> 0L);
        assertTrue(state.refusal(false, Consent.SCREENSHOT).isPresent());
        state.setConsent(Consent.SCREENSHOT, true);
        assertFalse(state.refusal(false, Consent.SCREENSHOT).isPresent());
    }

    @Test
    void commandsCannotElevateOrTouchTheMod() {
        assertTrue(CommandPolicy.isForbidden("/op me"));
        assertTrue(CommandPolicy.isForbidden("execute as @s run minecraft:op @s"));
        assertTrue(CommandPolicy.isForbidden("//testmcp pause"));
        assertFalse(CommandPolicy.isForbidden("setblock 0 0 0 stone"));
        assertTrue(CommandPolicy.isChat("execute run say oi"));
    }
}
