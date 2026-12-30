package com.itmecasey.arcturrets.client;

import com.itmecasey.arcturrets.ModContent;
import com.itmecasey.arcturrets.block.SiegeCannonBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Renders the massive articulated Siege Cannon barrel & turret head atop its heavy plinth. */
public final class SiegeCannonRenderer implements BlockEntityRenderer<SiegeCannonBlockEntity, SiegeCannonRenderer.State> {
    private ItemStack cachedHead = ItemStack.EMPTY;

    public static final class State extends BlockEntityRenderState {
        float yaw;
        float pitch;
        float recoil;
        final ItemStackRenderState head = new ItemStackRenderState();
    }

    private ItemStack headStack() {
        if (cachedHead.isEmpty()) {
            Item item = ModContent.items().get("railgun_barrel");
            if (item != null) {
                cachedHead = new ItemStack(item);
            }
        }
        return cachedHead;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SiegeCannonBlockEntity cannon, State state, float partialTicks,
                                   Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(cannon, state, breakProgress);
        state.yaw = cannon.renderYaw(partialTicks);
        state.pitch = cannon.renderPitch(partialTicks);
        state.recoil = cannon.recoil(partialTicks);
        state.head.clear();
        ItemStack head = headStack();
        if (!head.isEmpty()) {
            Minecraft.getInstance().getItemModelResolver().updateForTopItem(
                    state.head, head, ItemDisplayContext.NONE, cannon.getLevel(), null, 0);
        }
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(SiegeCannonBlockEntity cannon) {
        return net.minecraft.world.phys.AABB.INFINITE;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 1.45F, 0.5F);
        poseStack.rotateDegrees(Axis.YP, state.yaw);
        poseStack.rotateDegrees(Axis.XP, -state.pitch);
        poseStack.translate(0.0F, 0.0F, 0.45F - state.recoil * 0.55F);
        // Oversized dreadnought scale (bigger than 2.6 blocks long!)
        poseStack.scale(2.8F, 2.3F, 3.2F);
        state.head.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }
}
