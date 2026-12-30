package com.itmecasey.arcturrets.client;

import com.itmecasey.arcturrets.ModInfo;
import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.client.screen.CoreContainerScreen;
import com.itmecasey.barelycore.api.client.widget.GlyphButton;
import com.itmecasey.barelycore.api.client.widget.TextButton;
import com.itmecasey.barelycore.api.compat.BarelyCoreMods;
import com.itmecasey.barelycore.api.gui.Glyph;
import com.itmecasey.barelycore.api.theme.Theme.Color;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Arc Turrets Field Manual matching the studio guidebook standard (336x228, sidebar chapters, real recipe slots). */
public class FieldManualScreen extends CoreContainerScreen<FieldManualMenu> {
    private static final int WIDTH = 336;
    private static final int HEIGHT = 228;
    private static final int SIDE = 98;
    private static final int ACCENT = 0xFF35D6F0;
    static final int RECIPE_Y = 54;
    static final int BODY_X = SIDE + 10;
    static final int BODY_WIDTH = WIDTH - BODY_X - 10;

    record Page(String key, Recipe recipe) {
    }

    record Recipe(String result, String[] cells) {
    }

    record Chapter(String key, ItemStack icon, List<Page> pages) {
    }

    private List<Chapter> chapters;
    private int chapter;
    private int page;
    private GlyphButton previous;
    private GlyphButton next;

    public FieldManualScreen() {
        super(new FieldManualMenu(), Minecraft.getInstance().player.getInventory(),
                Component.translatable("item.arcturrets.field_manual"), WIDTH, HEIGHT);
    }

    @Override
    protected void slotClicked(Slot slot, int slotId, int buttonNum, ClickType input) {
        if (slot == null || !slot.hasItem() || input != ClickType.PICKUP) {
            return;
        }
        ItemStack stack = slot.getItem().copy();
        boolean uses = buttonNum == 1;
        if (BarelyCoreMods.isLoaded("bei")) {
            try {
                Class.forName("com.itmecasey.bei.client.ViewerFacade")
                        .getMethod("showRecipes", ItemStack.class, boolean.class)
                        .invoke(null, stack, uses);
            } catch (ReflectiveOperationException ignored) {
            }
        }
    }

    @Override
    protected void drawLabels(Canvas canvas, int mouseX, int mouseY) {
        canvas.text(title, 8, 6, canvas.color(Color.TEXT));
    }

    private static ItemStack stack(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(id.contains(":") ? id : ModInfo.ID + ":" + id)));
    }

    private static Page text(String key) {
        return new Page(key, null);
    }

    private static Page recipe(String result, String... cells) {
        return new Page("recipe", new Recipe(result, cells));
    }

    private static List<Chapter> book() {
        String iron = "minecraft:iron_ingot";
        String copper = "minecraft:copper_ingot";
        String red = "minecraft:redstone";
        String gold = "minecraft:gold_ingot";
        String pearl = "minecraft:ender_pearl";
        String coil = "arcdriller:copper_coil";
        String housing = "arcturrets:coil_housing";
        return List.of(
                new Chapter("start", stack("field_manual"), List.of(text("start.1"), text("start.2"))),
                new Chapter("barrels", stack("railgun_barrel"), List.of(
                        text("barrels.railgun"), text("barrels.tesla"), text("barrels.pulse"),
                        text("barrels.cryo"), text("barrels.missile"), text("barrels.flamethrower"))),
                new Chapter("power", stack("turret_mount"), List.of(text("power.1"), text("power.2"))),
                new Chapter("settings", stack("tracking_servo"), List.of(text("settings.1"), text("settings.2"))),
                new Chapter("upgrades", stack("targeting_upgrade"), List.of(
                        text("upgrades.1"), text("upgrades.stats"), text("upgrades.special"))),
                new Chapter("recipes", stack("minecraft:crafting_table"), List.of(
                        recipe("mount_frame", iron, "minecraft:obsidian", iron, copper, "", copper, iron, "", iron),
                        recipe("tracking_servo", iron, red, iron, red, coil, red, "", "", ""),
                        recipe("coil_housing", coil, "minecraft:quartz", coil, copper, copper, copper, "", "", ""),
                        recipe("turret_mount", "arcturrets:mount_frame", "arcturrets:tracking_servo", housing, "", "", "", "", "", ""),
                        recipe("railgun_barrel", iron, "minecraft:diamond", iron, iron, housing, iron, "", "", ""),
                        recipe("tesla_barrel", housing, "minecraft:copper_block", housing, red, red, red, "", "", ""),
                        recipe("pulse_barrel", gold, "minecraft:emerald", gold, "", housing, "", "", "", ""),
                        recipe("cryo_barrel", "minecraft:packed_ice", "minecraft:packed_ice", iron, iron, housing, "minecraft:packed_ice", "", "", ""),
                        recipe("missile_barrel", housing, "minecraft:firework_rocket", housing, gold, gold, "", "", "", ""),
                        recipe("flamethrower_barrel", housing, "minecraft:blaze_rod", "minecraft:blaze_rod", copper, copper, "", "", "", ""),
                        recipe("siege_cannon", "arcturrets:turret_mount", "arcturrets:railgun_barrel", "minecraft:netherite_ingot", "arcturrets:turret_mount", "arcturrets:railgun_barrel", "minecraft:diamond_block", "", "", ""),
                        recipe("targeting_upgrade", red, pearl, red, "minecraft:gold_nugget", "minecraft:gold_nugget", "", "", "", ""),
                        recipe("looting_upgrade", red, "minecraft:lapis_lazuli", red, gold, "", "", "", "", ""),
                        recipe("collector_upgrade", red, "minecraft:hopper", red, pearl, "", "", "", "", ""),
                        recipe("static_stun_upgrade", red, "minecraft:amethyst_shard", red, copper, copper, "", "", "", ""),
                        recipe("muffler_upgrade", red, "minecraft:white_wool", red, iron, "", "", "", "", ""),
                        recipe("field_manual", "minecraft:book", copper, "", "", "", "", "", "", ""))));
    }

    @Override
    protected void initWidgets() {
        if (chapters == null) {
            chapters = book();
        }
        int x = panelLeft();
        int y = panelTop();
        for (int n = 0; n < chapters.size(); n++) {
            int index = n;
            addRenderableWidget(new TextButton(x + 27, y + 30 + n * 22, SIDE - 32,
                    Component.translatable("book.arcturrets.chapter." + chapters.get(n).key()), () -> open(index)));
        }
        previous = addRenderableWidget(GlyphButton.plain(x + BODY_X, y + HEIGHT - 21, 16, Glyph.CHEVRON_LEFT,
                () -> false, () -> turn(-1), Component.translatable("book.arcturrets.prev")));
        next = addRenderableWidget(GlyphButton.plain(x + WIDTH - 26, y + HEIGHT - 21, 16, Glyph.CHEVRON_RIGHT,
                () -> false, () -> turn(1), Component.translatable("book.arcturrets.next")));
        updateWidgets();
    }

    public void open(int index) {
        chapter = Math.floorMod(index, chapters.size());
        page = 0;
    }

    public void turn(int by) {
        page += by;
        if (page < 0 && chapter > 0) {
            chapter--;
            page = chapters.get(chapter).pages().size() - 1;
        } else if (page >= chapters.get(chapter).pages().size() && chapter < chapters.size() - 1) {
            chapter++;
            page = 0;
        }
        page = Math.max(0, Math.min(page, chapters.get(chapter).pages().size() - 1));
    }

    @Override
    protected void updateWidgets() {
        if (chapters != null) {
            Recipe recipe = chapters.get(chapter).pages().get(page).recipe();
            for (int n = 0; n < 10; n++) {
                String id = recipe == null ? "" : n == 9 ? recipe.result() : recipe.cells()[n];
                menu.shown.setItem(n, id.isEmpty() ? ItemStack.EMPTY : stack(id));
            }
        }
        if (previous != null) {
            previous.active = chapter > 0 || page > 0;
            next.active = chapter < chapters.size() - 1 || page < chapters.get(chapter).pages().size() - 1;
        }
    }

    @Override
    protected void drawBackground(Canvas canvas, int mouseX, int mouseY, float partialTick) {
        super.drawBackground(canvas, mouseX, mouseY, partialTick);
        if (chapters == null) {
            return;
        }
        int x = panelLeft();
        int y = panelTop();
        int color = canvas.color(Color.TEXT);
        canvas.fill(x + SIDE, y + 8, x + SIDE + 1, y + HEIGHT - 8, 0x40808080);
        for (int n = 0; n < chapters.size(); n++) {
            canvas.fakeItem(chapters.get(n).icon(), x + 7, y + 28 + n * 22);
            if (n == chapter) {
                canvas.fill(x + 3, y + 28 + n * 22, x + 5, y + 44 + n * 22, ACCENT);
            }
        }
        Chapter current = chapters.get(chapter);
        Page shown = current.pages().get(page);
        int bx = x + BODY_X;
        int by = y + 32;
        Component heading = shown.recipe() == null
                ? Component.translatable("book.arcturrets." + shown.key() + ".title")
                : menu.shown.getItem(9).getHoverName();
        canvas.text(heading, bx, y + 14, color);
        canvas.fill(bx, y + 25, x + WIDTH - 10, y + 26, ACCENT);
        if (shown.recipe() != null) {
            drawRecipe(canvas, bx, y + RECIPE_Y);
        } else {
            for (FormattedCharSequence line : canvas.font().split(
                    Component.translatable("book.arcturrets." + shown.key()), BODY_WIDTH)) {
                canvas.raw().drawString(canvas.font(), line, bx, by, color, false);
                by += 11;
            }
        }
        Component count = Component.literal((page + 1) + " / " + current.pages().size());
        canvas.text(count, bx + (BODY_WIDTH - canvas.textWidth(count)) / 2, y + HEIGHT - 17, color);
    }

    private void drawRecipe(Canvas canvas, int left, int top) {
        int gx = left + (BODY_WIDTH - 120) / 2;
        for (int n = 0; n < 10; n++) {
            boolean result = n == 9;
            int sx = result ? gx + 100 : gx + n % 3 * 20;
            int sy = result ? top + 20 : top + n / 3 * 20;
            canvas.fill(sx, sy, sx + 18, sy + 18, 0x30203040);
            canvas.outline(sx, sy, 18, 18, result ? ACCENT : 0x60808080);
        }
        canvas.text(Component.literal("->"), gx + 71, top + 25, canvas.color(Color.TEXT));
    }
}
