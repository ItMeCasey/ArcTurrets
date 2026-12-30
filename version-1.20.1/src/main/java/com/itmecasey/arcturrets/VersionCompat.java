package com.itmecasey.arcturrets;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Version-specific shims for Minecraft 1.21.1. */
public final class VersionCompat {
    private VersionCompat() {
    }

    public static void rotate(PoseStack poseStack, Axis axis, float degrees) {
        poseStack.mulPose(axis.rotationDegrees(degrees));
    }

    public static boolean hasScreen(Minecraft mc) {
        return mc.screen != null;
    }

    public static void openScreen(Minecraft mc, Screen screen) {
        mc.setScreen(screen);
    }
}
