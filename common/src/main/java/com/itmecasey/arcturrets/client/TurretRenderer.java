package com.itmecasey.arcturrets.client;

import com.itmecasey.arcdriller.Augments;
import com.itmecasey.arcturrets.BarrelType;
import com.itmecasey.arcturrets.ModContent;
import com.itmecasey.arcturrets.Names;
import com.itmecasey.arcturrets.VersionCompat;
import com.itmecasey.arcturrets.block.TurretMountBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Renders the articulated rotating yaw yoke, pitching barrel head with recoil kick,
 * and visible 3D attachment chips mounted to the turret chassis with zero per-frame allocations.
 */
public final class TurretRenderer implements BlockEntityRenderer<TurretMountBlockEntity, TurretRenderer.State> {
    private static final int CHIP_SLOTS = Names.TURRET_CHIPS.size();
    private ItemStack cachedServo = ItemStack.EMPTY;
    private final Map<BarrelType, ItemStack> cachedBarrels = new EnumMap<>(BarrelType.class);
    private final ItemStack[] cachedChips = new ItemStack[CHIP_SLOTS];

    public static final class State extends BlockEntityRenderState {
        Direction facing = Direction.UP;
        float yaw;
        float pitch;
        float recoil;
        boolean hasBarrel;
        boolean locked;
        int chipCount;
        final ItemStackRenderState yoke = new ItemStackRenderState();
        final ItemStackRenderState barrel = new ItemStackRenderState();
        final ItemStackRenderState[] attachments = new ItemStackRenderState[CHIP_SLOTS];

        State() {
            for (int i = 0; i < CHIP_SLOTS; i++) {
                attachments[i] = new ItemStackRenderState();
            }
        }
    }

    private ItemStack servoStack() {
        if (cachedServo.isEmpty()) {
            Item servoItem = ModContent.items().get("tracking_servo");
            if (servoItem != null) {
                cachedServo = new ItemStack(servoItem);
            }
        }
        return cachedServo;
    }

    private ItemStack barrelStack(BarrelType type) {
        ItemStack stack = cachedBarrels.get(type);
        if (stack == null) {
            Item item = ModContent.items().get(type.id());
            stack = item != null ? new ItemStack(item) : ItemStack.EMPTY;
            cachedBarrels.put(type, stack);
        }
        return stack;
    }

    private ItemStack chipStack(int index) {
        ItemStack stack = cachedChips[index];
        if (stack == null) {
            Item item = Augments.chip(Names.TURRET_CHIPS.get(index));
            stack = item != null ? new ItemStack(item) : ItemStack.EMPTY;
            cachedChips[index] = stack;
        }
        return stack;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TurretMountBlockEntity turret, State state, float partialTicks,
                                   Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(turret, state, breakProgress);
        state.facing = turret.facing();
        state.yaw = turret.renderYaw(partialTicks);
        state.pitch = turret.renderPitch(partialTicks);
        state.recoil = turret.recoil(partialTicks);
        state.locked = turret.hasLock();

        var resolver = Minecraft.getInstance().getItemModelResolver();
        state.yoke.clear();
        state.barrel.clear();
        state.chipCount = 0;

        ItemStack servo = servoStack();
        if (!servo.isEmpty()) {
            resolver.updateForTopItem(state.yoke, servo, ItemDisplayContext.NONE, turret.getLevel(), null, 0);
        }

        BarrelType barrelType = turret.barrel();
        state.hasBarrel = barrelType != null;
        if (barrelType != null) {
            ItemStack barrel = barrelStack(barrelType);
            if (!barrel.isEmpty()) {
                resolver.updateForTopItem(state.barrel, barrel, ItemDisplayContext.NONE, turret.getLevel(), null, 0);
            }
        }

        // Zero-allocation chip attachment lookup using turret.chipCount(i)
        for (int i = 0; i < CHIP_SLOTS; i++) {
            if (turret.chipCount(i) > 0) {
                ItemStack chip = chipStack(i);
                if (!chip.isEmpty()) {
                    ItemStackRenderState slotState = state.attachments[state.chipCount++];
                    slotState.clear();
                    resolver.updateForTopItem(slotState, chip, ItemDisplayContext.NONE, turret.getLevel(), null, 0);
                }
            }
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        applyFaceRotation(poseStack, state.facing);

        poseStack.translate(0.0F, -0.05F, 0.0F);
        VersionCompat.rotate(poseStack, Axis.YP, state.yaw);

        poseStack.pushPose();
        poseStack.scale(0.68F, 0.68F, 0.68F);
        state.yoke.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();

        int count = state.chipCount;
        for (int i = 0; i < count; i++) {
            float angle = (360.0F / Math.max(1, count)) * i;
            poseStack.pushPose();
            VersionCompat.rotate(poseStack, Axis.YP, angle);
            poseStack.translate(0.0F, 0.04F, 0.27F);
            poseStack.scale(0.26F, 0.26F, 0.26F);
            state.attachments[i].submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }

        if (state.hasBarrel) {
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.14F, 0.0F);
            VersionCompat.rotate(poseStack, Axis.XP, -state.pitch);
            poseStack.translate(0.0F, 0.0F, 0.16F - state.recoil * 0.25F);
            poseStack.scale(0.88F, 0.88F, 0.88F);
            state.barrel.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private static void applyFaceRotation(PoseStack poseStack, Direction facing) {
        switch (facing) {
            case UP -> { }
            case DOWN -> VersionCompat.rotate(poseStack, Axis.XP, 180.0F);
            case NORTH -> VersionCompat.rotate(poseStack, Axis.XP, 90.0F);
            case SOUTH -> {
                VersionCompat.rotate(poseStack, Axis.YP, 180.0F);
                VersionCompat.rotate(poseStack, Axis.XP, 90.0F);
            }
            case EAST -> {
                VersionCompat.rotate(poseStack, Axis.YP, 90.0F);
                VersionCompat.rotate(poseStack, Axis.XP, 90.0F);
            }
            case WEST -> {
                VersionCompat.rotate(poseStack, Axis.YP, -90.0F);
                VersionCompat.rotate(poseStack, Axis.XP, 90.0F);
            }
        }
    }
}
