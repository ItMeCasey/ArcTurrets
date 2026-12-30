package com.itmecasey.arcturrets.client;

import com.itmecasey.arcturrets.ModContent;
import com.itmecasey.arcturrets.VersionCompat;
import com.itmecasey.arcturrets.block.SiegeCannonBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Renders the massive articulated Siege Cannon barrel & turret head atop its heavy plinth. */
public class SiegeCannonRenderer implements BlockEntityRenderer<SiegeCannonBlockEntity> {
    private ItemStack cachedHead = ItemStack.EMPTY;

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
    public boolean shouldRenderOffScreen(SiegeCannonBlockEntity blockEntity) {
        return true;
    }

    @Override
    public void render(SiegeCannonBlockEntity cannon, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        ItemStack head = headStack();
        if (head.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.5F, 1.45F, 0.5F);
        VersionCompat.rotate(poseStack, Axis.YP, cannon.renderYaw(partialTicks));
        VersionCompat.rotate(poseStack, Axis.XP, -cannon.renderPitch(partialTicks));
        poseStack.translate(0.0F, 0.0F, 0.45F - cannon.recoil(partialTicks) * 0.55F);
        poseStack.scale(2.8F, 2.3F, 3.2F);
        Minecraft.getInstance().getItemRenderer().renderStatic(head, ItemDisplayContext.NONE, packedLight,
                OverlayTexture.NO_OVERLAY, poseStack, buffers, cannon.getLevel(), 0);
        poseStack.popPose();
    }
}
