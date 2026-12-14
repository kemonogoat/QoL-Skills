package com.qolskills.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qolskills.QolSkills;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Objetos del mod: linterna, batería, cristal corazón (+ el respirador) y su pestaña creativa. */
public final class Gear {
    public record Link(UUID id, String name) {
        public static final Codec<Link> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Link::id), Codec.STRING.fieldOf("name").forGetter(Link::name)).apply(i, Link::new));
        public static final StreamCodec<io.netty.buffer.ByteBuf, Link> STREAM = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Link::id, ByteBufCodecs.STRING_UTF8, Link::name, Link::new);
    }

    /** Capacidad de la batería (FE) y gasto de la linterna encendida (FE por tick). */
    public static final int CAPACITY = 50_000, DRAIN = 2, MAX_IN = 1_000;

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, QolSkills.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(QolSkills.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, QolSkills.MODID);

    public static final Supplier<DataComponentType<Integer>> ENERGY = COMPONENTS.registerComponentType("energy",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final Supplier<DataComponentType<Boolean>> ON = COMPONENTS.registerComponentType("on",
            b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final Supplier<DataComponentType<Boolean>> HAS_BATTERY = COMPONENTS.registerComponentType("has_battery",
            b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final Supplier<DataComponentType<Link>> LINK = COMPONENTS.registerComponentType("link",
            b -> b.persistent(Link.CODEC).networkSynchronized(Link.STREAM));

    public static final DeferredItem<Item> BATTERY = ITEMS.register("battery",
            () -> new BatteryItem(new Item.Properties().stacksTo(1).component(ENERGY.get(), CAPACITY)));
    public static final DeferredItem<Item> FLASHLIGHT = ITEMS.register("flashlight",
            () -> new FlashlightItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> CANVAS = ITEMS.register("canvas", () -> new CanvasItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> HEART_CRYSTAL = ITEMS.register("heart_crystal",
            () -> new HeartCrystalItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    public static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.qolskills"))
            .icon(() -> new ItemStack(FLASHLIGHT.get()))
            .displayItems((params, out) -> {
                out.accept(QolSkills.RESPIRATOR.get());
                out.accept(FLASHLIGHT.get());
                ItemStack loaded = new ItemStack(FLASHLIGHT.get());   // linterna con batería llena
                loaded.set(HAS_BATTERY.get(), true);
                loaded.set(ENERGY.get(), CAPACITY);
                out.accept(loaded);
                out.accept(BATTERY.get());
                out.accept(HEART_CRYSTAL.get());
                out.accept(CANVAS.get());
            }).build());

    private Gear() {}

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
        modBus.addListener(Gear::caps);
        Flashlights.register();
    }

    /** Energía FE (compatible con cargadores de Create New Age, Create Power Grid, etc.). */
    private static void caps(RegisterCapabilitiesEvent e) {
        e.registerItem(Capabilities.EnergyStorage.ITEM, (st, v) -> new StackEnergy(st), BATTERY.get());
        e.registerItem(Capabilities.EnergyStorage.ITEM, (st, v) -> Boolean.TRUE.equals(st.get(HAS_BATTERY.get())) ? new StackEnergy(st) : null,
                FLASHLIGHT.get());
    }

    public static int energy(ItemStack st) { return st.getOrDefault(ENERGY.get(), 0); }

    public static boolean lit(ItemStack st) {
        return st.is(FLASHLIGHT.get()) && Boolean.TRUE.equals(st.get(ON.get())) && Boolean.TRUE.equals(st.get(HAS_BATTERY.get())) && energy(st) > 0;
    }

    private record StackEnergy(ItemStack st) implements IEnergyStorage {
        @Override public int receiveEnergy(int max, boolean sim) {
            int e = energy(st), add = Math.min(MAX_IN, Math.min(max, CAPACITY - e));
            if (!sim && add > 0) st.set(ENERGY.get(), e + add);
            return Math.max(0, add);
        }

        @Override public int extractEnergy(int max, boolean sim) {
            int e = energy(st), take = Math.min(MAX_IN, Math.min(max, e));
            if (!sim && take > 0) st.set(ENERGY.get(), e - take);
            return Math.max(0, take);
        }

        @Override public int getEnergyStored() { return energy(st); }
        @Override public int getMaxEnergyStored() { return CAPACITY; }
        @Override public boolean canExtract() { return true; }
        @Override public boolean canReceive() { return true; }
    }
}
