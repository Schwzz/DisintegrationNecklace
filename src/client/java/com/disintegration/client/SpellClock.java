package com.disintegration.client;

/** Smooths server ticks for rendering. The rendered age never passes the latest age the server sent. */
public final class SpellClock {
    private static final long MIN_BLEND_NANOS = 50_000_000L;
    private static final long MAX_BLEND_NANOS = 500_000_000L;

    private float from;
    private int latest;
    private long syncedAtNanos;
    private long blendNanos = MIN_BLEND_NANOS;

    public SpellClock(int serverAge, long nowNanos) {
        this.from = serverAge;
        this.latest = serverAge;
        this.syncedAtNanos = nowNanos;
    }

    public void sync(int serverAge, long nowNanos) {
        if (serverAge <= this.latest) {
            return;
        }
        this.from = this.ageAt(nowNanos);
        // Blend over the observed packet gap, so low TPS slows the animation instead of stuttering it.
        this.blendNanos = Math.max(MIN_BLEND_NANOS, Math.min(MAX_BLEND_NANOS, nowNanos - this.syncedAtNanos));
        this.latest = serverAge;
        this.syncedAtNanos = nowNanos;
    }

    public float ageAt(long nowNanos) {
        float fraction = Math.min(1.0F, (nowNanos - this.syncedAtNanos) / (float) this.blendNanos);
        return this.from + (this.latest - this.from) * fraction;
    }

    public int latest() {
        return this.latest;
    }
}
