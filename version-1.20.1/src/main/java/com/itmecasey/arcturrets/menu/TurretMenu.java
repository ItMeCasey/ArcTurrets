package com.itmecasey.arcturrets.menu;

import com.itmecasey.arcdriller.Augments;
import com.itmecasey.arcturrets.BarrelType;
import com.itmecasey.arcturrets.Menus;
import com.itmecasey.arcturrets.Names;
import com.itmecasey.arcturrets.TurretSettings;
import com.itmecasey.arcturrets.block.TurretMountBlockEntity;
import com.itmecasey.arcturrets.item.BarrelHeadItem;
import com.itmecasey.barelycore.api.inventory.MenuTransfers;
import com.itmecasey.barelycore.api.inventory.PlayerInventorySlots;
import com.itmecasey.barelycore.api.inventory.SlotRange;
import com.itmecasey.barelycore.api.layout.UpgradeStripLayout;
import java.util.List;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Container menu for the Arc Turret mount: 1 barrel slot, 8 Arc Driller chip slots, and settings controls. */
public class TurretMenu extends AbstractContainerMenu {
    public static final int PANEL_WIDTH = 176;
    public static final int PANEL_HEIGHT = 242;
    public static final int INV_X = 8;
    public static final int INV_Y = 160;

    public static final int BARREL_SLOT_X = 28;
    public static final int BARREL_SLOT_Y = 26;

    public static final UpgradeStripLayout UPGRADE_LAYOUT = UpgradeStripLayout.beside(PANEL_WIDTH, TurretMountBlockEntity.CHIP_COUNT);

    public static final int ACT_TOGGLE_ENABLED = 1;
    public static final int ACT_CYCLE_REDSTONE = 2;
    public static final int ACT_SET_VOLUME = 3;
    public static final int ACT_CYCLE_FILTER = 4;
    public static final int ACT_SET_COLOR = 5;

    private final Container container;
    @Nullable
    private final TurretMountBlockEntity turret;
    private final ContainerData data;

    public TurretMenu(int id, Inventory playerInv) {
        this(id, playerInv, null, new SimpleContainerData(12));
    }

    public TurretMenu(int id, Inventory playerInv, @Nullable TurretMountBlockEntity turret, ContainerData data) {
        super(Menus.TURRET.type(), id);
        this.turret = turret;
        this.container = turret != null ? turret : new SimpleContainer(TurretMountBlockEntity.SLOTS);
        this.data = data;

        // Barrel head slot (index 0)
        addSlot(new Slot(container, TurretMountBlockEntity.BARREL_SLOT, BARREL_SLOT_X, BARREL_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof BarrelHeadItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // 8 Arc Driller Upgrade Chip slots along the BarelyCore right-side UpgradeStrip
        for (int i = 0; i < TurretMountBlockEntity.CHIP_COUNT; i++) {
            final int chipIndex = i;
            var rect = UPGRADE_LAYOUT.slot(i);
            addSlot(new Slot(container, TurretMountBlockEntity.CHIP_START + i, rect.x() + 1, rect.y() + 1) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return TurretMountBlockEntity.acceptsChip(chipIndex, stack);
                }

                @Override
                public int getMaxStackSize(ItemStack stack) {
                    Item expected = Augments.chip(Names.TURRET_CHIPS.get(chipIndex));
                    return expected != null ? new ItemStack(expected).getMaxStackSize() : 5;
                }
            });
        }

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInv, col + row * 9 + 9, INV_X + col * 18, INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col, INV_X + col * 18, INV_Y + 58));
        }
        addDataSlots(data);
    }

    public static int button(int action, int value) {
        return (action << 24) | (value & 0xFFFFFF);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (turret == null) {
            return false;
        }
        int action = (id >>> 24) & 0xFF;
        int value = id & 0xFFFFFF;
        TurretSettings s = turret.settings();
        switch (action) {
            case ACT_TOGGLE_ENABLED -> turret.updateSettings(s.withEnabled(!s.enabled()));
            case ACT_CYCLE_REDSTONE -> turret.updateSettings(s.withRedstoneMode(s.redstoneMode() + 1));
            case ACT_SET_VOLUME -> turret.updateSettings(s.withVolume(value));
            case ACT_CYCLE_FILTER -> turret.updateSettings(s.withFilter(s.filter().next()));
            case ACT_SET_COLOR -> turret.updateSettings(s.withColor(value));
            default -> {
                return false;
            }
        }
        return true;
    }

    public int energy() {
        return (data.get(0) & 0xFFFF) | (data.get(1) << 16);
    }

    public int capacity() {
        int cap = (data.get(2) & 0xFFFF) | (data.get(3) << 16);
        return Math.max(1, cap);
    }

    public boolean enabled() {
        return data.get(4) != 0;
    }

    public int redstoneMode() {
        return data.get(5);
    }

    public int volume() {
        return data.get(6);
    }

    public TurretSettings.TargetFilter filter() {
        int idx = net.minecraft.util.Mth.clamp(data.get(7), 0, TurretSettings.TargetFilter.values().length - 1);
        return TurretSettings.TargetFilter.values()[idx];
    }

    public int color() {
        return (data.get(8) & 0xFFFF) | ((data.get(9) & 0xFF) << 16);
    }

    public boolean locked() {
        return data.get(10) != 0;
    }

    @Nullable
    public BarrelType barrel() {
        int ordinal = data.get(11) - 1;
        BarrelType[] all = BarrelType.values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : null;
    }

    public ItemStack chipIn(int index) {
        return container.getItem(TurretMountBlockEntity.CHIP_START + index);
    }

    public List<ItemStack> fitsChip(int index) {
        Item chip = Augments.chip(Names.TURRET_CHIPS.get(index));
        return chip != null ? List.of(new ItemStack(chip)) : List.of();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        int machine = TurretMountBlockEntity.SLOTS;
        boolean moved = MenuTransfers.moveBetweenMachineAndPlayer(this::moveItemStackTo, stack,
                new SlotRange(0, machine),
                new PlayerInventorySlots(new SlotRange(machine, machine + 27), new SlotRange(machine + 27, machine + 36)),
                index);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }
}
