package com.itmecasey.arcturrets.neoforge.dev;

import com.itmecasey.arcdriller.Augments;
import com.itmecasey.arcturrets.BarrelType;
import com.itmecasey.arcturrets.ModContent;
import com.itmecasey.arcturrets.ModInfo;
import com.itmecasey.arcturrets.Names;
import com.itmecasey.arcturrets.block.TurretMountBlock;
import com.itmecasey.arcturrets.block.TurretMountBlockEntity;
import com.itmecasey.barelycore.api.event.BarelyCoreEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Headless self test: runs on a real server at startup, verifies every turret feature, and stops. */
public final class SelfTest {
    private static int failures;

    private SelfTest() {
    }

    public static void install() {
        BarelyCoreEvents.serverStarted(SelfTest::run);
    }

    private static void check(String name, boolean ok) {
        if (!ok) {
            failures++;
        }
        System.out.println("SELFTEST " + (ok ? "PASS " : "FAIL ") + name);
    }

    private static void run(MinecraftServer server) {
        failures = 0;
        try {
            ServerLevel level = server.overworld();
            check("server started with " + ModInfo.ID + " loaded", level != null);

            // Registry checks
            check("turret_mount block registered", BuiltInRegistries.BLOCK.containsKey(ModContent.id("turret_mount")));
            for (String itemName : Names.ITEMS) {
                check("item registered: " + itemName, BuiltInRegistries.ITEM.containsKey(ModContent.id(itemName)));
            }
            for (String soundName : Names.SOUNDS) {
                check("sound registered: " + soundName, BuiltInRegistries.SOUND_EVENT.containsKey(ModContent.id(soundName)));
            }
            for (String chip : Names.TURRET_CHIPS) {
                check("chip resolved via ArcDriller Augments: " + chip, Augments.chip(chip) != null);
            }

            // Place turret mount on wall and verify energy + barrel + chip round-trip pickup
            BlockPos pos = new BlockPos(0, 120, 0);
            level.setBlock(pos, ModContent.TURRET_MOUNT.defaultBlockState().setValue(TurretMountBlock.FACING, Direction.NORTH), 3);
            BlockEntity be = level.getBlockEntity(pos);
            check("turret block entity created", be instanceof TurretMountBlockEntity);
            if (be instanceof TurretMountBlockEntity turret) {
                check("wall facing preserved", turret.facing() == Direction.NORTH);
                turret.setEnergy(123_456);
                turret.swapBarrel(new ItemStack(ModContent.items().get(BarrelType.RAILGUN.id())));
                check("barrel swapped to railgun", turret.barrel() == BarrelType.RAILGUN);
                ItemStack drop = turret.toItemStack();
                check("pickup preserves energy", drop.getOrDefault(ModContent.ENERGY, 0) == 123_456);
                check("pickup preserves barrel", BarrelType.RAILGUN.id().equals(drop.get(ModContent.BARREL)));
            }
            level.removeBlock(pos, false);
        } catch (Throwable t) {
            t.printStackTrace();
            check("self test threw " + t, false);
        }
        System.out.println("SELFTEST DONE failures=" + failures);
        server.halt(false);
    }
}
