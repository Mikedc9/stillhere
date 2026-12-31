package com.stillhere.audit;

import com.stillhere.core.EntityDamageRules;

/**
 * Automated verification for v1.4.0 entity damage rules:
 * - UNSEEN exact escalating HP table: 1st=0, 2nd=4, 3rd=7, 4th=10, 5th=13, 6th+=13
 * - SEEN Corruption-scaled formula & strict non-lethal clamp (>= 1.0F HP always!)
 */
public final class EntityDamageVerification {
    public static void main(String[] args) {
        int failures = 0;

        // 1. Verify UNSEEN exact encounter table
        float[] expected = {0.0f, 4.0f, 7.0f, 10.0f, 13.0f, 13.0f, 13.0f, 13.0f};
        for (int i = 0; i < expected.length; i++) {
            int count = i + 1;
            float got = EntityDamageRules.computeUnseenDamage(count);
            if (Math.abs(got - expected[i]) > 0.001f) {
                System.err.println("FAIL UNSEEN encounter #" + count + ": expected=" + expected[i] + " got=" + got);
                failures++;
            }
        }
        System.out.println("UNSEEN exact HP table verified: 1st=0, 2nd=4, 3rd=7, 4th=10, 5th=13, 6th+=13");

        // 2. Verify SEEN Corruption scaling + strict non-lethal clamp (>= 1.0F HP)
        float[] testCorruptions = {0f, 25f, 50f, 75f, 100f};
        float[] expectedRaw = {2f, 6f, 9f, 13f, 16f};
        float[] testHealths = {20.0f, 10.0f, 4.0f, 1.5f, 1.0f};
        for (int idx = 0; idx < testCorruptions.length; idx++) {
            float corr = testCorruptions[idx];
            float raw = EntityDamageRules.computeSeenRawDamage(corr, 2.0f, 14.0f);
            if (Math.abs(raw - expectedRaw[idx]) > 0.001f) {
                System.err.println("FAIL SEEN raw dmg at corr=" + corr + ": expected=" + expectedRaw[idx] + " got=" + raw);
                failures++;
            }
            for (float hp : testHealths) {
                float applied = EntityDamageRules.clampSeenNonLethal(raw, hp);
                float remaining = hp - applied;
                if (remaining < 1.0f - 0.0001f) {
                    System.err.println("FAIL SEEN lethal clamp: corr=" + corr + " hp=" + hp + " rem=" + remaining);
                    failures++;
                }
            }
        }
        System.out.println("SEEN Corruption scaling (2/6/9/13/16 HP) & strict >=1.0F non-lethal clamp verified.");

        if (failures > 0) {
            throw new AssertionError("EntityDamageVerification failed with " + failures + " errors");
        }
        System.out.println("ALL ENTITY DAMAGE CHECKS PASSED.");
    }
}
