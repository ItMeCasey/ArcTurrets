package com.itmecasey.arcturrets;

import java.util.Locale;

/** The four launch barrel heads for the modular Arc Turret mount. */
public enum BarrelType {
    RAILGUN("railgun_barrel", 0x4C7DFF, 18.0F, 34, 14_000, 18.0, 0, 0, 0.36F),
    TESLA("tesla_barrel", 0x28BFFF, 7.5F, 22, 9_500, 12.0, 4, 0, 0.16F),
    PULSE("pulse_barrel", 0x35F0C8, 5.5F, 9, 4_200, 14.0, 0, 0, 0.22F),
    CRYO("cryo_barrel", 0x7CE8FF, 3.0F, 10, 5_000, 13.0, 0, 80, 0.08F),
    MISSILE("missile_barrel", 0xFFA21F, 14.0F, 42, 16_000, 26.0, 0, 0, 0.30F),
    FLAMETHROWER("flamethrower_barrel", 0xFF6A0A, 4.5F, 6, 3_200, 9.0, 0, 0, 0.05F);

    private final String id;
    private final int defaultColor;
    private final float baseDamage;
    private final int baseIntervalTicks;
    private final int baseEnergyPerShot;
    private final double baseRange;
    private final int chainHops;
    private final int slowTicks;
    private final float recoilKick;

    BarrelType(String id, int defaultColor, float baseDamage, int baseIntervalTicks, int baseEnergyPerShot,
               double baseRange, int chainHops, int slowTicks, float recoilKick) {
        this.id = id;
        this.defaultColor = defaultColor;
        this.baseDamage = baseDamage;
        this.baseIntervalTicks = baseIntervalTicks;
        this.baseEnergyPerShot = baseEnergyPerShot;
        this.baseRange = baseRange;
        this.chainHops = chainHops;
        this.slowTicks = slowTicks;
        this.recoilKick = recoilKick;
    }

    public String id() {
        return id;
    }

    public int defaultColor() {
        return defaultColor;
    }

    public float baseDamage() {
        return baseDamage;
    }

    public int baseIntervalTicks() {
        return baseIntervalTicks;
    }

    public int baseEnergyPerShot() {
        return baseEnergyPerShot;
    }

    public double baseRange() {
        return baseRange;
    }

    public int chainHops() {
        return chainHops;
    }

    public int slowTicks() {
        return slowTicks;
    }

    public float recoilKick() {
        return recoilKick;
    }

    public String effectPreset() {
        return switch (this) {
            case RAILGUN -> "railgun";
            case TESLA -> "chain";
            case PULSE -> "pulse";
            case CRYO -> "water";
            case MISSILE -> "explosion";
            case FLAMETHROWER -> "flamethrower";
        };
    }

    public String soundName() {
        return "turret_" + name().toLowerCase(Locale.ROOT);
    }

    public static BarrelType byId(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        for (BarrelType type : values()) {
            if (type.id.equals(id) || type.name().equalsIgnoreCase(id)) {
                return type;
            }
        }
        return null;
    }
}
