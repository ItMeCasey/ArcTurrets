package com.itmecasey.arcturrets.block;

import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.api.ArcEffects;
import com.itmecasey.arcturrets.ModContent;
import com.itmecasey.arcturrets.TurretKinematics;
import com.itmecasey.barelycore.api.storage.BarelyCoreBattery;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Huge 3x3-scale autonomous or player-piloted dreadnought Siege Cannon with massive range and heavy beam blast. */
public class SiegeCannonBlockEntity extends BlockEntity {
    public static final int CAPACITY = 5_000_000;
    public static final int SHOT_COST = 45_000;
    public static final double RANGE = 56.0;
    public static final float DAMAGE = 32.0F;
    public static final int COOLDOWN_TICKS = 48;

    private BarelyCoreBattery battery = new BarelyCoreBattery(CAPACITY, 250_000, 0, this::setChanged);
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
    private int cooldown;
    private int scanTimer;
    private int targetEntityId = -1;
    private int color = 0x35D6F0;
    @Nullable
    private Entity seatEntity;

    private int mufflerLevel;

    public SiegeCannonBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.SIEGE_ENTITY, pos, state);
    }

    public BarelyCoreBattery battery() {
        return battery;
    }

    public int energy() {
        return battery.amount();
    }

    public void setEnergy(int value) {
        battery.set(Math.clamp(value, 0, CAPACITY));
    }

    public int color() {
        return color;
    }

    public void setColor(int rgb) {
        this.color = rgb & 0xFFFFFF;
        setChanged();
        syncClient();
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

    public Vec3 pivotWorld() {
        return new Vec3(worldPosition.getX() + 0.5, worldPosition.getY() + 1.45, worldPosition.getZ() + 0.5);
    }

    public Vec3 muzzleWorld() {
        double[] dir = TurretKinematics.localDirToWorld(0, 1, 0, aimYaw, aimPitch);
        return pivotWorld().add(dir[0] * 2.25, dir[1] * 2.25, dir[2] * 2.25);
    }

    public void mountPlayer(Player player) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (seatEntity == null || !seatEntity.isAlive()) {
            EntityType<?> standType = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                    .getValue(net.minecraft.resources.Identifier.withDefaultNamespace("armor_stand"));
            Entity created = standType.create(serverLevel, EntitySpawnReason.COMMAND);
            if (created instanceof ArmorStand stand) {
                stand.setInvisible(true);
                stand.setNoGravity(true);
                stand.setPos(worldPosition.getX() + 0.5, worldPosition.getY() - 0.84, worldPosition.getZ() + 0.5);
                serverLevel.addFreshEntity(stand);
                seatEntity = stand;
            }
        } else {
            seatEntity.setPos(worldPosition.getX() + 0.5, worldPosition.getY() - 0.84, worldPosition.getZ() + 0.5);
        }
        if (seatEntity != null) {
            player.startRiding(seatEntity, true, true);
            player.sendSystemMessage(Component.literal("§b[Siege Cannon]§r Gunner seat engaged — Left-click to fire, Shift to exit."));
        }
    }

    /** Manual left-click trigger fired by the seated pilot. */
    public void fireManual(Player pilot) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (seatEntity == null || !seatEntity.isAlive() || seatEntity.getPassengers().isEmpty()
                || seatEntity.getPassengers().getFirst() != pilot) {
            return;
        }
        if (cooldown > 0 || energy() < SHOT_COST) {
            return;
        }
        aimYaw = TurretKinematics.wrapDegrees(-pilot.getYRot());
        aimPitch = Math.clamp(-pilot.getXRot(), -15.0F, 65.0F);
        targetYaw = aimYaw;
        targetPitch = aimPitch;
        Vec3 origin = pilot.getEyePosition();
        Vec3 look = pilot.getLookAngle();
        LivingEntity hit = findAlongRay(serverLevel, origin, look);
        Vec3 impact = hit != null ? hit.getBoundingBox().getCenter() : origin.add(look.scale(RANGE));
        fireBeam(serverLevel, impact, hit);
        cooldown = 22;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (seatEntity != null && seatEntity.isAlive()) {
            seatEntity.discard();
            seatEntity = null;
        }
    }

    /** Called by the server payload handler to locate the Siege Cannon the player is currently riding. */
    @Nullable
    public static SiegeCannonBlockEntity riddenBy(Player player) {
        Entity vehicle = player.getVehicle();
        if (vehicle == null || !(player.level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        BlockPos base = BlockPos.containing(vehicle.position());
        for (int dy = 0; dy <= 3; dy++) {
            BlockPos pos = base.above(dy);
            if (serverLevel.getBlockEntity(pos) instanceof SiegeCannonBlockEntity cannon) {
                if (cannon.seatEntity == vehicle || (cannon.seatEntity == null && vehicle instanceof ArmorStand)) {
                    cannon.seatEntity = vehicle;
                    return cannon;
                }
            }
        }
        return null;
    }

    /** Installs a Muffler upgrade chip directly via sneak-right-click on the Siege Cannon. */
    public boolean installMuffler(Player player) {
        if (mufflerLevel >= 5) {
            return false;
        }
        mufflerLevel++;
        setChanged();
        player.sendSystemMessage(Component.literal("§b[Siege Cannon]§r Muffler Chip installed (" + mufflerLevel + "/5)."));
        return true;
    }

    public int mufflerLevel() {
        return mufflerLevel;
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, SiegeCannonBlockEntity cannon) {
        cannon.prevRenderYaw = cannon.renderYaw;
        cannon.prevRenderPitch = cannon.renderPitch;
        cannon.prevRecoil = cannon.recoil;
        cannon.recoil = Math.max(0.0F, cannon.recoil - 0.045F);
        cannon.renderYaw = TurretKinematics.lerpAngle(cannon.renderYaw, cannon.targetYaw, 0.22F);
        cannon.renderPitch = cannon.renderPitch + (cannon.targetPitch - cannon.renderPitch) * 0.22F;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SiegeCannonBlockEntity cannon) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (cannon.cooldown > 0) {
            cannon.cooldown--;
        }
        if (cannon.recoil > 0.0F) {
            cannon.recoil = Math.max(0.0F, cannon.recoil - 0.045F);
        }

        // Player-piloted mode when someone is seated in the gunner seat
        if (cannon.seatEntity != null && cannon.seatEntity.isAlive() && !cannon.seatEntity.getPassengers().isEmpty()) {
            Entity passenger = cannon.seatEntity.getPassengers().getFirst();
            if (passenger instanceof Player pilot) {
                cannon.targetYaw = TurretKinematics.wrapDegrees(-pilot.getYRot());
                cannon.targetPitch = Math.clamp(-pilot.getXRot(), -15.0F, 65.0F);
                cannon.aimYaw = TurretKinematics.lerpAngle(cannon.aimYaw, cannon.targetYaw, 0.35F);
                cannon.aimPitch = cannon.aimPitch + (cannon.targetPitch - cannon.aimPitch) * 0.35F;
                if (serverLevel.getGameTime() % 2L == 0L) {
                    cannon.syncClient();
                }
                // Manual-only firing while piloted: never auto-fire on its own
                return;
            }
        } else if (cannon.seatEntity != null && cannon.seatEntity.isAlive() && cannon.seatEntity.getPassengers().isEmpty()) {
            cannon.seatEntity.discard();
            cannon.seatEntity = null;
        }

        // Autonomous dreadnought defense mode
        LivingEntity target = cannon.findTarget(serverLevel);
        if (target == null) {
            cannon.targetEntityId = -1;
            cannon.scanTimer++;
            cannon.targetYaw = TurretKinematics.wrapDegrees((float) (Math.sin(cannon.scanTimer * 0.025) * 85.0));
            cannon.targetPitch = 14.0F;
            cannon.aimYaw = TurretKinematics.lerpAngle(cannon.aimYaw, cannon.targetYaw, 0.08F);
            cannon.aimPitch = cannon.aimPitch + (cannon.targetPitch - cannon.aimPitch) * 0.08F;
            if (cannon.scanTimer % 6 == 0) {
                cannon.syncClient();
            }
            return;
        }

        cannon.targetEntityId = target.getId();
        Vec3 delta = target.getBoundingBox().getCenter().subtract(cannon.pivotWorld());
        TurretKinematics.Angles angles = TurretKinematics.worldToLocalAngles(0, 1, 0, delta.x, delta.y, delta.z);
        cannon.targetYaw = angles.yawDeg();
        cannon.targetPitch = angles.pitchDeg();

        float turnStep = 7.5F;
        float yawDiff = TurretKinematics.wrapDegrees(cannon.targetYaw - cannon.aimYaw);
        float pitchDiff = cannon.targetPitch - cannon.aimPitch;
        cannon.aimYaw = TurretKinematics.wrapDegrees(cannon.aimYaw + Math.clamp(yawDiff, -turnStep, turnStep));
        cannon.aimPitch = cannon.aimPitch + Math.clamp(pitchDiff, -turnStep, turnStep);
        boolean aimed = Math.abs(yawDiff) <= 10.0F && Math.abs(pitchDiff) <= 10.0F;

        if (serverLevel.getGameTime() % 3L == 0L) {
            cannon.syncClient();
        }
        if (aimed && cannon.cooldown <= 0 && cannon.energy() >= SHOT_COST) {
            cannon.fireBeam(serverLevel, target.getBoundingBox().getCenter(), target);
            cannon.cooldown = COOLDOWN_TICKS;
        }
    }

    private void fireBeam(ServerLevel level, Vec3 impact, @Nullable LivingEntity primary) {
        setEnergy(energy() - SHOT_COST);
        recoil = 0.95F;
        Vec3 muzzle = muzzleWorld();

        // Colossal 2-block-wide dreadnought beam: roaring plasma sheath + railgun rings + lightning + white-hot core + light flash
        ArcEffects.beam("straight", "plasma")
                .color(color)
                .width(12.0F)
                .light(16)
                .from(Anchor.at(muzzle))
                .to(Anchor.at(impact))
                .life(24)
                .silent()
                .play(level);
        ArcEffects.preset("railgun")
                .color(color)
                .width(10.0F)
                .from(Anchor.at(muzzle))
                .to(Anchor.at(impact))
                .life(28)
                .silent()
                .play(level);
        ArcEffects.beam("straight", "laser")
                .color(0xFFFFFF)
                .width(14.0F)
                .from(Anchor.at(muzzle))
                .to(Anchor.at(impact))
                .life(18)
                .silent()
                .play(level);
        ArcEffects.preset("lightning")
                .color(color)
                .width(3.0F)
                .from(Anchor.at(muzzle))
                .to(Anchor.at(impact))
                .life(16)
                .silent()
                .play(level);
        ArcEffects.preset("shockwave")
                .color(color)
                .radius(8.0F)
                .from(Anchor.at(impact))
                .life(26)
                .silent()
                .play(level);
        ArcEffects.preset("burst")
                .color(0xFFFFFF)
                .radius(4.5F)
                .from(Anchor.at(impact))
                .life(18)
                .silent()
                .play(level);
        ArcEffects.preset("burst")
                .color(color)
                .radius(2.8F)
                .from(Anchor.at(muzzle))
                .life(12)
                .silent()
                .play(level);

        if (primary != null) {
            primary.hurtServer(level, level.damageSources().magic(), DAMAGE);
        }
        // Splash damage around beam impact (never damages blocks!)
        AABB splash = new AABB(impact.x - 4.0, impact.y - 4.0, impact.z - 4.0,
                impact.x + 4.0, impact.y + 4.0, impact.z + 4.0);
        for (LivingEntity nearby : level.getEntitiesOfClass(LivingEntity.class, splash, this::isValidTarget)) {
            if (nearby != primary) {
                nearby.hurtServer(level, level.damageSources().magic(), DAMAGE * 0.55F);
            }
        }
        float muffler = (float) com.itmecasey.arcturrets.TurretUpgrades.volumeMultiplier(java.util.Map.of("muffler", mufflerLevel));
        if (muffler > 0.01F) {
            level.playSound(null, worldPosition, ModContent.TURRET_SIEGE, SoundSource.MASTER,
                    4.0F * muffler, 0.90F + level.getRandom().nextFloat() * 0.10F);
        }
        syncClient();
    }

    @Nullable
    private LivingEntity findAlongRay(ServerLevel level, Vec3 origin, Vec3 look) {
        AABB box = new AABB(origin.x - RANGE, origin.y - RANGE, origin.z - RANGE,
                origin.x + RANGE, origin.y + RANGE, origin.z + RANGE);
        return level.getEntitiesOfClass(LivingEntity.class, box, e -> {
            if (!isValidTarget(e)) {
                return false;
            }
            Vec3 to = e.getBoundingBox().getCenter().subtract(origin);
            double proj = to.dot(look);
            if (proj <= 2.0 || proj > RANGE) {
                return false;
            }
            Vec3 closest = origin.add(look.scale(proj));
            return closest.distanceToSqr(e.getBoundingBox().getCenter()) < 4.5;
        }).stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(origin))).orElse(null);
    }

    private boolean isValidTarget(LivingEntity entity) {
        if (!entity.isAlive() || entity.isSpectator() || entity.isInvulnerable()) {
            return false;
        }
        if (entity instanceof Player || entity instanceof Villager || entity instanceof AbstractGolem) {
            return false;
        }
        if (entity instanceof TamableAnimal tame && tame.isTame()) {
            return false;
        }
        if (entity.hasCustomName()) {
            return false;
        }
        return entity instanceof Enemy;
    }

    @Nullable
    private LivingEntity findTarget(ServerLevel level) {
        Vec3 pivot = pivotWorld();
        AABB box = new AABB(pivot.x - RANGE, pivot.y - RANGE, pivot.z - RANGE,
                pivot.x + RANGE, pivot.y + RANGE, pivot.z + RANGE);
        double rangeSq = RANGE * RANGE;
        return level.getEntitiesOfClass(LivingEntity.class, box, e -> isValidTarget(e) && e.distanceToSqr(pivot) <= rangeSq)
                .stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(pivot)))
                .orElse(null);
    }

    private void syncClient() {
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putFloat("ty", aimYaw);
        tag.putFloat("tp", aimPitch);
        tag.putFloat("rec", recoil);
        tag.putInt("col", color);
        tag.putInt("target_id", targetEntityId);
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
        battery.save(out, "energy");
        out.putInt("col", color);
        out.putInt("muffler", mufflerLevel);
        out.putFloat("ty", aimYaw);
        out.putFloat("tp", aimPitch);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        battery = new BarelyCoreBattery(CAPACITY, 250_000, 0, this::setChanged);
        battery.load(input, "energy");
        color = input.getIntOr("col", 0x35D6F0);
        mufflerLevel = Math.clamp(input.getIntOr("muffler", 0), 0, 5);
        targetYaw = input.getFloatOr("ty", 0.0F);
        targetPitch = input.getFloatOr("tp", 0.0F);
        aimYaw = targetYaw;
        aimPitch = targetPitch;
        recoil = input.getFloatOr("rec", 0.0F);
        targetEntityId = input.getIntOr("target_id", -1);
    }
}
