package com.itmecasey.arcturrets.client;

import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.client.screen.CoreScreen;
import com.itmecasey.barelycore.api.client.widget.TextButton;
import com.itmecasey.barelycore.api.theme.Theme.Color;
import java.util.List;
import net.minecraft.network.chat.Component;

/** In-game Field Manual guide book screen covering Arc Turrets mechanics. */
public class FieldManualScreen extends CoreScreen {
    private record Page(String titleKey, String bodyKey) {
    }

    private static final List<Page> PAGES = List.of(
            new Page("book.arcturrets.page.overview.title", "book.arcturrets.page.overview.body"),
            new Page("book.arcturrets.page.barrels.title", "book.arcturrets.page.barrels.body"),
            new Page("book.arcturrets.page.power.title", "book.arcturrets.page.power.body"),
            new Page("book.arcturrets.page.chips.title", "book.arcturrets.page.chips.body"),
            new Page("book.arcturrets.page.controls.title", "book.arcturrets.page.controls.body")
    );

    private int page;
    private TextButton prevBtn;
    private TextButton nextBtn;

    public FieldManualScreen() {
        super(Component.translatable("item.arcturrets.field_manual"), 240, 176);
    }

    @Override
    protected void initWidgets() {
        int x = panelLeft();
        int y = panelTop();
        prevBtn = addRenderableWidget(new TextButton(x + 12, y + 148, 56,
                Component.translatable("book.arcturrets.prev"), () -> page = Math.max(0, page - 1)));
        nextBtn = addRenderableWidget(new TextButton(x + 172, y + 148, 56,
                Component.translatable("book.arcturrets.next"), () -> page = Math.min(PAGES.size() - 1, page + 1)));
    }

    @Override
    protected void updateWidgets() {
        prevBtn.active = page > 0;
        nextBtn.active = page < PAGES.size() - 1;
    }

    @Override
    protected void drawBackground(Canvas canvas, int mouseX, int mouseY, float partialTick) {
        super.drawBackground(canvas, mouseX, mouseY, partialTick);
        Page current = PAGES.get(page);
        int x = panelLeft() + 14;
        int y = panelTop() + 26;
        canvas.text(Component.translatable(current.titleKey()), x, y, canvas.color(Color.ACCENT));
        var lines = canvas.font().split(Component.translatable(current.bodyKey()), 212);
        int ly = y + 16;
        for (var line : lines) {
            canvas.raw().text(canvas.font(), line, x, ly, canvas.color(Color.TEXT), false);
            ly += 10;
        }
        String counter = (page + 1) + " / " + PAGES.size();
        canvas.text(Component.literal(counter), panelLeft() + 108, panelTop() + 154,
                canvas.color(Color.TEXT_MUTED));
    }
}
