package com.itmecasey.arcturrets;

import java.util.Map;

/**
 * Computes effective turret stats from fitted Arc Driller and Arc Turrets upgrade chips.
 * Pure Java so unit tests cover every scaling rule cleanly.
 */
public final class TurretUpgrades {
    public static final int BASE_CAPACITY = 500_000;
    public static final int MAX_INPUT = 100_000;

    private static final double[] RANGE_BONUS = {0.0, 4.0, 8.0, 12.0, 18.0, 26.0};
    private static final double[] SPEED_MULT = {1.0, 0.84, 0.70, 0.58, 0.46, 0.36};
    private static final int[] CAPACITY = {BASE_CAPACITY, 1_500_000, 3_000_000, 6_000_000, 12_000_000, 25_000_000};
    private static final double[] EFFICIENCY_MULT = {1.0, 0.88, 0.76, 0.64, 0.52, 0.40};
    private static final double[] SPEED_ENERGY_PENALTY = {1.0, 1.08, 1.18, 1.30, 1.45, 1.62};
    private static final double[] MUFFLER_VOLUME = {1.0, 0.78, 0.56, 0.36, 0.18, 0.0};

    private TurretUpgrades() {
    }

    /** Volume multiplier from fitted Muffler upgrade chips (tier 5 = completely silent). */
    public static double volumeMultiplier(Map<String, Integer> chips) {
        return MUFFLER_VOLUME[tier(chips, "muffler")];
    }

    public static int tier(Map<String, Integer> chips, String name) {
        return net.minecraft.util.Mth.clamp(chips.getOrDefault(name, 0), 0, 5);
    }

    public static double range(BarrelType barrel, Map<String, Integer> chips) {
        return barrel.baseRange() + RANGE_BONUS[tier(chips, "range")];
    }

    /** Pulse Repeater ramps fire rate faster with Overdrive/Speed chips. */
    public static int fireInterval(BarrelType barrel, Map<String, Integer> chips, int overdriveStacks) {
        int speed = tier(chips, "speed");
        double mult = SPEED_MULT[speed];
        if (barrel == BarrelType.PULSE && overdriveStacks > 0) {
            double ramp = Math.min(0.45, overdriveStacks * 0.05);
            mult *= (1.0 - ramp);
        }
        return Math.max(2, (int) Math.round(barrel.baseIntervalTicks() * mult));
    }

    public static int capacity(Map<String, Integer> chips) {
        return CAPACITY[tier(chips, "capacity")];
    }

    public static int energyPerShot(BarrelType barrel, Map<String, Integer> chips) {
        int speed = tier(chips, "speed");
        int eff = tier(chips, "efficiency");
        double cost = barrel.baseEnergyPerShot() * SPEED_ENERGY_PENALTY[speed] * EFFICIENCY_MULT[eff];
        return Math.max(100, (int) Math.round(cost));
    }

    public static int lootingLevel(Map<String, Integer> chips) {
        return tier(chips, "looting");
    }

    public static boolean hasCollector(Map<String, Integer> chips) {
        return tier(chips, "collector") > 0;
    }

    public static boolean hasTargeting(Map<String, Integer> chips) {
        return tier(chips, "targeting") > 0;
    }

    public static int stunTicks(Map<String, Integer> chips) {
        int stun = tier(chips, "static_stun");
        return stun <= 0 ? 0 : 10 + stun * 8;
    }

    public static float bonusDamage(BarrelType barrel, Map<String, Integer> chips) {
        int stun = tier(chips, "static_stun");
        return barrel.baseDamage() + stun * 0.75F;
    }
}
