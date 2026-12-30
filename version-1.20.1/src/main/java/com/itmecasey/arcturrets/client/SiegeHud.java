package com.itmecasey.arcturrets.client;

import com.itmecasey.arcturrets.VersionCompat;
import com.itmecasey.arcturrets.block.SiegeCannonBlockEntity;
import com.itmecasey.barelycore.api.client.Canvas;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

/** Tactical targeting reticle HUD shown while seated in the Arc Siege Cannon. */
public final class SiegeHud {
    private SiegeHud() {
    }

    private static float lastRecoil;
    private static int shakeTicks;

    public static void tickShake(Minecraft mc) {
        SiegeCannonBlockEntity cannon = findCannon(mc);
        if (cannon != null && mc.player != null) {
            float rec = cannon.recoil(0.0F);
            if (rec > lastRecoil + 0.25F) {
                shakeTicks = 8;
            }
            lastRecoil = rec;
        } else {
            lastRecoil = 0.0F;
        }
        if (shakeTicks > 0 && mc.player != null) {
            float strength = (shakeTicks / 8.0F) * 1.4F;
            float sign = (shakeTicks % 2 == 0) ? 1.0F : -1.0F;
            mc.player.setXRot(net.minecraft.util.Mth.clamp(mc.player.getXRot() - strength * 0.65F * sign, -90.0F, 90.0F));
            mc.player.setYRot(mc.player.getYRot() + strength * 0.45F * sign);
            shakeTicks--;
        }
    }

    public static SiegeCannonBlockEntity findCannon(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            return null;
        }
        Entity vehicle = mc.player.getVehicle();
        if (vehicle == null) {
            return null;
        }
        BlockPos base = BlockPos.containing(vehicle.position());
        for (int dy = 0; dy <= 3; dy++) {
            if (mc.level.getBlockEntity(base.above(dy)) instanceof SiegeCannonBlockEntity cannon) {
                return cannon;
            }
        }
        return null;
    }

    public static boolean isPiloting(Minecraft mc) {
        return findCannon(mc) != null;
    }

    public static void render(Canvas canvas, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        SiegeCannonBlockEntity cannon = findCannon(mc);
        if (cannon == null || VersionCompat.hasScreen(mc)) {
            return;
        }
        int cx = mc.getWindow().getGuiScaledWidth() / 2;
        int cy = mc.getWindow().getGuiScaledHeight() / 2;
        int accent = 0xFF000000 | cannon.color();
        int shadow = 0x90000000;

        // Center precision pip
        canvas.fill(cx - 1, cy - 1, cx + 2, cy + 2, shadow);
        canvas.fill(cx, cy, cx + 1, cy + 1, accent);

        // Crosshair ticks
        canvas.fill(cx - 16, cy, cx - 7, cy + 1, accent);
        canvas.fill(cx + 8, cy, cx + 17, cy + 1, accent);
        canvas.fill(cx, cy - 16, cx + 1, cy - 7, accent);
        canvas.fill(cx, cy + 8, cx + 1, cy + 17, accent);

        // Corner rangefinder brackets
        int r = 24;
        int b = 7;
        // Top-left
        canvas.fill(cx - r, cy - r, cx - r + b, cy - r + 1, accent);
        canvas.fill(cx - r, cy - r, cx - r + 1, cy - r + b, accent);
        // Top-right
        canvas.fill(cx + r - b + 1, cy - r, cx + r + 1, cy - r + 1, accent);
        canvas.fill(cx + r, cy - r, cx + r + 1, cy - r + b, accent);
        // Bottom-left
        canvas.fill(cx - r, cy + r, cx - r + b, cy + r + 1, accent);
        canvas.fill(cx - r, cy + r - b + 1, cx - r + 1, cy + r + 1, accent);
        // Bottom-right
        canvas.fill(cx + r - b + 1, cy + r, cx + r + 1, cy + r + 1, accent);
        canvas.fill(cx + r, cy + r - b + 1, cx + r + 1, cy + r + 1, accent);

        // Minimal sleek outer circle ticks
        canvas.fill(cx - 34, cy - 3, cx - 32, cy + 4, accent);
        canvas.fill(cx + 33, cy - 3, cx + 35, cy + 4, accent);
    }
}
