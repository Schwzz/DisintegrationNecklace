package com.disintegration.client;

/** How dissolved a struck entity looks: 0 is normal, 1 is gone. */
public final class DissolveCurve {
    private DissolveCurve() {
    }

    public static float progress(float impactAge, boolean resilient, boolean dead, float shimmerPhase) {
        if (impactAge < 0.0F) {
            return 0.0F;
        }
        float dissolve = smoothstep(impactAge / 18.0F) * (resilient ? 0.62F : 1.0F);
        float shimmer = (float) Math.sin(impactAge * 1.7F + shimmerPhase) * 0.035F * (1.0F - dissolve);
        // Survivors fade back completely, shimmer included.
        float remaining = dead ? 1.0F : 1.0F - smoothstep((impactAge - 20.0F) / 10.0F);
        return Math.max(0.0F, Math.min(1.0F, dissolve + shimmer)) * remaining;
    }

    private static float smoothstep(float value) {
        float clamped = Math.max(0.0F, Math.min(1.0F, value));
        return clamped * clamped * (3.0F - 2.0F * clamped);
    }
}
