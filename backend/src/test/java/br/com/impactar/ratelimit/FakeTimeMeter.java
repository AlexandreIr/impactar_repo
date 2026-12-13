package br.com.impactar.ratelimit;

import java.time.Duration;

import io.github.bucket4j.TimeMeter;

/** Relógio controlado para os buckets. */
class FakeTimeMeter implements TimeMeter {

    private long nanos;

    void advance(Duration duration) {
        nanos += duration.toNanos();
    }

    @Override
    public long currentTimeNanos() {
        return nanos;
    }

    @Override
    public boolean isWallClockBased() {
        return false;
    }
}
