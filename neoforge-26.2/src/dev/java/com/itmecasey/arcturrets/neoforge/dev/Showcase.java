package com.itmecasey.arcturrets.neoforge.dev;

import com.itmecasey.arcdriller.Augments;
import com.itmecasey.arcturrets.BarrelType;
import com.itmecasey.arcturrets.ModContent;
import com.itmecasey.arcturrets.TurretSettings;
import com.itmecasey.arcturrets.block.TurretMountBlock;
import com.itmecasey.arcturrets.block.TurretMountBlockEntity;
import com.itmecasey.barelycore.api.event.BarelyCoreEvents;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Dev-only showcase arena with active floor, wall, and ceiling Arc Turrets fighting an ongoing mob onslaught.
 * Gated behind -PdevTools and -Darcturrets.showcase=true; never included in release jars.
 */
public final class Showcase {
    private static final int ORIGIN_X = 0;
    private static final int ORIGIN_Y = 70;
    private static final int ORIGIN_Z = 0;
    private static final int ARENA_RADIUS = 24;
    private static final int MAX_MOBS = 24;
    private static final int SPAWN_INTERVAL_TICKS = 45;

    private static boolean built;
    private static int tickCount;
    private static int waveCount;

    private Showcase() {
    }

    public static void install() {
        BarelyCoreEvents.serverStarted(server -> {
            built = false;
            tickCount = 0;
            waveCount = 0;
        });
        BarelyCoreEvents.serverTick(Showcase::tick);
    }

    private static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (level == null || server.getPlayerList().getPlayers().isEmpty()) {
            return;
        }
        if (!built) {
            buildArena(level);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                preparePlayer(player);
            }
            built = true;
            System.out.println("SHOWCASE Arena built at " + ORIGIN_X + ", " + ORIGIN_Y + ", " + ORIGIN_Z);
        }

        // Keep turrets topped up so the showcase never runs dry
        if (tickCount % 40 == 0) {
            refillTurrets(level);
        }

        // Spawn lively onslaught waves around the outer ring
        tickCount++;
        if (tickCount % SPAWN_INTERVAL_TICKS == 0) {
            AABB area = new AABB(ORIGIN_X - 28, ORIGIN_Y - 4, ORIGIN_Z - 28,
                    ORIGIN_X + 28, ORIGIN_Y + 12, ORIGIN_Z + 28);
            int alive = level.getEntitiesOfClass(Mob.class, area, e -> e instanceof Enemy && e.isAlive()).size();
            if (alive < MAX_MOBS) {
                spawnWave(level, Math.min(6, MAX_MOBS - alive));
            }
        }
    }

    private static void buildArena(ServerLevel level) {
        BlockState floor = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        BlockState trim = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState accent = Blocks.IRON_BLOCK.defaultBlockState();
        BlockState light = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState wall = Blocks.DEEPSLATE_TILES.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // Clear sky box & build flat arena floor
        for (int dx = -ARENA_RADIUS; dx <= ARENA_RADIUS; dx++) {
            for (int dz = -ARENA_RADIUS; dz <= ARENA_RADIUS; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > ARENA_RADIUS + 0.5) {
                    continue;
                }
                int x = ORIGIN_X + dx;
                int z = ORIGIN_Z + dz;
                level.setBlock(new BlockPos(x, ORIGIN_Y - 1, z),
                        (Math.abs(dx) % 6 == 0 && Math.abs(dz) % 6 == 0) ? light
                                : dist > ARENA_RADIUS - 1.5 ? trim : floor, 2);
                for (int dy = 0; dy <= 10; dy++) {
                    level.setBlock(new BlockPos(x, ORIGIN_Y + dy, z), air, 2);
                }
                // Low perimeter containment wall
                if (dist >= ARENA_RADIUS - 0.8 && dist <= ARENA_RADIUS + 0.5) {
                    level.setBlock(new BlockPos(x, ORIGIN_Y, z), wall, 2);
                    level.setBlock(new BlockPos(x, ORIGIN_Y + 1, z), wall, 2);
                }
            }
        }

        // Central glowing trim ring
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d >= 4.2 && d <= 5.2) {
                    level.setBlock(new BlockPos(ORIGIN_X + dx, ORIGIN_Y - 1, ORIGIN_Z + dz), accent, 2);
                }
            }
        }

        // 5 floor-mounted forward battery turrets (all 5 barrels including Seeking Missile Pod!)
        placeTurret(level, new BlockPos(ORIGIN_X - 4, ORIGIN_Y, ORIGIN_Z + 4), Direction.UP, BarrelType.RAILGUN, 0x4C7DFF,
                Map.of("range", 4, "speed", 3, "capacity", 3, "efficiency", 3, "targeting", 1, "static_stun", 2));
        placeTurret(level, new BlockPos(ORIGIN_X + 4, ORIGIN_Y, ORIGIN_Z + 4), Direction.UP, BarrelType.TESLA, 0x28BFFF,
                Map.of("range", 4, "speed", 3, "capacity", 3, "looting", 3, "static_stun", 3));
        placeTurret(level, new BlockPos(ORIGIN_X - 4, ORIGIN_Y, ORIGIN_Z - 4), Direction.UP, BarrelType.PULSE, 0x35F0C8,
                Map.of("range", 4, "speed", 5, "capacity", 3, "efficiency", 3, "collector", 1));
        placeTurret(level, new BlockPos(ORIGIN_X + 4, ORIGIN_Y, ORIGIN_Z - 4), Direction.UP, BarrelType.CRYO, 0x7CE8FF,
                Map.of("range", 4, "speed", 3, "capacity", 3, "targeting", 1, "collector", 1));
        placeTurret(level, new BlockPos(ORIGIN_X, ORIGIN_Y, ORIGIN_Z + 5), Direction.UP, BarrelType.MISSILE, 0xFFA21F,
                Map.of("range", 4, "speed", 4, "capacity", 3, "looting", 2));
        placeTurret(level, new BlockPos(ORIGIN_X, ORIGIN_Y, ORIGIN_Z - 5), Direction.UP, BarrelType.FLAMETHROWER, 0xFF6A0A,
                Map.of("range", 2, "speed", 4, "capacity", 3));

        // HUGE Dreadnought Siege Cannon right at center — climb in by right-clicking!
        BlockPos siegePos = new BlockPos(ORIGIN_X, ORIGIN_Y, ORIGIN_Z);
        level.setBlock(siegePos, ModContent.SIEGE_CANNON.defaultBlockState(), 3);
        if (level.getBlockEntity(siegePos) instanceof com.itmecasey.arcturrets.block.SiegeCannonBlockEntity cannon) {
            cannon.setEnergy(cannon.battery().capacity());
            cannon.setColor(0x35D6F0);
        }

        // 4 wall-mounted turrets on flank pillars
        int[][] pillars = {{-9, 0}, {9, 0}, {0, -9}, {0, 9}};
        Direction[] wallFaces = {Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH};
        BarrelType[] wallBarrels = {BarrelType.RAILGUN, BarrelType.PULSE, BarrelType.TESLA, BarrelType.CRYO};
        int[] wallColors = {0xFF4C8B, 0x46FF9A, 0x9B5CFF, 0x5CE1FF};
        for (int i = 0; i < 4; i++) {
            BlockPos base = new BlockPos(ORIGIN_X + pillars[i][0], ORIGIN_Y, ORIGIN_Z + pillars[i][1]);
            for (int y = 0; y < 4; y++) {
                level.setBlock(base.above(y), trim, 2);
            }
            level.setBlock(base.above(4), light, 2);
            BlockPos mountPos = base.above(2).relative(wallFaces[i]);
            placeTurret(level, mountPos, wallFaces[i], wallBarrels[i], wallColors[i],
                    Map.of("range", 3, "speed", 3, "capacity", 2));
        }

        // Overhead gantry with 2 ceiling-mounted turrets
        for (int dx = -4; dx <= 4; dx++) {
            level.setBlock(new BlockPos(ORIGIN_X + dx, ORIGIN_Y + 6, ORIGIN_Z), trim, 2);
        }
        level.setBlock(new BlockPos(ORIGIN_X - 4, ORIGIN_Y + 5, ORIGIN_Z), trim, 2);
        level.setBlock(new BlockPos(ORIGIN_X + 4, ORIGIN_Y + 5, ORIGIN_Z), trim, 2);
        for (int y = 0; y < 5; y++) {
            level.setBlock(new BlockPos(ORIGIN_X - 5, ORIGIN_Y + y, ORIGIN_Z), trim, 2);
            level.setBlock(new BlockPos(ORIGIN_X + 5, ORIGIN_Y + y, ORIGIN_Z), trim, 2);
        }
        level.setBlock(new BlockPos(ORIGIN_X - 5, ORIGIN_Y + 5, ORIGIN_Z), trim, 2);
        level.setBlock(new BlockPos(ORIGIN_X + 5, ORIGIN_Y + 5, ORIGIN_Z), trim, 2);
        level.setBlock(new BlockPos(ORIGIN_X - 5, ORIGIN_Y + 6, ORIGIN_Z), light, 2);
        level.setBlock(new BlockPos(ORIGIN_X + 5, ORIGIN_Y + 6, ORIGIN_Z), light, 2);

        placeTurret(level, new BlockPos(ORIGIN_X - 2, ORIGIN_Y + 5, ORIGIN_Z), Direction.DOWN, BarrelType.PULSE, 0xFFA21F,
                Map.of("range", 4, "speed", 4, "capacity", 2));
        placeTurret(level, new BlockPos(ORIGIN_X + 2, ORIGIN_Y + 5, ORIGIN_Z), Direction.DOWN, BarrelType.TESLA, 0x28BFFF,
                Map.of("range", 4, "speed", 3, "capacity", 2, "static_stun", 2));

        // 2 Arc Driller Wireless Chargers beside the battery
        placeWirelessCharger(level, new BlockPos(ORIGIN_X - 2, ORIGIN_Y, ORIGIN_Z + 2));
        placeWirelessCharger(level, new BlockPos(ORIGIN_X + 2, ORIGIN_Y, ORIGIN_Z - 2));

        // Set twilight time so Arc Effects glow vividly
        level.getServer().getCommands().performPrefixedCommand(
                level.getServer().createCommandSourceStack().withSuppressedOutput(), "time set 14000");
        spawnWave(level, 14);
    }

    private static void placeTurret(ServerLevel level, BlockPos pos, Direction facing, BarrelType barrel, int color,
                                    Map<String, Integer> chips) {
        level.setBlock(pos, ModContent.TURRET_MOUNT.defaultBlockState().setValue(TurretMountBlock.FACING, facing), 3);
        if (level.getBlockEntity(pos) instanceof TurretMountBlockEntity turret) {
            turret.swapBarrel(new ItemStack(ModContent.items().get(barrel.id())));
            int slot = TurretMountBlockEntity.CHIP_START;
            for (var entry : com.itmecasey.arcturrets.Names.TURRET_CHIPS) {
                int count = "muffler".equals(entry) ? 5 : chips.getOrDefault(entry, 0);
                if (count > 0) {
                    Item chipItem = Augments.chip(entry);
                    if (chipItem != null) {
                        turret.setItem(slot, new ItemStack(chipItem, Math.min(chipItem.getDefaultMaxStackSize(), count)));
                    }
                }
                slot++;
            }
            turret.updateSettings(TurretSettings.DEFAULT.withColor(color).withVolume(35));
            turret.setEnergy(turret.capacity());
        }
    }

    private static void placeWirelessCharger(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, com.itmecasey.arcdriller.ModContent.WIRELESS.defaultBlockState(), 3);
        if (level.getBlockEntity(pos) instanceof com.itmecasey.arcdriller.block.WirelessChargerBlockEntity charger) {
            charger.setEnergy(charger.capacity());
        }
    }

    private static void refillTurrets(ServerLevel level) {
        for (int dx = -12; dx <= 12; dx++) {
            for (int dy = 0; dy <= 6; dy++) {
                for (int dz = -12; dz <= 12; dz++) {
                    BlockPos p = new BlockPos(ORIGIN_X + dx, ORIGIN_Y + dy, ORIGIN_Z + dz);
                    if (level.getBlockEntity(p) instanceof TurretMountBlockEntity turret && turret.energy() < turret.capacity() / 2) {
                        turret.setEnergy(turret.capacity());
                    } else if (level.getBlockEntity(p) instanceof com.itmecasey.arcturrets.block.SiegeCannonBlockEntity cannon
                            && cannon.energy() < cannon.battery().capacity() / 2) {
                        cannon.setEnergy(cannon.battery().capacity());
                    }
                }
            }
        }
    }

    private static void spawnWave(ServerLevel level, int count) {
        waveCount++;
        List<String> pool = List.of("zombie", "skeleton", "husk", "pillager", "spider", "vindicator");
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0 * i / count) + (waveCount * 0.37);
            double dist = 15.0 + level.getRandom().nextDouble() * 5.0;
            double x = ORIGIN_X + 0.5 + Math.cos(angle) * dist;
            double z = ORIGIN_Z + 0.5 + Math.sin(angle) * dist;
            String id = pool.get((waveCount + i) % pool.size());
            EntityType<?> type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                    .getValue(net.minecraft.resources.Identifier.withDefaultNamespace(id));
            var entity = type.create(level, EntitySpawnReason.COMMAND);
            if (entity instanceof Mob mob) {
                mob.setPos(x, ORIGIN_Y + 0.1, z);
                mob.setYRot((float) Math.toDegrees(Math.atan2(ORIGIN_Z - z, ORIGIN_X - x)) - 90.0F);
                level.addFreshEntity(mob);
            }
        }
    }

    private static void preparePlayer(ServerPlayer player) {
        player.setGameMode(GameType.CREATIVE);
        player.teleportTo(ORIGIN_X + 0.5, ORIGIN_Y + 1.0, ORIGIN_Z + 12.5);
        player.setYRot(180.0F);
        player.setXRot(12.0F);
        var inv = player.getInventory();
        inv.setItem(0, new ItemStack(ModContent.FIELD_MANUAL));
        inv.setItem(1, new ItemStack(ModContent.TURRET_MOUNT));
        inv.setItem(2, new ItemStack(ModContent.items().get(BarrelType.RAILGUN.id())));
        inv.setItem(3, new ItemStack(ModContent.items().get(BarrelType.TESLA.id())));
        inv.setItem(4, new ItemStack(ModContent.items().get(BarrelType.PULSE.id())));
        inv.setItem(5, new ItemStack(ModContent.items().get(BarrelType.CRYO.id())));
        inv.setItem(6, new ItemStack(ModContent.items().get(BarrelType.MISSILE.id())));
        inv.setItem(7, new ItemStack(ModContent.SIEGE_CANNON));
        inv.setItem(8, new ItemStack(Augments.chip("muffler"), 5));
        player.sendSystemMessage(Component.literal("§b[Arc Turrets Showcase]§r 10 active turrets online — mob onslaught engaged!"));
    }
}
