package com.itmecasey.arcturrets.client;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Client-only menu for the Field Manual recipe pages so BEI/JEI/REI handle left/right click natively. */
public class FieldManualMenu extends AbstractContainerMenu {
    final SimpleContainer shown = new SimpleContainer(10);

    public FieldManualMenu() {
        super(null, -1);
        for (int n = 0; n < 10; n++) {
            boolean result = n == 9;
            int left = FieldManualScreen.BODY_X + (FieldManualScreen.BODY_WIDTH - 120) / 2;
            int x = left + (result ? 100 : n % 3 * 20) + 1;
            int y = FieldManualScreen.RECIPE_Y + (result ? 20 : n / 3 * 20) + 1;
            addSlot(new Slot(shown, n, x, y, Slot.Section.CONTAINER) {
                @Override
                public boolean isActive() {
                    return hasItem();
                }

                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
