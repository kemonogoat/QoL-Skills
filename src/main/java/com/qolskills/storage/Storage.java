package com.qolskills.storage;

import com.qolskills.QolSkills;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Almacenamiento en red (al estilo Tom's Simple Storage / Magic Storage):
 * - Terminal: ve en una lista vertical todo lo que hay en los inventarios conectados y saca / mete objetos.
 * - Estación de señal: transmite por un canal (hasta 10 chunks) los inventarios conectados a ella; con vista previa y botón de apagar.
 * - Conector direccional (flechas: transmite hacia delante; si otro le entra de lado hace una L) y conector omnidireccional.
 */
public final class Storage {
    /** Distancia máxima (en chunks) entre una estación y la terminal que la escucha. */
    public static final int RANGE_CHUNKS = 10;
    public static final int MAX_CHANNEL = 999;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(QolSkills.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(QolSkills.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, QolSkills.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, QolSkills.MODID);

    private static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 6.0f).sound(SoundType.COPPER);
    }

    public static final DeferredBlock<TerminalBlock> TERMINAL = BLOCKS.register("storage_terminal", () -> new TerminalBlock(props().lightLevel(s -> 6)));
    public static final DeferredBlock<StationBlock> STATION = BLOCKS.register("signal_station",
            () -> new StationBlock(props().lightLevel(s -> s.getValue(StationBlock.ON) ? 9 : 0)));
    public static final DeferredBlock<LinkBlock> LINK = BLOCKS.register("storage_link", () -> new LinkBlock(props().strength(1.0f)));
    public static final DeferredBlock<HubBlock> HUB = BLOCKS.register("storage_hub", () -> new HubBlock(props().strength(1.0f)));

    static {
        for (DeferredBlock<? extends Block> b : List.of(TERMINAL, STATION, LINK, HUB))
            ITEMS.register(b.getId().getPath(), () -> new BlockItem(b.get(), new Item.Properties()));
    }

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<TerminalBlockEntity>> TERMINAL_BE = BES.register("storage_terminal",
            () -> BlockEntityType.Builder.of(TerminalBlockEntity::new, TERMINAL.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<StationBlockEntity>> STATION_BE = BES.register("signal_station",
            () -> BlockEntityType.Builder.of(StationBlockEntity::new, STATION.get()).build(null));

    public static final Supplier<MenuType<TerminalMenu>> TERMINAL_MENU = MENUS.register("storage_terminal",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new TerminalMenu(id, inv, buf.readBlockPos())));
    public static final Supplier<MenuType<StationMenu>> STATION_MENU = MENUS.register("signal_station",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new StationMenu(id, inv, buf.readBlockPos())));

    private Storage() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(Storage::payloads);
        modBus.addListener(Storage::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent e) {
        if (!e.getTabKey().equals(ResourceKey.create(Registries.CREATIVE_MODE_TAB, QolSkills.id("main")))) return;
        for (DeferredBlock<? extends Block> b : List.of(TERMINAL, STATION, LINK, HUB))
            e.accept(b.get(), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
    }

    // ------------------------------------------------------------ paquetes

    /** S2C: contenido de la red para la terminal abierta. */
    public record TermList(int id, List<ItemStack> items, List<Long> counts, int sources, int stations, int channel) implements CustomPacketPayload {
        public static final Type<TermList> TYPE = new Type<>(QolSkills.id("storage_list"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TermList> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, TermList::id,
                ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()), TermList::items,
                ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()), TermList::counts,
                ByteBufCodecs.VAR_INT, TermList::sources,
                ByteBufCodecs.VAR_INT, TermList::stations,
                ByteBufCodecs.VAR_INT, TermList::channel, TermList::new);
        @Override public Type<TermList> type() { return TYPE; }
    }

    /**
     * C2S: acción en la lista de la terminal. mode: 0 = un stack a la mano, 1 = medio stack a la mano,
     * 2 = un stack al inventario (shift), 3 = meter todo lo que llevas en la mano, 4 = meter uno.
     */
    public record TermAction(int id, ItemStack proto, int mode) implements CustomPacketPayload {
        public static final Type<TermAction> TYPE = new Type<>(QolSkills.id("storage_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TermAction> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, TermAction::id, ItemStack.OPTIONAL_STREAM_CODEC, TermAction::proto, ByteBufCodecs.VAR_INT, TermAction::mode,
                TermAction::new);
        @Override public Type<TermAction> type() { return TYPE; }
    }

    /** C2S: canal de la terminal o de la estación (y encendida/apagada para la estación). */
    public record SetChannel(int id, int channel, boolean on) implements CustomPacketPayload {
        public static final Type<SetChannel> TYPE = new Type<>(QolSkills.id("storage_channel"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SetChannel> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SetChannel::id, ByteBufCodecs.VAR_INT, SetChannel::channel, ByteBufCodecs.BOOL, SetChannel::on, SetChannel::new);
        @Override public Type<SetChannel> type() { return TYPE; }
    }

    /** Un inventario conectado (vista previa de la estación). */
    public record SourceInfo(ItemStack icon, Component name, BlockPos pos, int used, int total, long items) {
        public static final StreamCodec<RegistryFriendlyByteBuf, SourceInfo> CODEC = StreamCodec.composite(
                ItemStack.OPTIONAL_STREAM_CODEC, SourceInfo::icon, ComponentSerialization.TRUSTED_STREAM_CODEC, SourceInfo::name,
                BlockPos.STREAM_CODEC, SourceInfo::pos, ByteBufCodecs.VAR_INT, SourceInfo::used, ByteBufCodecs.VAR_INT, SourceInfo::total,
                ByteBufCodecs.VAR_LONG, SourceInfo::items, SourceInfo::new);
    }

    /** S2C: estado de la estación abierta. */
    public record StationInfo(int id, boolean on, int channel, int terminals, List<SourceInfo> sources) implements CustomPacketPayload {
        public static final Type<StationInfo> TYPE = new Type<>(QolSkills.id("station_info"));
        public static final StreamCodec<RegistryFriendlyByteBuf, StationInfo> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, StationInfo::id, ByteBufCodecs.BOOL, StationInfo::on, ByteBufCodecs.VAR_INT, StationInfo::channel,
                ByteBufCodecs.VAR_INT, StationInfo::terminals, SourceInfo.CODEC.apply(ByteBufCodecs.list()), StationInfo::sources, StationInfo::new);
        @Override public Type<StationInfo> type() { return TYPE; }
    }

    private static void payloads(RegisterPayloadHandlersEvent e) {
        PayloadRegistrar r = e.registrar("storage-1");
        r.playToClient(TermList.TYPE, TermList.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.qolskills.storage.client.StorageClient.list(p)));
        r.playToClient(StationInfo.TYPE, StationInfo.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.qolskills.storage.client.StorageClient.station(p)));
        r.playToServer(TermAction.TYPE, TermAction.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp && sp.containerMenu instanceof TerminalMenu m && m.containerId == p.id())
                m.action(sp, p.proto(), p.mode());
        }));
        r.playToServer(SetChannel.TYPE, SetChannel.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp) || sp.containerMenu.containerId != p.id()) return;
            int ch = Math.max(0, Math.min(MAX_CHANNEL, p.channel()));
            if (sp.containerMenu instanceof TerminalMenu m) m.setChannel(ch);
            else if (sp.containerMenu instanceof StationMenu m) m.set(ch, p.on());
        }));
    }
}
