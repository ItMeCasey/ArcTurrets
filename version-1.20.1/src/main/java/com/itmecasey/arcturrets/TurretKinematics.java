package com.itmecasey.arcturrets;

/**
 * Pure kinematic helpers for floor, wall, and ceiling mounted turrets.
 * Mount normal is represented as unit integer vector (nx, ny, nz).
 * Local space has +Y along the mount normal, +Z forward, +X right.
 */
public final class TurretKinematics {
    public record Angles(float yawDeg, float pitchDeg) {
    }

    private TurretKinematics() {
    }

    /** Shortest angular interpolation in degrees, handling 360-degree wrap cleanly. */
    public static float lerpAngle(float current, float target, float t) {
        float diff = wrapDegrees(target - current);
        return wrapDegrees(current + diff * net.minecraft.util.Mth.clamp(t, 0.0F, 1.0F));
    }

    public static float wrapDegrees(float deg) {
        float value = deg % 360.0F;
        if (value >= 180.0F) {
            value -= 360.0F;
        }
        if (value < -180.0F) {
            value += 360.0F;
        }
        return value;
    }

    /**
     * Converts a world-space vector (dx, dy, dz) from the turret pivot to the target into
     * mount-local (yaw, pitch) degrees where yaw=0 faces local +Z and pitch>0 aims upward toward local +Y.
     */
    public static Angles worldToLocalAngles(int nx, int ny, int nz, double dx, double dy, double dz) {
        // Basis matching our renderer rotation from default floor (+Y normal):
        double lx;
        double ly;
        double lz;
        if (ny > 0) {
            // Floor (UP)
            lx = dx;
            ly = dy;
            lz = dz;
        } else if (ny < 0) {
            // Ceiling (DOWN) — flipped around X
            lx = dx;
            ly = -dy;
            lz = -dz;
        } else if (nz < 0) {
            // North wall (-Z normal) — matches TurretRenderer Rx(90): (lx, ly, lz) -> (lx, -lz, ly)
            lx = dx;
            ly = dz;
            lz = -dy;
        } else if (nz > 0) {
            // South wall (+Z normal) — matches TurretRenderer Ry(180)*Rx(90): (lx, ly, lz) -> (-lx, -lz, -ly)
            lx = -dx;
            ly = -dz;
            lz = -dy;
        } else if (nx > 0) {
            // East wall (+X normal)
            lx = -dz;
            ly = dx;
            lz = -dy;
        } else {
            // West wall (-X normal)
            lx = dz;
            ly = -dx;
            lz = -dy;
        }
        double horiz = Math.sqrt(lx * lx + lz * lz);
        float yaw = (float) Math.toDegrees(Math.atan2(lx, lz));
        float pitch = (float) Math.toDegrees(Math.atan2(ly, horiz));
        // Keep barrel from clipping into its own mount base plate
        pitch = net.minecraft.util.Mth.clamp(pitch, -30.0F, 82.0F);
        return new Angles(yaw, pitch);
    }

    /** Converts mount-local yaw/pitch back into a unit world-space direction vector. */
    public static double[] localDirToWorld(int nx, int ny, int nz, float yawDeg, float pitchDeg) {
        double yaw = Math.toRadians(yawDeg);
        double pitch = Math.toRadians(pitchDeg);
        double cp = Math.cos(pitch);
        double lx = Math.sin(yaw) * cp;
        double ly = Math.sin(pitch);
        double lz = Math.cos(yaw) * cp;
        if (ny > 0) {
            return new double[] {lx, ly, lz};
        } else if (ny < 0) {
            return new double[] {lx, -ly, -lz};
        } else if (nz < 0) {
            return new double[] {lx, -lz, ly};
        } else if (nz > 0) {
            return new double[] {-lx, -lz, -ly};
        } else if (nx > 0) {
            return new double[] {ly, -lz, -lx};
        } else {
            return new double[] {-ly, -lz, lx};
        }
    }
}
