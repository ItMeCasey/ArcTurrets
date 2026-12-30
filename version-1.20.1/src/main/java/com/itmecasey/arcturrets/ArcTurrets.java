package com.itmecasey.arcturrets;

import com.itmecasey.arcdriller.Augments;
import com.itmecasey.barelycore.api.menu.BarelyCoreMenu;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import com.itmecasey.barelycore.api.network.PayloadCodec;
import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations;
import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations.Entry;
import com.itmecasey.barelycore.api.registration.BarelyCoreTabs;
import com.itmecasey.barelycore.api.storage.BarelyCoreStorages;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/** Shared mod initialization written once against Barely Core for 1.20.1. */
public final class ArcTurrets {
    private static final PayloadCodec<BlockPos> POS = PayloadCodec.of(
            FriendlyByteBuf::writeBlockPos, FriendlyByteBuf::readBlockPos);

    private ArcTurrets() {
    }

    public static void init() {
        register(Registries.SOUND_EVENT, Names.SOUNDS, name -> () -> ModContent.sounds().get(name));
        register(Registries.BLOCK, Names.BLOCKS, name -> () -> "siege_cannon".equals(name) ? ModContent.SIEGE_CANNON : ModContent.TURRET_MOUNT);
        register(Registries.ITEM, Names.ITEMS, name -> () -> ModContent.items().get(name));
        register(Registries.BLOCK_ENTITY_TYPE, List.of("turret_mount", "siege_cannon"),
                name -> () -> "siege_cannon".equals(name) ? ModContent.SIEGE_ENTITY : ModContent.TURRET_ENTITY);

        for (String chip : Names.NEW_CHIPS) {
            Augments.register(chip, () -> ModContent.items().get(chip + "_upgrade"));
        }

        Menus.TURRET = BarelyCoreMenu.register(ModContent.MODID, "turret", POS,
                (id, inventory, pos) -> new com.itmecasey.arcturrets.menu.TurretMenu(id, inventory));

        BarelyCoreTabs.register(ModContent.MODID, "main", Component.translatable("itemGroup.arcturrets"),
                () -> ModContent.items().get("turret_mount"),
                output -> ModContent.items().values().forEach(output::accept));

        BarelyCoreStorages.exposeEnergy(() -> ModContent.TURRET_ENTITY, (turret, side) -> turret.battery());
        BarelyCoreStorages.exposeEnergy(() -> ModContent.SIEGE_ENTITY, (cannon, side) -> cannon.battery());

        BarelyCorePayloads.playToServer(
                com.itmecasey.arcturrets.net.SiegeFirePayload.TYPE,
                com.itmecasey.arcturrets.net.SiegeFirePayload.CODEC,
                (payload, player) -> {
                    var cannon = com.itmecasey.arcturrets.block.SiegeCannonBlockEntity.riddenBy(player);
                    if (cannon != null) {
                        cannon.fireManual(player);
                    }
                });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void register(ResourceKey<? extends Registry> registry, List<String> names,
                                 Function<String, Supplier<?>> values) {
        List<Entry> entries = new ArrayList<>();
        for (String name : names) {
            Supplier<?> value = values.apply(name);
            entries.add(new Entry(ModContent.MODID, name,
                    (Function<ResourceLocation, Object>) id -> value.get()));
        }
        BarelyCoreRegistrations.registerAll((ResourceKey) registry, (Iterable) entries);
    }
}
