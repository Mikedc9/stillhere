package com.stillhere.core;

/**
 * Pure deterministic damage rules for SEEN & UNSEEN (v1.4.0).
 * Isolated without Minecraft superclass dependencies so unit verification tests can run standalone.
 */
public final class EntityDamageRules {
    private EntityDamageRules() {}

    /**
     * EXACT UNSEEN per-UUID escalating HP damage table (1 heart = 2 HP):
     * 1st = 0 HP, 2nd = 4 HP, 3rd = 7 HP, 4th = 10 HP, 5th = 13 HP, 6th+ = 13 HP.
     */
    public static float computeUnseenDamage(int encounterCount) {
        return switch (encounterCount) {
            case 1 -> 0.0F;
            case 2 -> 4.0F;
            case 3 -> 7.0F;
            case 4 -> 10.0F;
            default -> encounterCount <= 0 ? 0.0F : 13.0F;
        };
    }

    /**
     * SEEN Corruption-scaled raw HP damage (default base=2.0, bonus=14.0 -> 2..16 HP across 0..100%).
     */
    public static float computeSeenRawDamage(float corruptionPercent, float baseDamage, float maxBonusDamage) {
        float clamped = Math.max(0.0F, Math.min(100.0F, corruptionPercent));
        return Math.round(baseDamage + (clamped / 100.0F) * maxBonusDamage);
    }

    /**
     * STRICT NON-LETHAL clamp for SEEN: remaining health is ALWAYS >= 1.0F (0.5 hearts), never kills!
     */
    public static float clampSeenNonLethal(float rawDamage, float currentHealth) {
        return Math.max(0.0F, Math.min(rawDamage, currentHealth - 1.0F));
    }
}
