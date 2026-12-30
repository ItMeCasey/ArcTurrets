package com.itmecasey.arcturrets;

import java.util.ArrayList;
import java.util.List;

/** Registry names kept separate from {@link ModContent} so startup registration never touches content prematurely. */
public final class Names {
    public static final List<String> SOUNDS = List.of(
            "turret_railgun", "turret_tesla", "turret_pulse", "turret_cryo", "turret_lock", "turret_swap");
    public static final List<String> BLOCKS = List.of("turret_mount");
    public static final List<String> BARRELS = List.of(
            "railgun_barrel", "tesla_barrel", "pulse_barrel", "cryo_barrel");
    public static final List<String> PARTS = List.of(
            "mount_frame", "tracking_servo", "coil_housing");
    /** New chips added by Arc Turrets (reuses range, speed, capacity, efficiency from Arc Driller). */
    public static final List<String> NEW_CHIPS = List.of(
            "targeting", "looting", "collector", "static_stun");
    /** All 8 upgrade chip augments supported by the turret mount, in slot order. */
    public static final List<String> TURRET_CHIPS = List.of(
            "targeting", "range", "speed", "capacity", "efficiency", "looting", "collector", "static_stun");
    public static final List<String> ITEMS = buildItems();

    private Names() {
    }

    private static List<String> buildItems() {
        List<String> list = new ArrayList<>();
        list.addAll(BLOCKS);
        list.addAll(BARRELS);
        list.addAll(PARTS);
        NEW_CHIPS.forEach(chip -> list.add(chip + "_upgrade"));
        list.add("field_manual");
        return List.copyOf(list);
    }
}
