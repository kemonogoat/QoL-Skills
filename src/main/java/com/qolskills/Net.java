package com.qolskills;

import com.qolskills.client.ClientNet;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Net {
    /** S2C: estado cosmético de un jugador (para dibujarlo). */
    public record Sync(int entity, List<ItemStack> items, int flags, boolean effects) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(QolSkills.id("sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Sync::entity,
                ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), Sync::items,
                ByteBufCodecs.VAR_INT, Sync::flags,
                ByteBufCodecs.BOOL, Sync::effects, Sync::new);
        @Override public Type<Sync> type() { return TYPE; }
    }

    /** C2S: alternar un flag (0..11: visibilidad secundaria, visibilidad original, efecto). */
    public record Toggle(byte bit) implements CustomPacketPayload {
        public static final Type<Toggle> TYPE = new Type<>(QolSkills.id("toggle"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Toggle> CODEC =
                StreamCodec.composite(ByteBufCodecs.BYTE, Toggle::bit, Toggle::new);
        @Override public Type<Toggle> type() { return TYPE; }
    }

    /** C2S: poner pieza en slot cosmético desde el inventario creativo. */
    public record CreativeSet(int slot, ItemStack stack) implements CustomPacketPayload {
        public static final Type<CreativeSet> TYPE = new Type<>(QolSkills.id("creative_set"));
        public static final StreamCodec<RegistryFriendlyByteBuf, CreativeSet> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, CreativeSet::slot, ItemStack.OPTIONAL_STREAM_CODEC, CreativeSet::stack, CreativeSet::new);
        @Override public Type<CreativeSet> type() { return TYPE; }
    }

    /** S2C: niveles de las habilidades del propio jugador. */
    public record SkillSync(long nodes) implements CustomPacketPayload {
        public static final Type<SkillSync> TYPE = new Type<>(QolSkills.id("skill_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SkillSync> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_LONG, SkillSync::nodes, SkillSync::new);
        @Override public Type<SkillSync> type() { return TYPE; }
    }

    /** C2S: subir una habilidad. */
    public record LevelUp(byte skill) implements CustomPacketPayload {
        public static final Type<LevelUp> TYPE = new Type<>(QolSkills.id("level_up"));
        public static final StreamCodec<RegistryFriendlyByteBuf, LevelUp> CODEC =
                StreamCodec.composite(ByteBufCodecs.BYTE, LevelUp::skill, LevelUp::new);
        @Override public Type<LevelUp> type() { return TYPE; }
    }

    /** C2S: agarrado a la pared / walljump (el servidor no cuenta la caída). */
    public record Grip() implements CustomPacketPayload {
        public static final Grip INSTANCE = new Grip();
        public static final Type<Grip> TYPE = new Type<>(QolSkills.id("grip"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Grip> CODEC = StreamCodec.unit(INSTANCE);
        @Override public Type<Grip> type() { return TYPE; }
    }

    /** C2S: el jugador hizo un dash (el servidor no cuenta la caída y, con Dash IV, lo hace inmune un momento). */
    public record Dash() implements CustomPacketPayload {
        public static final Dash INSTANCE = new Dash();
        public static final Type<Dash> TYPE = new Type<>(QolSkills.id("dash"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Dash> CODEC = StreamCodec.unit(INSTANCE);
        @Override public Type<Dash> type() { return TYPE; }
    }

    /** S2C: otro jugador hizo un dash (para ver sus partículas / estela). */
    public record DashFx(int entity, byte tier, float dx, float dz) implements CustomPacketPayload {
        public static final Type<DashFx> TYPE = new Type<>(QolSkills.id("dash_fx"));
        public static final StreamCodec<RegistryFriendlyByteBuf, DashFx> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, DashFx::entity, ByteBufCodecs.BYTE, DashFx::tier,
                ByteBufCodecs.FLOAT, DashFx::dx, ByteBufCodecs.FLOAT, DashFx::dz, DashFx::new);
        @Override public Type<DashFx> type() { return TYPE; }
    }

    /** C2S: ordenar el inventario (false) o el contenedor abierto (true). */
    public record Sort(boolean container) implements CustomPacketPayload {
        public static final Type<Sort> TYPE = new Type<>(QolSkills.id("sort"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sort> CODEC =
                StreamCodec.composite(ByteBufCodecs.BOOL, Sort::container, Sort::new);
        @Override public Type<Sort> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent e) {
        PayloadRegistrar r = e.registrar("1");
        r.playToClient(Sync.TYPE, Sync.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.handle(p)));
        r.playToClient(SkillSync.TYPE, SkillSync.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.skills(p)));
        r.playToServer(Grip.TYPE, Grip.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) com.qolskills.skills.SkillEvents.grip(sp);
        }));
        r.playToServer(Dash.TYPE, Dash.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) com.qolskills.skills.SkillEvents.dash(sp);
        }));
        r.playToClient(DashFx.TYPE, DashFx.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.qolskills.client.DashFx.remote(p)));
        r.playToServer(Sort.TYPE, Sort.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) Sorter.sort(sp, p.container());
        }));
        r.playToServer(LevelUp.TYPE, LevelUp.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) com.qolskills.skills.SkillEvents.levelUp(sp, p.skill());
        }));
        r.playToServer(Toggle.TYPE, Toggle.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            int b = p.bit();
            if (b < 0 || b >= CosmeticData.BITS) return;
            if (b >= CosmeticData.FX && !Config.COSMETIC_EFFECTS.get()) return; // bloqueado por el servidor
            CosmeticData.get(ctx.player()).toggle(b);
        }));
        r.playToServer(CreativeSet.TYPE, CreativeSet.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            Player pl = ctx.player();
            int i = p.slot();
            ItemStack s = p.stack();
            if (!pl.isCreative() || i < 0 || i > 3 || s.getCount() > 1) return;
            if (!s.isEmpty() && !s.canEquip(CosmeticData.SLOTS[i], pl)) return;
            CosmeticData.get(pl).items.set(i, s);
        }));
    }
}
