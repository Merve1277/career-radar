package com.careerradar.ingestion.jobicy;

import java.time.Duration;
import java.util.function.LongSupplier;

/** One local session. A failed attempt still consumes the reservation. Never sleeps or retries. */
final class PilotBudget {
    private final LongSupplier ticker;
    private int requests;
    private int listings;
    private long last;

    PilotBudget(LongSupplier ticker) { this.ticker = ticker; }

    synchronized void reserve(int count) {
        long now = ticker.getAsLong();
        if (requests >= 4 || count < 0 || count > 20 - listings)
            throw new IllegalStateException("PILOT_LIMIT");
        if (requests > 0 && now - last < Duration.ofSeconds(60).toNanos())
            throw new IllegalStateException("PILOT_INTERVAL");
        last = now;
        requests++;
        listings += count;
    }
}
