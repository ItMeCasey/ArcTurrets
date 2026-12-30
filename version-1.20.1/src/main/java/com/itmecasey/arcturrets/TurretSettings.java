package com.itmecasey.arcturrets;

/** Player-configurable turret settings stored on the block entity and preserved when picked up. */
public record TurretSettings(boolean enabled, int redstoneMode, int color, int volume, TargetFilter filter) {
    public static final int REDSTONE_IGNORED = 0;
    public static final int REDSTONE_HIGH = 1;
    public static final int REDSTONE_LOW = 2;

    public static final int DEFAULT_COLOR = 0x35D6F0;

    public static final TurretSettings DEFAULT = new TurretSettings(
            true, REDSTONE_IGNORED, DEFAULT_COLOR, 46, TargetFilter.HOSTILES);

    public enum TargetFilter {
        HOSTILES,
        ALL_MOBS,
        RAIDERS_AND_BOSSES;

        public TargetFilter next() {
            TargetFilter[] values = values();
            return values[(ordinal() + 1) % values.length];
        }
    }

    public TurretSettings withEnabled(boolean value) {
        return new TurretSettings(value, redstoneMode, color, volume, filter);
    }

    public TurretSettings withRedstoneMode(int mode) {
        return new TurretSettings(enabled, Math.floorMod(mode, 3), color, volume, filter);
    }

    public TurretSettings withColor(int rgb) {
        return new TurretSettings(enabled, redstoneMode, rgb & 0xFFFFFF, volume, filter);
    }

    public TurretSettings withVolume(int vol) {
        return new TurretSettings(enabled, redstoneMode, color, net.minecraft.util.Mth.clamp(vol, 0, 100), filter);
    }

    public TurretSettings withFilter(TargetFilter targetFilter) {
        return new TurretSettings(enabled, redstoneMode, color, volume, targetFilter);
    }

    public boolean redstoneAllows(boolean powered) {
        return switch (redstoneMode) {
            case REDSTONE_HIGH -> powered;
            case REDSTONE_LOW -> !powered;
            default -> true;
        };
    }
}
