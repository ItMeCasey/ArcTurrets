package com.itmecasey.arcturrets.block;

import com.itmecasey.arcdriller.WirelessRules;
import com.itmecasey.arcdriller.block.WirelessChargerBlockEntity;
import com.itmecasey.arcdriller.item.UpgradeChipItem;
import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.api.ArcEffects;
import com.itmecasey.arcturrets.BarrelType;
import com.itmecasey.arcturrets.ModContent;
import com.itmecasey.arcturrets.Names;
import com.itmecasey.arcturrets.TurretKinematics;
import com.itmecasey.arcturrets.TurretSettings;
import com.itmecasey.arcturrets.TurretUpgrades;
import com.itmecasey.arcturrets.item.BarrelHeadItem;
import com.itmecasey.arcturrets.menu.TurretMenu;
import com.itmecasey.barelycore.api.storage.BarelyCoreBattery;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Articulated modular defense turret powered by Forge Energy or an Arc Wireless Charger in range. */
public class TurretMountBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer {
    public static final int BARREL_SLOT = 0;
    public static final int CHIP_START = 1;
    public static final int CHIP_COUNT = Names.TURRET_CHIPS.size();
    public static final int SLOTS = 1 + CHIP_COUNT;

    private static final int[] NO_SLOTS = new int[0];
    private static final int WIRELESS_SCAN_INTERVAL = 20;
    private static final int WIRELESS_SEARCH_RADIUS = 16;

    /** Installed by client init if any extra client tick logic is needed. */
    public static Consumer<TurretMountBlockEntity> clientHook = turret -> { };

    private NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private BarelyCoreBattery battery = new BarelyCoreBattery(TurretUpgrades.BASE_CAPACITY, TurretUpgrades.MAX_INPUT, 0, this::setChanged);
    private TurretSettings settings = TurretSettings.DEFAULT;

    private float targetYaw;
    private float targetPitch;
    private float aimYaw;
    private float aimPitch;
    private float renderYaw;
    private float renderPitch;
    private float prevRenderYaw;
    private float prevRenderPitch;
    private float recoil;
    private float prevRecoil;
    private int lockedTargetId = -1;
    private int cooldown;
    private int overdriveStacks;
    private int overdriveDecay;
    private int scanTimer;
    private int wirelessTimer;
    @Nullable
    private BlockPos cachedCharger;

    private static final class HomingMissile {
        Vec3 pos;
        Vec3 vel;
        final int targetId;
        final int color;
        final float damage;
        final int stunTicks;
        final int looting;
        int life;

        HomingMissile(Vec3 pos, Vec3 vel, int targetId, int color, float damage, int stunTicks, int looting) {
            this.pos = pos;
            this.vel = vel;
            this.targetId = targetId;
            this.color = color;
            this.damage = damage;
            this.stunTicks = stunTicks;
            this.looting = looting;
            this.life = 80;
        }
    }

    private final List<HomingMissile> activeMissiles = new ArrayList<>();

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> energy() & 0xFFFF;
                case 1 -> energy() >>> 16;
                case 2 -> capacity() & 0xFFFF;
                case 3 -> capacity() >>> 16;
                case 4 -> settings.enabled() ? 1 : 0;
                case 5 -> settings.redstoneMode();
                case 6 -> settings.volume();
                case 7 -> settings.filter().ordinal();
                case 8 -> settings.color() & 0xFFFF;
                case 9 -> settings.color() >>> 16;
                case 10 -> lockedTargetId >= 0 ? 1 : 0;
                case 11 -> barrel() != null ? barrel().ordinal() + 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return 12;
        }
    };

    public TurretMountBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.TURRET_ENTITY, pos, state);
    }

    public Direction facing() {
        return getBlockState().hasProperty(TurretMountBlock.FACING)
                ? getBlockState().getValue(TurretMountBlock.FACING)
                : Direction.UP;
    }

    public BarelyCoreBattery battery() {
        int cap = capacity();
        if (battery.capacity() != cap) {
            int kept = Math.min(battery.amount(), cap);
            battery = new BarelyCoreBattery(cap, TurretUpgrades.MAX_INPUT, 0, this::setChanged);
            battery.set(kept);
        }
        return battery;
    }

    public int energy() {
        return battery().amount();
    }

    public void setEnergy(int value) {
        battery().set(net.minecraft.util.Mth.clamp(value, 0, capacity()));
    }

    public int capacity() {
        return TurretUpgrades.capacity(chipMap());
    }

    @Nullable
    public BarrelType barrel() {
        ItemStack stack = items.get(BARREL_SLOT);
        return stack.getItem() instanceof BarrelHeadItem head ? head.barrel() : null;
    }

    public int chipCount(int index) {
        if (index < 0 || index >= CHIP_COUNT) {
            return 0;
        }
        return Math.min(5, items.get(CHIP_START + index).getCount());
    }

    /** Clears inventory without firing sync so pickup/break never duplicates items via BaseContainerBlockEntity.preRemoveSideEffects. */
    public void clearForPickup() {
        items.clear();
    }

    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        // Items are preserved inside the dropped TurretMountItem via getDrops / pickup, never spilled separately.
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        if (!stack.isEmpty() && stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        if (slot == BARREL_SLOT) {
            overdriveStacks = 0;
        }
        setChanged();
        syncClient();
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = ContainerHelper.removeItem(items, slot, amount);
        if (!removed.isEmpty()) {
            setChanged();
            syncClient();
        }
        return removed;
    }

    public Map<String, Integer> chipMap() {
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < CHIP_COUNT; i++) {
            ItemStack stack = items.get(CHIP_START + i);
            if (!stack.isEmpty()) {
                map.put(Names.TURRET_CHIPS.get(i), Math.min(5, stack.getCount()));
            }
        }
        return map;
    }

    public TurretSettings settings() {
        return settings;
    }

    public void updateSettings(TurretSettings updated) {
        this.settings = updated;
        setChanged();
        syncClient();
    }

    public float targetYaw() {
        return targetYaw;
    }

    public float targetPitch() {
        return targetPitch;
    }

    public float renderYaw(float partialTick) {
        return TurretKinematics.lerpAngle(prevRenderYaw, renderYaw, partialTick);
    }

    public float renderPitch(float partialTick) {
        return prevRenderPitch + (renderPitch - prevRenderPitch) * partialTick;
    }

    public float recoil(float partialTick) {
        return prevRecoil + (recoil - prevRecoil) * partialTick;
    }

    public boolean hasLock() {
        return lockedTargetId >= 0;
    }

    public int lockedTargetId() {
        return lockedTargetId;
    }

    /** Swaps the installed barrel head and returns the previous one (or empty). */
    public ItemStack swapBarrel(ItemStack replacement) {
        ItemStack previous = items.get(BARREL_SLOT).copy();
        items.set(BARREL_SLOT, replacement.isEmpty() ? ItemStack.EMPTY : replacement.copyWithCount(1));
        overdriveStacks = 0;
        setChanged();
        syncClient();
        return previous;
    }

    public static boolean acceptsChip(int chipIndex, ItemStack stack) {
        if (chipIndex < 0 || chipIndex >= CHIP_COUNT) {
            return false;
        }
        String expected = Names.TURRET_CHIPS.get(chipIndex);
        return stack.getItem() instanceof UpgradeChipItem chip && chip.augment().equals(expected);
    }

    /** Serializes stored energy, barrel, chips, and settings onto an item stack for safe pickup/drop. */
    public ItemStack toItemStack() {
        ItemStack stack = new ItemStack(ModContent.TURRET_MOUNT);
        int stored = energy();
        if (stored > 0) {
            ModContent.ENERGY.set(stack, stored);
        }
        BarrelType b = barrel();
        if (b != null) {
            ModContent.BARREL.set(stack, b.id());
        }
        Map<String, Integer> chips = chipMap();
        if (!chips.isEmpty()) {
            ModContent.CHIPS.set(stack, chips);
        }
        if (!settings.equals(TurretSettings.DEFAULT)) {
            ModContent.SETTINGS.set(stack, settings);
        }
        return stack;
    }

    public void loadFromItemStack(ItemStack stack) {
        String barrelId = ModContent.BARREL.get(stack);
        BarrelType b = BarrelType.byId(barrelId);
        if (b != null && ModContent.items().containsKey(b.id())) {
            items.set(BARREL_SLOT, new ItemStack(ModContent.items().get(b.id())));
        }
        Map<String, Integer> chips = ModContent.CHIPS.get(stack);
        if (chips != null) {
            for (int i = 0; i < CHIP_COUNT; i++) {
                String name = Names.TURRET_CHIPS.get(i);
                int count = chips.getOrDefault(name, 0);
                if (count > 0) {
                    net.minecraft.world.item.Item chipItem = com.itmecasey.arcdriller.Augments.chip(name);
                    if (chipItem != null) {
                        items.set(CHIP_START + i, new ItemStack(chipItem, Math.min(new ItemStack(chipItem).getMaxStackSize(), count)));
                    }
                }
            }
        }
        TurretSettings savedSettings = ModContent.SETTINGS.get(stack);
        if (savedSettings != null) {
            settings = savedSettings;
        }
        int savedEnergy = ModContent.ENERGY.getOrDefault(stack, 0);
        if (savedEnergy > 0) {
            setEnergy(savedEnergy);
        }
        setChanged();
        syncClient();
    }

    private void syncClient() {
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public Vec3 pivotWorld() {
        Direction dir = facing();
        return Vec3.atCenterOf(worldPosition).add(dir.getStepX() * -0.05, dir.getStepY() * -0.05, dir.getStepZ() * -0.05);
    }

    public Vec3 muzzleWorld(BarrelType type) {
        Direction dir = facing();
        double[] forward = TurretKinematics.localDirToWorld(dir.getStepX(), dir.getStepY(), dir.getStepZ(), aimYaw, aimPitch);
        double len = type == BarrelType.RAILGUN ? 0.72 : 0.58;
        return pivotWorld().add(forward[0] * len, forward[1] * len, forward[2] * len);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, TurretMountBlockEntity turret) {
        turret.prevRenderYaw = turret.renderYaw;
        turret.prevRenderPitch = turret.renderPitch;
        turret.prevRecoil = turret.recoil;
        turret.recoil = Math.max(0.0F, turret.recoil - 0.06F);

        if (turret.lockedTargetId >= 0) {
            Entity target = level.getEntity(turret.lockedTargetId);
            if (target != null && target.isAlive()) {
                Direction dir = turret.facing();
                Vec3 delta = target.getBoundingBox().getCenter().subtract(turret.pivotWorld());
                TurretKinematics.Angles angles = TurretKinematics.worldToLocalAngles(
                        dir.getStepX(), dir.getStepY(), dir.getStepZ(), delta.x, delta.y, delta.z);
                turret.targetYaw = angles.yawDeg();
                turret.targetPitch = angles.pitchDeg();
            }
        }
        turret.renderYaw = TurretKinematics.lerpAngle(turret.renderYaw, turret.targetYaw, 0.24F);
        turret.renderPitch = turret.renderPitch + (turret.targetPitch - turret.renderPitch) * 0.24F;
        clientHook.accept(turret);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TurretMountBlockEntity turret) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        turret.pullWirelessPower(serverLevel);

        if (turret.overdriveDecay > 0) {
            turret.overdriveDecay--;
        } else if (turret.overdriveStacks > 0) {
            turret.overdriveStacks--;
            turret.overdriveDecay = 12;
        }
        if (turret.cooldown > 0) {
            turret.cooldown--;
        }
        if (turret.recoil > 0.0F) {
            turret.recoil = Math.max(0.0F, turret.recoil - 0.06F);
        }
        turret.tickMissiles(serverLevel);

        BarrelType type = turret.barrel();
        Map<String, Integer> chips = turret.chipMap();

        // Collector keeps vacuuming drops even after all targets are cleared
        if (turret.settings.enabled() && TurretUpgrades.hasCollector(chips) && (serverLevel.getGameTime() % 10L == 0L)) {
            double collectRange = type != null ? TurretUpgrades.range(type, chips) : 10.0;
            turret.collectNearbyItems(serverLevel, Math.min(10.0, collectRange * 0.6));
        }

        boolean powered = level.hasNeighborSignal(pos);
        if (type == null || !turret.settings.enabled() || !turret.settings.redstoneAllows(powered)) {
            if (turret.lockedTargetId >= 0) {
                turret.lockedTargetId = -1;
                turret.syncClient();
            }
            return;
        }

        double range = TurretUpgrades.range(type, chips);
        LivingEntity target = turret.findTarget(serverLevel, range);
        if (target == null) {
            if (turret.lockedTargetId >= 0) {
                turret.lockedTargetId = -1;
                turret.syncClient();
            }
            // Gentle idle scan sweep
            turret.scanTimer++;
            turret.targetYaw = TurretKinematics.wrapDegrees((float) (Math.sin(turret.scanTimer * 0.045) * 65.0));
            turret.targetPitch = 10.0F;
            turret.aimYaw = TurretKinematics.lerpAngle(turret.aimYaw, turret.targetYaw, 0.12F);
            turret.aimPitch = turret.aimPitch + (turret.targetPitch - turret.aimPitch) * 0.12F;
            if (turret.scanTimer % 6 == 0) {
                turret.syncClient();
            }
            return;
        }

        boolean newLock = turret.lockedTargetId != target.getId();
        turret.lockedTargetId = target.getId();
        Direction dir = turret.facing();
        Vec3 delta = target.getBoundingBox().getCenter().subtract(turret.pivotWorld());
        TurretKinematics.Angles angles = TurretKinematics.worldToLocalAngles(
                dir.getStepX(), dir.getStepY(), dir.getStepZ(), delta.x, delta.y, delta.z);
        turret.targetYaw = angles.yawDeg();
        turret.targetPitch = angles.pitchDeg();

        // Slew server aim toward target at a physical turn rate scaled by Speed chips
        float turnStep = 10.0F + TurretUpgrades.tier(chips, "speed") * 3.0F;
        float yawDiff = TurretKinematics.wrapDegrees(turret.targetYaw - turret.aimYaw);
        float pitchDiff = turret.targetPitch - turret.aimPitch;
        turret.aimYaw = TurretKinematics.wrapDegrees(turret.aimYaw + net.minecraft.util.Mth.clamp(yawDiff, -turnStep, turnStep));
        turret.aimPitch = turret.aimPitch + net.minecraft.util.Mth.clamp(pitchDiff, -turnStep, turnStep);
        boolean aimed = Math.abs(yawDiff) <= 14.0F && Math.abs(pitchDiff) <= 14.0F;

        if (newLock) {
            turret.playSound(serverLevel, ModContent.TURRET_LOCK, 0.22F, 1.15F);
            turret.syncClient();
        } else if (serverLevel.getGameTime() % 4L == 0L) {
            turret.syncClient();
        }

        int shotCost = TurretUpgrades.energyPerShot(type, chips);
        if (aimed && turret.cooldown <= 0 && turret.energy() >= shotCost) {
            turret.fireAt(serverLevel, type, target, chips, shotCost);
            turret.cooldown = TurretUpgrades.fireInterval(type, chips, turret.overdriveStacks);
            if (type == BarrelType.PULSE) {
                turret.overdriveStacks = Math.min(9, turret.overdriveStacks + 1);
                turret.overdriveDecay = 24;
            }
            turret.syncClient();
        }
    }

    private void pullWirelessPower(ServerLevel level) {
        if (energy() >= capacity()) {
            return;
        }
        if (wirelessTimer > 0) {
            wirelessTimer--;
        } else {
            wirelessTimer = WIRELESS_SCAN_INTERVAL;
            cachedCharger = findNearestCharger(level);
        }
        if (cachedCharger == null || !level.isLoaded(cachedCharger)) {
            return;
        }
        BlockEntity be = level.getBlockEntity(cachedCharger);
        if (!(be instanceof WirelessChargerBlockEntity charger)) {
            cachedCharger = null;
            return;
        }
        double distSq = cachedCharger.distSqr(worldPosition);
        double maxRange = charger.range();
        if (distSq > maxRange * maxRange || charger.energy() <= 0) {
            return;
        }
        int room = capacity() - energy();
        int offer = Math.min(Math.min(room, charger.rate()), WirelessRules.affordable(charger.energy(), 0));
        if (offer > 0) {
            int cost = WirelessRules.cost(offer, 0);
            if (charger.energy() >= cost) {
                charger.setEnergy(charger.energy() - cost);
                setEnergy(energy() + offer);
            }
        }
    }

    @Nullable
    private BlockPos findNearestCharger(ServerLevel level) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -WIRELESS_SEARCH_RADIUS; dx <= WIRELESS_SEARCH_RADIUS; dx += 2) {
            for (int dy = -8; dy <= 8; dy += 2) {
                for (int dz = -WIRELESS_SEARCH_RADIUS; dz <= WIRELESS_SEARCH_RADIUS; dz += 2) {
                    BlockPos p = worldPosition.offset(dx, dy, dz);
                    if (!level.isLoaded(p)) {
                        continue;
                    }
                    if (level.getBlockEntity(p) instanceof WirelessChargerBlockEntity) {
                        double d = p.distSqr(worldPosition);
                        if (d < bestDist) {
                            bestDist = d;
                            best = p;
                        }
                    }
                }
            }
        }
        return best;
    }

    private boolean isValidTarget(LivingEntity entity, Map<String, Integer> chips) {
        if (!entity.isAlive() || entity.isSpectator() || entity.isInvulnerable()) {
            return false;
        }
        // Always spare players, pets, villagers, golems, and named mobs by default
        if (entity instanceof Player || entity instanceof Villager || entity instanceof AbstractGolem) {
            return false;
        }
        if (entity instanceof TamableAnimal tame && tame.isTame()) {
            return false;
        }
        if (entity.hasCustomName()) {
            return false;
        }
        return switch (settings.filter()) {
            case HOSTILES -> entity instanceof Enemy;
            case RAIDERS_AND_BOSSES -> entity instanceof net.minecraft.world.entity.raid.Raider
                    || entity instanceof net.minecraft.world.entity.boss.wither.WitherBoss
                    || entity instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon
                    || entity instanceof net.minecraft.world.entity.monster.warden.Warden
                    || entity instanceof net.minecraft.world.entity.monster.ElderGuardian;
            case ALL_MOBS -> true;
        };
    }

    @Nullable
    private LivingEntity findTarget(ServerLevel level, double range) {
        Map<String, Integer> chips = chipMap();
        boolean smartTargeting = TurretUpgrades.hasTargeting(chips);
        Vec3 pivot = pivotWorld();
        AABB box = new AABB(pivot.x - range, pivot.y - range, pivot.z - range,
                pivot.x + range, pivot.y + range, pivot.z + range);
        double rangeSq = range * range;
        var candidates = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> isValidTarget(e, chips) && e.distanceToSqr(pivot) <= rangeSq);
        if (smartTargeting) {
            // Targeting chip prioritizes lowest-HP enemies to finish threats cleanly
            return candidates.stream()
                    .min(Comparator.comparingDouble(LivingEntity::getHealth)
                            .thenComparingDouble(e -> e.distanceToSqr(pivot)))
                    .orElse(null);
        }
        return candidates.stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(pivot)))
                .orElse(null);
    }

    private void fireAt(ServerLevel level, BarrelType type, LivingEntity target, Map<String, Integer> chips, int shotCost) {
        setEnergy(energy() - shotCost);
        recoil = type.recoilKick();
        int rgb = settings.color();
        float damage = TurretUpgrades.bonusDamage(type, chips);
        int stunTicks = TurretUpgrades.stunTicks(chips);
        Vec3 muzzle = muzzleWorld(type);

        switch (type) {
            case RAILGUN -> {
                ArcEffects.preset("railgun")
                        .color(rgb)
                        .from(Anchor.at(muzzle))
                        .to(Anchor.middle(target))
                        .life(10)
                        .silent()
                        .play(level);
                boolean wasAlive = target.isAlive();
                target.hurt(level.damageSources().magic(), damage);
                applyStun(target, stunTicks);
                grantLootingBonus(level, wasAlive, target, TurretUpgrades.lootingLevel(chips));
            }
            case TESLA -> {
                List<LivingEntity> chain = buildChain(level, target, type.chainHops(), chips);
                ArcEffects.Builder fx = ArcEffects.preset("chain")
                        .color(rgb)
                        .from(Anchor.at(muzzle));
                for (LivingEntity hop : chain) {
                    fx.to(Anchor.middle(hop));
                }
                fx.life(8).silent().play(level);
                float falloff = 1.0F;
                int looting = TurretUpgrades.lootingLevel(chips);
                for (LivingEntity hop : chain) {
                    boolean wasAlive = hop.isAlive();
                    hop.hurt(level.damageSources().magic(), damage * falloff);
                    applyStun(hop, stunTicks);
                    grantLootingBonus(level, wasAlive, hop, looting);
                    falloff *= 0.80F;
                }
            }
            case PULSE -> {
                ArcEffects.preset("pulse")
                        .color(rgb)
                        .from(Anchor.at(muzzle))
                        .to(Anchor.middle(target))
                        .life(28)
                        .silent()
                        .play(level);
                boolean wasAlive = target.isAlive();
                target.hurt(level.damageSources().magic(), damage);
                applyStun(target, stunTicks);
                grantLootingBonus(level, wasAlive, target, TurretUpgrades.lootingLevel(chips));
            }
            case CRYO -> {
                ArcEffects.preset("water")
                        .color(rgb)
                        .from(Anchor.at(muzzle))
                        .to(Anchor.middle(target))
                        .life(8)
                        .silent()
                        .play(level);
                boolean wasAlive = target.isAlive();
                target.hurt(level.damageSources().freeze(), damage);
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, type.slowTicks(), 2));
                target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze() + 40, target.getTicksFrozen() + 60));
                applyStun(target, stunTicks);
                grantLootingBonus(level, wasAlive, target, TurretUpgrades.lootingLevel(chips));
            }
            case MISSILE -> {
                // Launch a real seeking energy missile upward that curves smoothly onto its target
                Vec3 launchVel = new Vec3(
                        (level.getRandom().nextDouble() - 0.5) * 0.18,
                        0.42,
                        (level.getRandom().nextDouble() - 0.5) * 0.18);
                activeMissiles.add(new HomingMissile(muzzle, launchVel, target.getId(), rgb,
                        damage, stunTicks, TurretUpgrades.lootingLevel(chips)));
                ArcEffects.preset("burst")
                        .color(rgb)
                        .radius(0.9F)
                        .from(Anchor.at(muzzle))
                        .life(8)
                        .silent()
                        .play(level);
            }
            case FLAMETHROWER -> {
                Vec3 dirVec = target.getBoundingBox().getCenter().subtract(muzzle).normalize();
                double jetLen = Math.min(TurretUpgrades.range(type, chips), muzzle.distanceTo(target.getBoundingBox().getCenter()) + 2.0);
                Vec3 tip = muzzle.add(dirVec.scale(jetLen));
                ArcEffects.preset("flamethrower")
                        .color(rgb)
                        .from(Anchor.at(muzzle))
                        .to(Anchor.at(tip))
                        .life(10)
                        .silent()
                        .play(level);
                // Ignite EVERY living entity in the flame cone — INCLUDING players!
                AABB coneBox = new AABB(muzzle, tip).inflate(1.6);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, coneBox)) {
                    if (!victim.isAlive() || victim.isSpectator()) {
                        continue;
                    }
                    Vec3 to = victim.getBoundingBox().getCenter().subtract(muzzle);
                    double proj = to.dot(dirVec);
                    if (proj < -0.5 || proj > jetLen + 1.2) {
                        continue;
                    }
                    Vec3 closest = muzzle.add(dirVec.scale(Math.max(0.0, proj)));
                    if (closest.distanceToSqr(victim.getBoundingBox().getCenter()) <= 3.2) {
                        victim.setSecondsOnFire(6);
                        boolean wasAlive = victim.isAlive();
                        if (!(victim instanceof Player) || victim.distanceToSqr(closest) <= 2.4) {
                            victim.hurt(level.damageSources().onFire(), damage);
                        }
                        if (isValidTarget(victim, chips)) {
                            applyStun(victim, stunTicks);
                            grantLootingBonus(level, wasAlive, victim, TurretUpgrades.lootingLevel(chips));
                        }
                    }
                }
                // Ignite any flammable blocks along the stream
                int steps = (int) Math.ceil(jetLen);
                for (int s = 1; s <= steps; s++) {
                    BlockPos p = BlockPos.containing(muzzle.add(dirVec.scale(s)));
                    if (level.isEmptyBlock(p)) {
                        for (Direction d : Direction.values()) {
                            BlockPos neighbor = p.relative(d);
                            if (isFlammableBlock(level.getBlockState(neighbor))) {
                                level.setBlock(p, net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState(), 3);
                                break;
                            }
                        }
                    }
                }
            }
        }
        playSound(level, ModContent.soundFor(type), 0.38F, 0.94F + level.getRandom().nextFloat() * 0.12F);
    }

    private void tickMissiles(ServerLevel level) {
        if (activeMissiles.isEmpty()) {
            return;
        }
        var it = activeMissiles.iterator();
        while (it.hasNext()) {
            HomingMissile m = it.next();
            m.life--;
            Entity ent = level.getEntity(m.targetId);
            Vec3 prev = m.pos;
            if (ent instanceof LivingEntity target && target.isAlive()) {
                Vec3 desired = target.getBoundingBox().getCenter().subtract(m.pos).normalize().scale(0.85);
                m.vel = m.vel.lerp(desired, 0.22);
            }
            m.pos = m.pos.add(m.vel);
            ArcEffects.preset("trail")
                    .color(m.color)
                    .width(1.3F)
                    .from(Anchor.at(prev))
                    .to(Anchor.at(m.pos))
                    .life(8)
                    .silent()
                    .play(level);

            boolean hit = false;
            if (ent instanceof LivingEntity target && target.isAlive()
                    && target.getBoundingBox().inflate(0.9).contains(m.pos)) {
                hit = true;
            }
            if (hit || m.life <= 0) {
                ArcEffects.preset("shockwave")
                        .color(m.color)
                        .radius(2.6F)
                        .from(Anchor.at(m.pos))
                        .life(14)
                        .silent()
                        .play(level);
                AABB blast = new AABB(m.pos.x - 3.0, m.pos.y - 3.0, m.pos.z - 3.0,
                        m.pos.x + 3.0, m.pos.y + 3.0, m.pos.z + 3.0);
                Map<String, Integer> chips = chipMap();
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, blast, e -> isValidTarget(e, chips))) {
                    boolean wasAlive = victim.isAlive();
                    victim.hurt(level.damageSources().magic(), m.damage);
                    applyStun(victim, m.stunTicks);
                    grantLootingBonus(level, wasAlive, victim, m.looting);
                }
                it.remove();
            }
        }
    }

    private static boolean isFlammableBlock(BlockState state) {
        return state.is(net.minecraft.tags.BlockTags.LOGS)
                || state.is(net.minecraft.tags.BlockTags.PLANKS)
                || state.is(net.minecraft.tags.BlockTags.WOOL)
                || state.is(net.minecraft.tags.BlockTags.LEAVES)
                || state.is(net.minecraft.tags.BlockTags.WOODEN_FENCES)
                || state.is(net.minecraft.tags.BlockTags.WOODEN_SLABS)
                || state.is(net.minecraft.tags.BlockTags.WOODEN_STAIRS);
    }

    private void grantLootingBonus(ServerLevel level, boolean wasAlive, LivingEntity target, int lootingLevel) {
        if (!wasAlive || target.isAlive() || lootingLevel <= 0) {
            return;
        }
        // Extra bonus roll of common mob loot / XP orbs scaled by Looting chip tier
        if (level.getRandom().nextFloat() < Math.min(0.85F, 0.22F * lootingLevel)) {
            int bonusXp = 1 + level.getRandom().nextInt(1 + lootingLevel);
            net.minecraft.world.entity.ExperienceOrb.award(level, target.position(), bonusXp);
        }
    }

    private List<LivingEntity> buildChain(ServerLevel level, LivingEntity first, int maxHops, Map<String, Integer> chips) {
        List<LivingEntity> chain = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        chain.add(first);
        seen.add(first.getId());
        LivingEntity current = first;
        for (int i = 0; i < maxHops; i++) {
            final LivingEntity from = current;
            AABB near = from.getBoundingBox().inflate(5.0);
            LivingEntity next = level.getEntitiesOfClass(LivingEntity.class, near,
                            e -> !seen.contains(e.getId()) && isValidTarget(e, chips))
                    .stream()
                    .min(Comparator.comparingDouble(e -> e.distanceToSqr(from)))
                    .orElse(null);
            if (next == null) {
                break;
            }
            chain.add(next);
            seen.add(next.getId());
            current = next;
        }
        return chain;
    }

    private void applyStun(LivingEntity target, int stunTicks) {
        if (stunTicks > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, stunTicks, 4));
        }
    }

    private void collectNearbyItems(ServerLevel level, double radius) {
        AABB box = new AABB(worldPosition).inflate(radius);
        Vec3 dest = Vec3.atCenterOf(worldPosition);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box)) {
            if (!item.isAlive()) {
                continue;
            }
            item.teleportTo(dest.x, dest.y + 0.35, dest.z);
        }
    }

    private void playSound(ServerLevel level, net.minecraft.sounds.SoundEvent event, float volume, float pitch) {
        float muffler = (float) TurretUpgrades.volumeMultiplier(chipMap());
        float scaled = volume * (settings.volume() / 100.0F) * muffler;
        if (scaled > 0.01F) {
            level.playSound(null, worldPosition, event, SoundSource.BLOCKS, scaled, pitch);
        }
    }

    @Override
    protected Component getDefaultName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new TurretMenu(id, inventory, this, data);
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public boolean stillValid(Player player) {
        return net.minecraft.world.Container.stillValidBlockEntity(this, player);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack s : items) {
            if (!s.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void clearContent() {
        items.clear();
    }

    @Override
    public int getContainerSize() {
        return SLOTS;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return NO_SLOTS;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == BARREL_SLOT) {
            return stack.getItem() instanceof BarrelHeadItem;
        }
        return acceptsChip(slot - CHIP_START, stack);
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.merge(saveWithoutMetadata());
        tag.putFloat("ty", aimYaw);
        tag.putFloat("tp", aimPitch);
        tag.putInt("target_id", lockedTargetId);
        tag.putFloat("rec", recoil);
        return tag;
    }

    @Override
    @Nullable
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag out) {
        super.saveAdditional(out);
        ContainerHelper.saveAllItems(out, items);
        out.putInt("energy", battery().amount());
        out.putBoolean("enabled", settings.enabled());
        out.putInt("redstone", settings.redstoneMode());
        out.putInt("color", settings.color());
        out.putInt("volume", settings.volume());
        out.putString("filter", settings.filter().name());
        out.putFloat("ty", targetYaw);
        out.putFloat("tp", targetPitch);
        out.putInt("target_id", lockedTargetId);
        out.putFloat("rec", recoil);
    }

    @Override
    public void load(CompoundTag input) {
        super.load(input);
        items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
        battery = new BarelyCoreBattery(capacity(), TurretUpgrades.MAX_INPUT, 0, this::setChanged);
        battery.set(input.getInt("energy"));
        boolean enabled = !input.contains("enabled") || input.getBoolean("enabled");
        int redstone = input.contains("redstone") ? input.getInt("redstone") : TurretSettings.REDSTONE_IGNORED;
        int color = input.contains("color") ? input.getInt("color") : TurretSettings.DEFAULT_COLOR;
        int volume = input.contains("volume") ? input.getInt("volume") : 70;
        String filterName = input.contains("filter") ? input.getString("filter") : TurretSettings.TargetFilter.HOSTILES.name();
        TurretSettings.TargetFilter filter;
        try {
            filter = TurretSettings.TargetFilter.valueOf(filterName);
        } catch (IllegalArgumentException e) {
            filter = TurretSettings.TargetFilter.HOSTILES;
        }
        settings = new TurretSettings(enabled, redstone, color, volume, filter);
        targetYaw = input.getFloat("ty");
        targetPitch = input.getFloat("tp");
        aimYaw = targetYaw;
        aimPitch = targetPitch;
        lockedTargetId = input.contains("target_id") ? input.getInt("target_id") : -1;
        recoil = input.getFloat("rec");
    }
}
