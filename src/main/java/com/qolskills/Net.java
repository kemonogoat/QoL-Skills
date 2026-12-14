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

    /** S2C: pulso del cristal corazón hacia esta dirección. */
    public record HeartPulse(float dx, float dy, float dz) implements CustomPacketPayload {
        public static final Type<HeartPulse> TYPE = new Type<>(QolSkills.id("heart_pulse"));
        public static final StreamCodec<RegistryFriendlyByteBuf, HeartPulse> CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, HeartPulse::dx, ByteBufCodecs.FLOAT, HeartPulse::dy, ByteBufCodecs.FLOAT, HeartPulse::dz, HeartPulse::new);
        @Override public Type<HeartPulse> type() { return TYPE; }
    }

    /** C2S: trueque rápido con la oferta idx del aldeano. */
    public record Trade(int idx) implements CustomPacketPayload {
        public static final Type<Trade> TYPE = new Type<>(QolSkills.id("trade"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Trade> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Trade::idx, Trade::new);
        @Override public Type<Trade> type() { return TYPE; }
    }

    /** S2C: tú estás derribado (o ya no). */
    public record Downed(boolean on) implements CustomPacketPayload {
        public static final Type<Downed> TYPE = new Type<>(QolSkills.id("downed"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Downed> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Downed::on, Downed::new);
        @Override public Type<Downed> type() { return TYPE; }
    }

    /** S2C: abrir (o actualizar) la pantalla de un cadáver. */
    public record CorpseOpen(int entity, String name, List<ItemStack> items) implements CustomPacketPayload {
        public static final Type<CorpseOpen> TYPE = new Type<>(QolSkills.id("corpse_open"));
        public static final StreamCodec<RegistryFriendlyByteBuf, CorpseOpen> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, CorpseOpen::entity, ByteBufCodecs.STRING_UTF8, CorpseOpen::name,
                ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), CorpseOpen::items, CorpseOpen::new);
        @Override public Type<CorpseOpen> type() { return TYPE; }
    }

    /** C2S: transferir los ítems del cadáver a quien lo pide. */
    public record CorpseTransfer(int entity) implements CustomPacketPayload {
        public static final Type<CorpseTransfer> TYPE = new Type<>(QolSkills.id("corpse_transfer"));
        public static final StreamCodec<RegistryFriendlyByteBuf, CorpseTransfer> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, CorpseTransfer::entity, CorpseTransfer::new);
        @Override public Type<CorpseTransfer> type() { return TYPE; }
    }

    /** S2C: la capa (hash de textures.minecraft.net, "" = ninguna) de un jugador. */
    public record CapeSync(java.util.UUID player, String hash) implements CustomPacketPayload {
        public static final Type<CapeSync> TYPE = new Type<>(QolSkills.id("cape"));
        public static final StreamCodec<RegistryFriendlyByteBuf, CapeSync> CODEC = StreamCodec.composite(
                net.minecraft.core.UUIDUtil.STREAM_CODEC, CapeSync::player, ByteBufCodecs.STRING_UTF8, CapeSync::hash, CapeSync::new);
        @Override public Type<CapeSync> type() { return TYPE; }
    }

    /** S2C: la skin de un jugador cambió (olvidar la que había en caché). */
    public record SkinRefresh(java.util.UUID player) implements CustomPacketPayload {
        public static final Type<SkinRefresh> TYPE = new Type<>(QolSkills.id("skin_refresh"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SkinRefresh> CODEC = StreamCodec.composite(
                net.minecraft.core.UUIDUtil.STREAM_CODEC, SkinRefresh::player, SkinRefresh::new);
        @Override public Type<SkinRefresh> type() { return TYPE; }
    }

    /** C2S: abrazar (o soltar) a quien duerme al lado. */
    public record Hug(boolean on) implements CustomPacketPayload {
        public static final Type<Hug> TYPE = new Type<>(QolSkills.id("hug"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Hug> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Hug::on, Hug::new);
        @Override public Type<Hug> type() { return TYPE; }
    }

    /** S2C: un jugador abraza (o no). */
    public record HugSync(int entity, boolean on) implements CustomPacketPayload {
        public static final Type<HugSync> TYPE = new Type<>(QolSkills.id("hug_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, HugSync> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, HugSync::entity, ByteBufCodecs.BOOL, HugSync::on, HugSync::new);
        @Override public Type<HugSync> type() { return TYPE; }
    }

    /** S2C: abrir el menú de un cuadro. */
    public record CanvasOpen(int entity) implements CustomPacketPayload {
        public static final Type<CanvasOpen> TYPE = new Type<>(QolSkills.id("canvas_open"));
        public static final StreamCodec<RegistryFriendlyByteBuf, CanvasOpen> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, CanvasOpen::entity, CanvasOpen::new);
        @Override public Type<CanvasOpen> type() { return TYPE; }
    }

    /** C2S: tamaño y filtro de un cuadro. */
    /** style: bits 0-23 color del marco, bit 24 sin marco, bit 25 irrompible. */
    public record CanvasEdit(int entity, int w, int h, int filter, int fit, int style) implements CustomPacketPayload {
        public static final Type<CanvasEdit> TYPE = new Type<>(QolSkills.id("canvas_edit"));
        public static final StreamCodec<RegistryFriendlyByteBuf, CanvasEdit> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, CanvasEdit::entity, ByteBufCodecs.VAR_INT, CanvasEdit::w, ByteBufCodecs.VAR_INT, CanvasEdit::h,
                ByteBufCodecs.VAR_INT, CanvasEdit::filter, ByteBufCodecs.VAR_INT, CanvasEdit::fit, ByteBufCodecs.INT, CanvasEdit::style, CanvasEdit::new);
        @Override public Type<CanvasEdit> type() { return TYPE; }
    }

    /** C2S: trozo de imagen (PNG) para un cuadro. */
    public record CanvasUpload(int entity, String hash, int idx, int total, byte[] data) implements CustomPacketPayload {
        public static final Type<CanvasUpload> TYPE = new Type<>(QolSkills.id("canvas_upload"));
        public static final StreamCodec<RegistryFriendlyByteBuf, CanvasUpload> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, CanvasUpload::entity, ByteBufCodecs.STRING_UTF8, CanvasUpload::hash, ByteBufCodecs.VAR_INT, CanvasUpload::idx,
                ByteBufCodecs.VAR_INT, CanvasUpload::total, ByteBufCodecs.BYTE_ARRAY, CanvasUpload::data, CanvasUpload::new);
        @Override public Type<CanvasUpload> type() { return TYPE; }
    }

    /** C2S: pedir una imagen. */
    public record ImageRequest(String hash) implements CustomPacketPayload {
        public static final Type<ImageRequest> TYPE = new Type<>(QolSkills.id("image_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ImageRequest> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, ImageRequest::hash, ImageRequest::new);
        @Override public Type<ImageRequest> type() { return TYPE; }
    }

    /** S2C: trozo de imagen. */
    public record ImageGone(String hash) implements CustomPacketPayload {
        public static final Type<ImageGone> TYPE = new Type<>(QolSkills.id("image_gone"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ImageGone> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, ImageGone::hash, ImageGone::new);
        @Override public Type<ImageGone> type() { return TYPE; }
    }

    public record ImageData(String hash, int idx, int total, byte[] data) implements CustomPacketPayload {
        public static final Type<ImageData> TYPE = new Type<>(QolSkills.id("image_data"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ImageData> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, ImageData::hash, ByteBufCodecs.VAR_INT, ImageData::idx, ByteBufCodecs.VAR_INT, ImageData::total,
                ByteBufCodecs.BYTE_ARRAY, ImageData::data, ImageData::new);
        @Override public Type<ImageData> type() { return TYPE; }
    }

    /** S2C: menú de una mascota. */
    public record PetOpen(int entity, String name, int collar, int nameColor, float health, float maxHealth, int hunger, boolean horse, boolean sit) implements CustomPacketPayload {
        public static final Type<PetOpen> TYPE = new Type<>(QolSkills.id("pet_open"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PetOpen> CODEC = StreamCodec.of((b, p) -> {
            b.writeVarInt(p.entity()); b.writeUtf(p.name()); b.writeVarInt(p.collar()); b.writeInt(p.nameColor());
            b.writeFloat(p.health()); b.writeFloat(p.maxHealth()); b.writeVarInt(p.hunger()); b.writeBoolean(p.horse()); b.writeBoolean(p.sit());
        }, b -> new PetOpen(b.readVarInt(), b.readUtf(), b.readVarInt(), b.readInt(), b.readFloat(), b.readFloat(), b.readVarInt(), b.readBoolean(), b.readBoolean()));
        @Override public Type<PetOpen> type() { return TYPE; }
    }

    /** C2S: color en el yunque (kind 0, nombre) o en la mesa de encantamientos (kind 1, brillo); -1 = quitar. */
    public record TableColor(int kind, int rgb) implements CustomPacketPayload {
        public static final Type<TableColor> TYPE = new Type<>(QolSkills.id("table_color"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TableColor> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, TableColor::kind, ByteBufCodecs.INT, TableColor::rgb, TableColor::new);
        @Override public Type<TableColor> type() { return TYPE; }
    }

    /** C2S: rendirse estando derribado. */
    public record GiveUp(boolean yes) implements CustomPacketPayload {
        public static final Type<GiveUp> TYPE = new Type<>(QolSkills.id("give_up"));
        public static final StreamCodec<RegistryFriendlyByteBuf, GiveUp> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, GiveUp::yes, GiveUp::new);
        @Override public Type<GiveUp> type() { return TYPE; }
    }

    /** S2C: color del collar de una mascota que ves (-1 = ya no tiene). */
    public record PetLook(int entity, int collar) implements CustomPacketPayload {
        public static final Type<PetLook> TYPE = new Type<>(QolSkills.id("pet_look"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PetLook> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, PetLook::entity, ByteBufCodecs.INT, PetLook::collar, PetLook::new);
        @Override public Type<PetLook> type() { return TYPE; }
    }

    /** C2S: cambios de una mascota (action 0 = guardar, 1 = liberar, 2 = inventario del caballo, 3 = sentarse, 4 = levantarse). */
    public record PetEdit(int entity, int action, String name, int collar, int nameColor) implements CustomPacketPayload {
        public static final Type<PetEdit> TYPE = new Type<>(QolSkills.id("pet_edit"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PetEdit> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, PetEdit::entity, ByteBufCodecs.VAR_INT, PetEdit::action, ByteBufCodecs.STRING_UTF8, PetEdit::name,
                ByteBufCodecs.VAR_INT, PetEdit::collar, ByteBufCodecs.INT, PetEdit::nameColor, PetEdit::new);
        @Override public Type<PetEdit> type() { return TYPE; }
    }

    /** C2S: editor de recetas (0 abrir, 1 guardar rejilla, 2 quitar id, 3 restaurar id). */
    public record RecipeEditor(int action, String id, boolean shapeless) implements CustomPacketPayload {
        public static final Type<RecipeEditor> TYPE = new Type<>(QolSkills.id("recipe_editor"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RecipeEditor> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, RecipeEditor::action, ByteBufCodecs.STRING_UTF8, RecipeEditor::id, ByteBufCodecs.BOOL, RecipeEditor::shapeless, RecipeEditor::new);
        @Override public Type<RecipeEditor> type() { return TYPE; }
    }

    /** S2C: recetas quitadas y creadas. */
    public record RecipeEditorState(List<String> removed, List<String> added) implements CustomPacketPayload {
        public static final Type<RecipeEditorState> TYPE = new Type<>(QolSkills.id("recipe_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RecipeEditorState> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), RecipeEditorState::removed,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), RecipeEditorState::added, RecipeEditorState::new);
        @Override public Type<RecipeEditorState> type() { return TYPE; }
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
        r.playToClient(HeartPulse.TYPE, HeartPulse.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.qolskills.client.GearClient.pulse(p)));
        r.playToServer(TableColor.TYPE, TableColor.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
            if (p.kind() == 0) com.qolskills.gear.Glints.setNameColor(sp, p.rgb()); else com.qolskills.gear.Glints.setGlint(sp, p.rgb());
        }));
        r.playToServer(GiveUp.TYPE, GiveUp.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) com.qolskills.revive.Revive.giveUp(sp);
        }));
        r.playToClient(Downed.TYPE, Downed.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.qolskills.client.CorpseClient.downed(p.on())));
        r.playToClient(CorpseOpen.TYPE, CorpseOpen.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.qolskills.client.CorpseClient.open(p)));
        r.playToServer(CorpseTransfer.TYPE, CorpseTransfer.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) com.qolskills.revive.Revive.transfer(sp, p.entity());
        }));
        r.playToClient(CapeSync.TYPE, CapeSync.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.qolskills.client.CapeClient.set(p.player(), p.hash())));
        r.playToClient(SkinRefresh.TYPE, SkinRefresh.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.qolskills.client.CapeClient.refreshSkin(p.player())));
        r.playToServer(Hug.TYPE, Hug.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) com.qolskills.sleep.Sleep.hug(sp, p.on());
        }));
        r.playToClient(HugSync.TYPE, HugSync.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.qolskills.client.BedClient.hug(p.entity(), p.on())));
        r.playToClient(CanvasOpen.TYPE, CanvasOpen.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.qolskills.client.CanvasClient.open(p.entity())));
        r.playToClient(ImageGone.TYPE, ImageGone.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.qolskills.client.CanvasClient.forget(p.hash())));
        r.playToClient(ImageData.TYPE, ImageData.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.qolskills.client.CanvasClient.data(p)));
        r.playToServer(CanvasEdit.TYPE, CanvasEdit.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) com.qolskills.gear.Canvases.edit(sp, p.entity(), p.w(), p.h(), p.filter(), p.fit(), (p.style() & (1 << 24)) != 0 ? -1 : p.style() & 0xFFFFFF, (p.style() & (1 << 25)) != 0);
        }));
        r.playToServer(CanvasUpload.TYPE, CanvasUpload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) com.qolskills.gear.Canvases.upload(sp, p.entity(), p.hash(), p.idx(), p.total(), p.data());
        }));
        r.playToServer(ImageRequest.TYPE, ImageRequest.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) com.qolskills.gear.Canvases.request(sp, p.hash());
        }));
        r.playToClient(PetOpen.TYPE, PetOpen.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.qolskills.client.PetScreen.open(p)));
        r.playToServer(PetEdit.TYPE, PetEdit.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
            switch (p.action()) {
                case 0 -> com.qolskills.pets.Pets.edit(sp, p.entity(), p.name(), p.collar(), p.nameColor());
                case 1 -> com.qolskills.pets.Pets.releaseById(sp, p.entity());
                case 2 -> com.qolskills.pets.Pets.inventory(sp, p.entity());
                case 3, 4 -> com.qolskills.pets.Pets.sit(sp, p.entity(), p.action() == 3);
                default -> {}
            }
        }));
        r.playToServer(RecipeEditor.TYPE, RecipeEditor.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) com.qolskills.recipes.RecipeEdits.action(sp, p.action(), p.id(), p.shapeless());
        }));
        r.playToClient(RecipeEditorState.TYPE, RecipeEditorState.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.qolskills.client.RecipeEditorScreen.state(p)));
        r.playToServer(Trade.TYPE, Trade.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) QuickTrade.trade(sp, p.idx());
        }));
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
