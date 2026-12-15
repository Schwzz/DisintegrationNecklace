package com.disintegration;

/** Decides who the spell spares. Plain booleans so it can be tested without Minecraft. */
public final class ProtectionRules {
    private ProtectionRules() {
    }

    public static boolean isProtected(
            boolean protectedType,
            boolean owned,
            boolean protectedTeammate,
            boolean isPlayer,
            boolean casterMayHarmPlayer
    ) {
        return protectedType || owned || protectedTeammate || (isPlayer && !casterMayHarmPlayer);
    }
}
