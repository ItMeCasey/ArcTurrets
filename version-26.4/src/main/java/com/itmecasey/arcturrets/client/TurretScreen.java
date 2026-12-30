package com.itmecasey.arcturrets.client;

import com.itmecasey.arcturrets.BarrelType;
import com.itmecasey.arcturrets.menu.TurretMenu;
import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.client.Panels;
import com.itmecasey.barelycore.api.client.screen.CoreContainerScreen;
import com.itmecasey.barelycore.api.client.widget.ColorWheel;
import com.itmecasey.barelycore.api.client.widget.Gauge;
import com.itmecasey.barelycore.api.client.widget.RedstoneButton;
import com.itmecasey.barelycore.api.client.widget.SlideSwitch;
import com.itmecasey.barelycore.api.client.widget.TextButton;
import com.itmecasey.barelycore.api.client.widget.UpgradeStrip;
import com.itmecasey.barelycore.api.client.widget.ValueSlider;
import com.itmecasey.barelycore.api.theme.Theme.Color;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** BarelyCore-styled screen for the Arc Turret: Power/Status, Barrel Slot, Upgrade Strip, and Settings. */
public class TurretScreen extends CoreContainerScreen<TurretMenu> {
    private Gauge energyGauge;
    private TextButton filterButton;

    public TurretScreen(TurretMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, TurretMenu.PANEL_WIDTH, TurretMenu.PANEL_HEIGHT);
    }

    @Override
    protected void initWidgets() {
        int x = panelLeft();
        int y = panelTop();

        // Power gauge on the far left
        energyGauge = addRenderableWidget(new Gauge(x + 8, y + 18, 12, 96,
                Component.translatable("gui.arcturrets.energy"), "FE"));

        // Right-edge BarelyCore Upgrade Strip for the 8 Arc Driller chips
        addRenderableWidget(new UpgradeStrip(x, y, TurretMenu.UPGRADE_LAYOUT,
                menu::chipIn, menu::fitsChip));

        // On/Off toggle switch
        addRenderableWidget(new SlideSwitch(x + 54, y + 20, menu::enabled,
                () -> sendButton(TurretMenu.button(TurretMenu.ACT_TOGGLE_ENABLED, 0)),
                Component.translatable("gui.arcturrets.enabled")));

        // Redstone mode button
        addRenderableWidget(new RedstoneButton(x + 148, y + 18, 20, menu::redstoneMode,
                () -> sendButton(TurretMenu.button(TurretMenu.ACT_CYCLE_REDSTONE, 0))));

        // Targeting filter button
        filterButton = addRenderableWidget(new TextButton(x + 54, y + 40, 114, Component.empty(),
                () -> sendButton(TurretMenu.button(TurretMenu.ACT_CYCLE_FILTER, 0))));

        // Volume slider
        addRenderableWidget(new ValueSlider(x + 54, y + 60, 114, 0, 100, menu::volume,
                vol -> sendButton(TurretMenu.button(TurretMenu.ACT_SET_VOLUME, vol)),
                Component.translatable("gui.arcturrets.volume")));

        // Color wheel for plasma/core glow (sits cleanly above INV_Y=160)
        addRenderableWidget(new ColorWheel(x + 54, y + 84, 44, menu::color,
                rgb -> sendButton(TurretMenu.button(TurretMenu.ACT_SET_COLOR, rgb)),
                Component.translatable("gui.arcturrets.color")));
    }

    @Override
    protected void updateWidgets() {
        energyGauge.update(menu.energy(), menu.capacity(), 0xFF000000 | menu.color());
        filterButton.setMessage(Component.translatable("gui.arcturrets.filter."
                + menu.filter().name().toLowerCase(Locale.ROOT)));
    }

    @Override
    protected void drawBackground(Canvas canvas, int mouseX, int mouseY, float partialTick) {
        super.drawBackground(canvas, mouseX, mouseY, partialTick);
        int x = panelLeft();
        int y = panelTop();
        // Frame around the barrel head slot
        Panels.slot(canvas, x + TurretMenu.BARREL_SLOT_X - 1, y + TurretMenu.BARREL_SLOT_Y - 1);
        // Status line positioned neatly beneath the gauge/controls, clear of buttons and inventory
        BarrelType barrel = menu.barrel();
        String statusKey = barrel == null ? "gui.arcturrets.status.no_barrel"
                : !menu.enabled() ? "gui.arcturrets.status.off"
                : menu.energy() <= 0 ? "gui.arcturrets.status.no_power"
                : menu.locked() ? "gui.arcturrets.status.locked"
                : "gui.arcturrets.status.ready";
        canvas.text(Component.translatable(statusKey), x + 8, y + 148,
                canvas.color(menu.locked() ? Color.ACCENT : Color.TEXT_MUTED));
    }
}
