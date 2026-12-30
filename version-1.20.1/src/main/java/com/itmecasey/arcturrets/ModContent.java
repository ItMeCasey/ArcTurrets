package com.itmecasey.arcturrets;

import com.itmecasey.arcdriller.item.UpgradeChipItem;
import com.itmecasey.arcturrets.block.TurretMountBlock;
import com.itmecasey.arcturrets.block.TurretMountBlockEntity;
import com.itmecasey.arcturrets.item.BarrelHeadItem;
import com.itmecasey.arcturrets.item.FieldManualItem;
import com.itmecasey.arcturrets.item.TurretMountItem;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Every block, item, NBT StackData, sound, and block entity type Arc Turrets registers on 1.20.1. */
public final class ModContent {
    public static final String MODID = ModInfo.ID;

    public static final StackData<Integer> ENERGY = new StackData<>("arcturrets_energy", Codec.INT);

    public static final StackData<String> BARREL = new StackData<>("arcturrets_barrel", Codec.STRING);

    public static final StackData<Map<String, Integer>> CHIPS = new StackData<>("arcturrets_chips",
            Codec.unboundedMap(Codec.STRING, Codec.intRange(1, 5)));

    public static final StackData<TurretSettings> SETTINGS = new StackData<>("arcturrets_settings",
            RecordCodecBuilder.create(i -> i.group(
                            Codec.BOOL.fieldOf("enabled").forGetter(TurretSettings::enabled),
                            Codec.INT.fieldOf("redstone").forGetter(TurretSettings::redstoneMode),
                            Codec.INT.fieldOf("color").forGetter(TurretSettings::color),
                            Codec.INT.fieldOf("volume").forGetter(TurretSettings::volume),
                            Codec.STRING.xmap(TurretSettings.TargetFilter::valueOf, Enum::name)
                                    .fieldOf("filter").forGetter(TurretSettings::filter))
                    .apply(i, TurretSettings::new)));

    private static final Map<String, SoundEvent> SOUNDS = new LinkedHashMap<>();
    private static final Map<String, Item> ITEMS = new LinkedHashMap<>();

    public static final SoundEvent TURRET_RAILGUN = sound("turret_railgun");
    public static final SoundEvent TURRET_TESLA = sound("turret_tesla");
    public static final SoundEvent TURRET_PULSE = sound("turret_pulse");
    public static final SoundEvent TURRET_CRYO = sound("turret_cryo");
    public static final SoundEvent TURRET_MISSILE = sound("turret_missile");
    public static final SoundEvent TURRET_FLAMETHROWER = sound("turret_flamethrower");
    public static final SoundEvent TURRET_SIEGE = sound("turret_siege");
    public static final SoundEvent TURRET_LOCK = sound("turret_lock");
    public static final SoundEvent TURRET_SWAP = sound("turret_swap");

    public static final TurretMountBlock TURRET_MOUNT;
    public static final BlockEntityType<TurretMountBlockEntity> TURRET_ENTITY;
    public static final com.itmecasey.arcturrets.block.SiegeCannonBlock SIEGE_CANNON;
    public static final BlockEntityType<com.itmecasey.arcturrets.block.SiegeCannonBlockEntity> SIEGE_ENTITY;
    public static final FieldManualItem FIELD_MANUAL;

    static {
        TURRET_MOUNT = new TurretMountBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(3.0F, 8.0F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .noOcclusion());
        TURRET_ENTITY = BlockEntityType.Builder.of(TurretMountBlockEntity::new, TURRET_MOUNT).build(null);

        SIEGE_CANNON = new com.itmecasey.arcturrets.block.SiegeCannonBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(4.5F, 12.0F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .noOcclusion());
        SIEGE_ENTITY = BlockEntityType.Builder.of(com.itmecasey.arcturrets.block.SiegeCannonBlockEntity::new, SIEGE_CANNON).build(null);

        ITEMS.put("turret_mount", new TurretMountItem(TURRET_MOUNT, new Item.Properties().stacksTo(1)));
        ITEMS.put("siege_cannon", new net.minecraft.world.item.BlockItem(SIEGE_CANNON, new Item.Properties().stacksTo(1)));

        for (BarrelType barrel : BarrelType.values()) {
            ITEMS.put(barrel.id(), new BarrelHeadItem(new Item.Properties().stacksTo(1), barrel));
        }

        for (String part : Names.PARTS) {
            ITEMS.put(part, new Item(new Item.Properties()));
        }

        ITEMS.put("targeting_upgrade", new UpgradeChipItem(new Item.Properties().stacksTo(1), "targeting"));
        ITEMS.put("looting_upgrade", new UpgradeChipItem(new Item.Properties().stacksTo(5), "looting"));
        ITEMS.put("collector_upgrade", new UpgradeChipItem(new Item.Properties().stacksTo(1), "collector"));
        ITEMS.put("static_stun_upgrade", new UpgradeChipItem(new Item.Properties().stacksTo(5), "static_stun"));
        ITEMS.put("muffler_upgrade", new UpgradeChipItem(new Item.Properties().stacksTo(5), "muffler"));

        FIELD_MANUAL = new FieldManualItem(new Item.Properties().stacksTo(1));
        ITEMS.put("field_manual", FIELD_MANUAL);
    }

    private ModContent() {
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.tryBuild(MODID, path);
    }

    private static SoundEvent sound(String name) {
        SoundEvent event = SoundEvent.createVariableRangeEvent(id(name));
        SOUNDS.put(name, event);
        return event;
    }

    public static Map<String, SoundEvent> sounds() {
        return SOUNDS;
    }

    public static Map<String, Item> items() {
        return ITEMS;
    }

    public static SoundEvent soundFor(BarrelType barrel) {
        return switch (barrel) {
            case RAILGUN -> TURRET_RAILGUN;
            case TESLA -> TURRET_TESLA;
            case PULSE -> TURRET_PULSE;
            case CRYO -> TURRET_CRYO;
            case MISSILE -> TURRET_MISSILE;
            case FLAMETHROWER -> TURRET_FLAMETHROWER;
        };
    }
}
