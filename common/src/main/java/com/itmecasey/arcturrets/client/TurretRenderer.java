package com.itmecasey.arcturrets.client;

import com.itmecasey.arcdriller.Augments;
import com.itmecasey.arcturrets.BarrelType;
import com.itmecasey.arcturrets.ModContent;
import com.itmecasey.arcturrets.Names;
import com.itmecasey.arcturrets.block.TurretMountBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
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
 * and visible 3D attachment chips mounted to the turret chassis.
 */
public final class TurretRenderer implements BlockEntityRenderer<TurretMountBlockEntity, TurretRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        Direction facing = Direction.UP;
        float yaw;
        float pitch;
        float recoil;
        boolean hasBarrel;
        boolean locked;
        final ItemStackRenderState yoke = new ItemStackRenderState();
        final ItemStackRenderState barrel = new ItemStackRenderState();
        final List<ItemStackRenderState> attachments = new ArrayList<>();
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
        state.attachments.clear();

        // Yaw yoke uses the tracking_servo procedural 3D model
        Item servoItem = ModContent.items().get("tracking_servo");
        if (servoItem != null) {
            resolver.updateForTopItem(state.yoke, new ItemStack(servoItem),
                    ItemDisplayContext.NONE, turret.getLevel(), null, 0);
        }

        // Installed barrel head uses its dedicated procedural 3D model
        BarrelType barrelType = turret.barrel();
        state.hasBarrel = barrelType != null;
        if (barrelType != null) {
            Item barrelItem = ModContent.items().get(barrelType.id());
            if (barrelItem != null) {
                resolver.updateForTopItem(state.barrel, new ItemStack(barrelItem),
                        ItemDisplayContext.NONE, turret.getLevel(), null, 0);
            }
        }

        // Visible 3D attachment chips for every fitted upgrade chip
        Map<String, Integer> chips = turret.chipMap();
        for (String chipName : Names.TURRET_CHIPS) {
            if (chips.getOrDefault(chipName, 0) > 0) {
                Item chipItem = Augments.chip(chipName);
                if (chipItem != null) {
                    ItemStackRenderState chipState = new ItemStackRenderState();
                    resolver.updateForTopItem(chipState, new ItemStack(chipItem),
                            ItemDisplayContext.NONE, turret.getLevel(), null, 0);
                    state.attachments.add(chipState);
                }
            }
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        applyFaceRotation(poseStack, state.facing);

        // Yaw yoke sits above the static base plinth
        poseStack.translate(0.0F, -0.05F, 0.0F);
        poseStack.rotateDegrees(Axis.YP, state.yaw);

        poseStack.pushPose();
        poseStack.scale(0.68F, 0.68F, 0.68F);
        state.yoke.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();

        // Visible 3D chip attachment modules mounted around the yoke collar
        int count = state.attachments.size();
        for (int i = 0; i < count; i++) {
            float angle = (360.0F / Math.max(1, count)) * i;
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.YP, angle);
            poseStack.translate(0.0F, 0.04F, 0.27F);
            poseStack.scale(0.26F, 0.26F, 0.26F);
            state.attachments.get(i).submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }

        // Pitching barrel head with recoil kick
        if (state.hasBarrel) {
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.14F, 0.0F);
            poseStack.rotateDegrees(Axis.XP, -state.pitch);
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
            case DOWN -> poseStack.rotateDegrees(Axis.XP, 180.0F);
            case SOUTH -> poseStack.rotateDegrees(Axis.XP, 90.0F);
            case NORTH -> {
                poseStack.rotateDegrees(Axis.YP, 180.0F);
                poseStack.rotateDegrees(Axis.XP, 90.0F);
            }
            case EAST -> {
                poseStack.rotateDegrees(Axis.YP, 90.0F);
                poseStack.rotateDegrees(Axis.XP, 90.0F);
            }
            case WEST -> {
                poseStack.rotateDegrees(Axis.YP, -90.0F);
                poseStack.rotateDegrees(Axis.XP, 90.0F);
            }
        }
    }
}
