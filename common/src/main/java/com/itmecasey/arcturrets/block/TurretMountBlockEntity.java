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
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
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
        battery().set(Math.clamp(value, 0, capacity()));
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

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        // Items are preserved inside the dropped TurretMountItem via getDrops / pickup, never spilled separately.
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        super.setItem(slot, stack);
        if (slot == BARREL_SLOT) {
            overdriveStacks = 0;
        }
        syncClient();
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = super.removeItem(slot, amount);
        if (!removed.isEmpty()) {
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
            stack.set(ModContent.ENERGY, stored);
        }
        BarrelType b = barrel();
        if (b != null) {
            stack.set(ModContent.BARREL, b.id());
        }
        Map<String, Integer> chips = chipMap();
        if (!chips.isEmpty()) {
            stack.set(ModContent.CHIPS, chips);
        }
        if (!settings.equals(TurretSettings.DEFAULT)) {
            stack.set(ModContent.SETTINGS, settings);
        }
        return stack;
    }

    public void loadFromItemStack(ItemStack stack) {
        String barrelId = stack.get(ModContent.BARREL);
        BarrelType b = BarrelType.byId(barrelId);
        if (b != null && ModContent.items().containsKey(b.id())) {
            items.set(BARREL_SLOT, new ItemStack(ModContent.items().get(b.id())));
        }
        Map<String, Integer> chips = stack.get(ModContent.CHIPS);
        if (chips != null) {
            for (int i = 0; i < CHIP_COUNT; i++) {
                String name = Names.TURRET_CHIPS.get(i);
                int count = chips.getOrDefault(name, 0);
                if (count > 0) {
                    net.minecraft.world.item.Item chipItem = com.itmecasey.arcdriller.Augments.chip(name);
                    if (chipItem != null) {
                        items.set(CHIP_START + i, new ItemStack(chipItem, Math.min(chipItem.getDefaultMaxStackSize(), count)));
                    }
                }
            }
        }
        TurretSettings savedSettings = stack.get(ModContent.SETTINGS);
        if (savedSettings != null) {
            settings = savedSettings;
        }
        int savedEnergy = stack.getOrDefault(ModContent.ENERGY, 0);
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
        double[] forward = TurretKinematics.localDirToWorld(dir.getStepX(), dir.getStepY(), dir.getStepZ(), targetYaw, targetPitch);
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
            if (turret.scanTimer % 6 == 0) {
                turret.targetYaw = TurretKinematics.wrapDegrees((float) (Math.sin(turret.scanTimer * 0.045) * 65.0));
                turret.targetPitch = 10.0F;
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

        if (newLock) {
            turret.playSound(serverLevel, ModContent.TURRET_LOCK, 0.35F, 1.15F);
            turret.syncClient();
        }

        int shotCost = TurretUpgrades.energyPerShot(type, chips);
        if (turret.cooldown <= 0 && turret.energy() >= shotCost) {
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
                target.hurtServer(level, level.damageSources().magic(), damage);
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
                    hop.hurtServer(level, level.damageSources().magic(), damage * falloff);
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
                        .life(5)
                        .silent()
                        .play(level);
                boolean wasAlive = target.isAlive();
                target.hurtServer(level, level.damageSources().magic(), damage);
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
                target.hurtServer(level, level.damageSources().freeze(), damage);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, type.slowTicks(), 2));
                target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze() + 40, target.getTicksFrozen() + 60));
                applyStun(target, stunTicks);
                grantLootingBonus(level, wasAlive, target, TurretUpgrades.lootingLevel(chips));
            }
        }
        playSound(level, ModContent.soundFor(type), 0.75F, 0.95F + level.getRandom().nextFloat() * 0.1F);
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
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, stunTicks, 4));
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
        float scaled = volume * (settings.volume() / 100.0F);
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
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> replacement) {
        items = replacement;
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
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveWithoutMetadata(registries).forEach(tag::put);
        tag.putFloat("ty", targetYaw);
        tag.putFloat("tp", targetPitch);
        tag.putInt("lock", lockedTargetId);
        tag.putFloat("rec", recoil);
        return tag;
    }

    @Override
    @Nullable
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        ContainerHelper.saveAllItems(out, items);
        battery().save(out, "energy");
        out.putBoolean("enabled", settings.enabled());
        out.putInt("redstone", settings.redstoneMode());
        out.putInt("color", settings.color());
        out.putInt("volume", settings.volume());
        out.putString("filter", settings.filter().name());
        out.putFloat("ty", targetYaw);
        out.putFloat("tp", targetPitch);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
        battery = new BarelyCoreBattery(capacity(), TurretUpgrades.MAX_INPUT, 0, this::setChanged);
        battery.load(input, "energy");
        boolean enabled = input.getBooleanOr("enabled", true);
        int redstone = input.getIntOr("redstone", TurretSettings.REDSTONE_IGNORED);
        int color = input.getIntOr("color", TurretSettings.DEFAULT_COLOR);
        int volume = input.getIntOr("volume", 70);
        String filterName = input.getStringOr("filter", TurretSettings.TargetFilter.HOSTILES.name());
        TurretSettings.TargetFilter filter;
        try {
            filter = TurretSettings.TargetFilter.valueOf(filterName);
        } catch (IllegalArgumentException e) {
            filter = TurretSettings.TargetFilter.HOSTILES;
        }
        settings = new TurretSettings(enabled, redstone, color, volume, filter);
        targetYaw = input.getFloatOr("ty", 0.0F);
        targetPitch = input.getFloatOr("tp", 0.0F);
        lockedTargetId = input.getIntOr("lock", -1);
        recoil = input.getFloatOr("rec", 0.0F);
    }
}
