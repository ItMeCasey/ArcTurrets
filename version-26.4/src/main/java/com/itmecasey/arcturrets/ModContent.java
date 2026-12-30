package com.itmecasey.arcturrets;

import com.itmecasey.arcdriller.item.UpgradeChipItem;
import com.itmecasey.arcturrets.block.TurretMountBlock;
import com.itmecasey.arcturrets.block.TurretMountBlockEntity;
import com.itmecasey.arcturrets.item.BarrelHeadItem;
import com.itmecasey.arcturrets.item.FieldManualItem;
import com.itmecasey.arcturrets.item.TurretMountItem;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Every block, item, data component, sound, and block entity type Arc Turrets registers. */
public final class ModContent {
    public static final String MODID = ModInfo.ID;

    public static final DataComponentType<Integer> ENERGY = DataComponentType.<Integer>builder()
            .persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build();

    public static final DataComponentType<String> BARREL = DataComponentType.<String>builder()
            .persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build();

    public static final DataComponentType<Map<String, Integer>> CHIPS = DataComponentType.<Map<String, Integer>>builder()
            .persistent(Codec.unboundedMap(Codec.STRING, Codec.intRange(1, 5)))
            .networkSynchronized(ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT))
            .build();

    public static final DataComponentType<TurretSettings> SETTINGS = DataComponentType.<TurretSettings>builder()
            .persistent(RecordCodecBuilder.create(i -> i.group(
                            Codec.BOOL.fieldOf("enabled").forGetter(TurretSettings::enabled),
                            Codec.INT.fieldOf("redstone").forGetter(TurretSettings::redstoneMode),
                            Codec.INT.fieldOf("color").forGetter(TurretSettings::color),
                            Codec.INT.fieldOf("volume").forGetter(TurretSettings::volume),
                            Codec.STRING.xmap(TurretSettings.TargetFilter::valueOf, Enum::name)
                                    .fieldOf("filter").forGetter(TurretSettings::filter))
                    .apply(i, TurretSettings::new)))
            .networkSynchronized(StreamCodec.of(
                    (buf, s) -> {
                        buf.writeBoolean(s.enabled());
                        buf.writeByte(s.redstoneMode());
                        buf.writeInt(s.color());
                        buf.writeByte(s.volume());
                        buf.writeByte(s.filter().ordinal());
                    },
                    buf -> new TurretSettings(
                            buf.readBoolean(),
                            buf.readByte(),
                            buf.readInt(),
                            buf.readByte(),
                            TurretSettings.TargetFilter.values()[Math.clamp(buf.readByte(), 0, TurretSettings.TargetFilter.values().length - 1)])))
            .build();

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
                .setId(ResourceKey.create(Registries.BLOCK, id("turret_mount")))
                .mapColor(MapColor.METAL)
                .strength(3.0F, 8.0F)
                .sound(BlockSoundSets.METAL)
                .requiresCorrectToolForDrops()
                .noOcclusion());
        TURRET_ENTITY = new BlockEntityType<>(TurretMountBlockEntity::new, Set.of(TURRET_MOUNT));

        SIEGE_CANNON = new com.itmecasey.arcturrets.block.SiegeCannonBlock(BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, id("siege_cannon")))
                .mapColor(MapColor.METAL)
                .strength(4.5F, 12.0F)
                .sound(BlockSoundSets.METAL)
                .requiresCorrectToolForDrops()
                .noOcclusion());
        SIEGE_ENTITY = new BlockEntityType<>(com.itmecasey.arcturrets.block.SiegeCannonBlockEntity::new, Set.of(SIEGE_CANNON));

        ITEMS.put("turret_mount", new TurretMountItem(TURRET_MOUNT,
                itemProps("turret_mount").stacksTo(1).useBlockDescriptionPrefix()));
        ITEMS.put("siege_cannon", new net.minecraft.world.item.BlockItem(SIEGE_CANNON,
                itemProps("siege_cannon").stacksTo(1).useBlockDescriptionPrefix()));

        for (BarrelType barrel : BarrelType.values()) {
            ITEMS.put(barrel.id(), new BarrelHeadItem(itemProps(barrel.id()).stacksTo(1), barrel));
        }

        for (String part : Names.PARTS) {
            ITEMS.put(part, new Item(itemProps(part)));
        }

        // New Arc Turrets upgrade chips using Arc Driller's UpgradeChipItem class
        ITEMS.put("targeting_upgrade", new UpgradeChipItem(itemProps("targeting_upgrade").stacksTo(1), "targeting"));
        ITEMS.put("looting_upgrade", new UpgradeChipItem(itemProps("looting_upgrade").stacksTo(5), "looting"));
        ITEMS.put("collector_upgrade", new UpgradeChipItem(itemProps("collector_upgrade").stacksTo(1), "collector"));
        ITEMS.put("static_stun_upgrade", new UpgradeChipItem(itemProps("static_stun_upgrade").stacksTo(5), "static_stun"));
        ITEMS.put("muffler_upgrade", new UpgradeChipItem(itemProps("muffler_upgrade").stacksTo(5), "muffler"));

        FIELD_MANUAL = new FieldManualItem(itemProps("field_manual").stacksTo(1));
        ITEMS.put("field_manual", FIELD_MANUAL);
    }

    private ModContent() {
    }

    private static Item.Properties itemProps(String name) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id(name)));
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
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
