package com.itmecasey.arcturrets.client;

import com.itmecasey.arcdriller.Augments;
import com.itmecasey.arcturrets.BarrelType;
import com.itmecasey.arcturrets.ModContent;
import com.itmecasey.arcturrets.Names;
import com.itmecasey.arcturrets.VersionCompat;
import com.itmecasey.arcturrets.block.TurretMountBlock;
import com.itmecasey.arcturrets.block.TurretMountBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Renders the articulated rotating yaw yoke, pitching barrel head with recoil kick, and visible 3D chips. */
public final class TurretRenderer implements BlockEntityRenderer<TurretMountBlockEntity> {
    private static final int CHIP_SLOTS = Names.TURRET_CHIPS.size();
    private ItemStack cachedServo = ItemStack.EMPTY;
    private final Map<BarrelType, ItemStack> cachedBarrels = new EnumMap<>(BarrelType.class);
    private final ItemStack[] cachedChips = new ItemStack[CHIP_SLOTS];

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
    public void render(TurretMountBlockEntity turret, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Direction facing = turret.getBlockState().hasProperty(TurretMountBlock.FACING)
                ? turret.getBlockState().getValue(TurretMountBlock.FACING)
                : Direction.UP;
        float yaw = turret.renderYaw(partialTicks);
        float pitch = turret.renderPitch(partialTicks);
        float recoil = turret.recoil(partialTicks);
        var itemRenderer = Minecraft.getInstance().getItemRenderer();

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        applyFaceRotation(poseStack, facing);

        poseStack.translate(0.0F, -0.05F, 0.0F);
        VersionCompat.rotate(poseStack, Axis.YP, yaw);

        ItemStack yoke = servoStack();
        if (!yoke.isEmpty()) {
            poseStack.pushPose();
            poseStack.scale(0.68F, 0.68F, 0.68F);
            itemRenderer.renderStatic(yoke, ItemDisplayContext.NONE, packedLight, OverlayTexture.NO_OVERLAY,
                    poseStack, buffers, turret.getLevel(), 0);
            poseStack.popPose();
        }

        int count = 0;
        for (int i = 0; i < CHIP_SLOTS; i++) {
            if (turret.chipCount(i) > 0 && !chipStack(i).isEmpty()) {
                count++;
            }
        }
        int idx = 0;
        for (int i = 0; i < CHIP_SLOTS; i++) {
            if (turret.chipCount(i) <= 0) {
                continue;
            }
            ItemStack chip = chipStack(i);
            if (chip.isEmpty()) {
                continue;
            }
            float angle = (360.0F / Math.max(1, count)) * idx++;
            poseStack.pushPose();
            VersionCompat.rotate(poseStack, Axis.YP, angle);
            poseStack.translate(0.0F, 0.04F, 0.27F);
            poseStack.scale(0.26F, 0.26F, 0.26F);
            itemRenderer.renderStatic(chip, ItemDisplayContext.NONE, packedLight, OverlayTexture.NO_OVERLAY,
                    poseStack, buffers, turret.getLevel(), 0);
            poseStack.popPose();
        }

        BarrelType barrelType = turret.barrel();
        if (barrelType != null) {
            ItemStack barrel = barrelStack(barrelType);
            if (!barrel.isEmpty()) {
                poseStack.pushPose();
                poseStack.translate(0.0F, 0.14F, 0.0F);
                VersionCompat.rotate(poseStack, Axis.XP, -pitch);
                poseStack.translate(0.0F, 0.0F, 0.16F - recoil * 0.25F);
                poseStack.scale(0.88F, 0.88F, 0.88F);
                itemRenderer.renderStatic(barrel, ItemDisplayContext.NONE, packedLight, OverlayTexture.NO_OVERLAY,
                        poseStack, buffers, turret.getLevel(), 0);
                poseStack.popPose();
            }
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
