package com.fhfelipefh.testmcp.security;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.LongSupplier;

public class ControlState {

    public static final long HUMAN_COOLDOWN_MILLIS = 5000;

    private final LongSupplier clock;
    private volatile long humanUntil;
    private volatile boolean paused;
    private volatile boolean readOnly;
    private final Set<Consent> granted = EnumSet.of(Consent.NONE);

    public ControlState(LongSupplier clock) {
        this.clock = clock;
    }

    public void humanInput() {
        humanUntil = clock.getAsLong() + HUMAN_COOLDOWN_MILLIS;
    }

    public boolean humanActive() {
        return clock.getAsLong() < humanUntil;
    }

    public boolean paused() {
        return paused;
    }

    public void setPaused(boolean value) {
        paused = value;
    }

    public boolean readOnly() {
        return readOnly;
    }

    public void setReadOnly(boolean value) {
        readOnly = value;
    }

    public synchronized boolean granted(Consent consent) {
        return granted.contains(consent);
    }

    public synchronized void setConsent(Consent consent, boolean value) {
        if (value) {
            granted.add(consent);
        } else if (consent != Consent.NONE) {
            granted.remove(consent);
        }
    }

    public Optional<String> refusal(boolean mutating, Consent consent) {
        if (mutating && paused) {
            return Optional.of("Agent control is paused. The player resumes it with F8.");
        }
        if (mutating && readOnly) {
            return Optional.of("Read-only mode is on. The player changes it in the TestMCP screen.");
        }
        if (mutating && consent != Consent.COMPANION && humanActive()) {
            return Optional.of("The player is using keyboard or mouse. Try again in a few seconds.");
        }
        if (!granted(consent)) {
            return Optional.of("Missing player consent: " + consent.name()
                    + ". The player grants it in the TestMCP screen (F9).");
        }
        return Optional.empty();
    }
}
