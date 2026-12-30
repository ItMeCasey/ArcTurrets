package com.itmecasey.arcturrets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class TurretRulesTest {
    @Test
    void barrelLookupAndDefaults() {
        for (BarrelType type : BarrelType.values()) {
            assertEquals(type, BarrelType.byId(type.id()));
            assertTrue(type.baseDamage() > 0);
            assertTrue(type.baseRange() > 0);
            assertTrue(type.baseEnergyPerShot() > 0);
        }
        assertEquals(null, BarrelType.byId("nonexistent"));
    }

    @Test
    void upgradesScaleRangeSpeedCapacityAndEfficiency() {
        Map<String, Integer> bare = Map.of();
        Map<String, Integer> maxed = Map.of(
                "range", 5,
                "speed", 5,
                "capacity", 5,
                "efficiency", 5,
                "looting", 3,
                "collector", 1,
                "targeting", 1,
                "static_stun", 4);

        assertTrue(TurretUpgrades.range(BarrelType.RAILGUN, maxed) > TurretUpgrades.range(BarrelType.RAILGUN, bare));
        assertTrue(TurretUpgrades.fireInterval(BarrelType.PULSE, maxed, 6)
                < TurretUpgrades.fireInterval(BarrelType.PULSE, bare, 0));
        assertTrue(TurretUpgrades.capacity(maxed) > TurretUpgrades.capacity(bare));
        assertTrue(TurretUpgrades.energyPerShot(BarrelType.RAILGUN, Map.of("efficiency", 5))
                < TurretUpgrades.energyPerShot(BarrelType.RAILGUN, bare));
        assertTrue(TurretUpgrades.hasCollector(maxed));
        assertTrue(TurretUpgrades.hasTargeting(maxed));
        assertEquals(3, TurretUpgrades.lootingLevel(maxed));
        assertTrue(TurretUpgrades.stunTicks(maxed) > 0);
        assertTrue(TurretUpgrades.bonusDamage(BarrelType.TESLA, maxed) > BarrelType.TESLA.baseDamage());
        assertEquals(1.0, TurretUpgrades.volumeMultiplier(bare), 0.001);
        assertTrue(TurretUpgrades.volumeMultiplier(Map.of("muffler", 2)) < 1.0);
        assertEquals(0.0, TurretUpgrades.volumeMultiplier(Map.of("muffler", 5)), 0.001);
    }

    @Test
    void redstoneModesAndAngleInterpolation() {
        TurretSettings s = TurretSettings.DEFAULT;
        assertTrue(s.redstoneAllows(false));
        assertTrue(s.redstoneAllows(true));
        assertFalse(s.withRedstoneMode(TurretSettings.REDSTONE_HIGH).redstoneAllows(false));
        assertTrue(s.withRedstoneMode(TurretSettings.REDSTONE_HIGH).redstoneAllows(true));
        assertTrue(s.withRedstoneMode(TurretSettings.REDSTONE_LOW).redstoneAllows(false));
        assertFalse(s.withRedstoneMode(TurretSettings.REDSTONE_LOW).redstoneAllows(true));

        // Wrap-around lerp across 180/-180 takes the short path
        float mid = TurretKinematics.lerpAngle(170.0F, -170.0F, 0.5F);
        assertEquals(180.0F, Math.abs(mid), 0.1F);

        // Floor-mounted target directly +Z has yaw=0, pitch=0
        TurretKinematics.Angles floor = TurretKinematics.worldToLocalAngles(0, 1, 0, 0, 0, 10);
        assertEquals(0.0F, floor.yawDeg(), 0.01F);
        assertEquals(0.0F, floor.pitchDeg(), 0.01F);

        // Ceiling-mounted direction round-trip stays unit length
        double[] dir = TurretKinematics.localDirToWorld(0, -1, 0, 45.0F, 20.0F);
        double len = Math.sqrt(dir[0] * dir[0] + dir[1] * dir[1] + dir[2] * dir[2]);
        assertEquals(1.0, len, 0.001);
    }
}
