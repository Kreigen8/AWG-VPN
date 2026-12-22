package ru.routevpn.app;

/** Accumulate short samples so extra probe callbacks cannot turn a small burst into a speed spike. */
final class TrafficRate {
    private long time = -1, rx, tx;
    long down, up;

    void reset() {
        time = -1;
        down = up = 0;
    }

    void sample(long now, long received, long sent) {
        long elapsed = now - time;
        if (time < 0 || elapsed < 0 || elapsed > 10_000 || received < rx || sent < tx) {
            down = up = 0;
        } else if (elapsed < 1000) {
            return;
        } else {
            down = Math.round((received - rx) * 1000.0 / elapsed);
            up = Math.round((sent - tx) * 1000.0 / elapsed);
        }
        time = now;
        rx = received;
        tx = sent;
    }
}
