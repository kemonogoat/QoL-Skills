package com.qolskills.social;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.qolskills.Net;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * /capa <nombre> (o /cape): equiparte cualquier capa oficial de Minecraft; /capa quitar para quitarla.
 * Solo cosmético: la ven los jugadores que tienen el mod. La textura se descarga de textures.minecraft.net.
 */
public final class Capes {
    public static final Map<String, String> CAPES = new LinkedHashMap<>();

    static {
        CAPES.put("migrator", "2340c0e03dd24a11b15a8b33c2a7e9e32abb2051b2481d0ba7defd635ca7a933");
        CAPES.put("vanilla", "f9a76537647989f9a0b6d001e320dac591c359e9e61a31f4ce11c88f207f0ad4");
        CAPES.put("minecon_2011", "953cac8b779fe41383e675ee2b86071a71658f2180f56fbce8aa315ea70e2ed6");
        CAPES.put("minecon_2012", "a2e8d97ec79100e90a75d369d1b3ba81273c4f82bc1b737e934eed4a854be1b6");
        CAPES.put("minecon_2013", "153b1a0dfcbae953cdeb6f2c2bf6bf79943239b1372780da44bcbb29273131da");
        CAPES.put("minecon_2015", "b0cc08840700447322d953a02b965f1d65a13a603bf64b17c803c21446fe1635");
        CAPES.put("minecon_2016", "e7dfea16dc83c97df01a12fabbd1216359c0cd0ea42f9999b6e97c584963e980");
        CAPES.put("cherry_blossom", "afd553b39358a24edfe3b8a9a939fa5fa4faa4d9a9c3d6af8eafb377fa05c2bb");
        CAPES.put("pan", "28de4a81688ad18b49e735a273e086c18f1e3966956123ccb574034c06f5d336");
        CAPES.put("common", "5ec930cdd2629c8771655c60eebeb867b4b6559b0e6d3bc71c40c96347fa03f0");
        CAPES.put("anniversary_15th", "cd9d82ab17fd92022dbd4a86cde4c382a7540e117fae7b9a2853658505a80625");
        CAPES.put("followers", "569b7f2a1d00d26f30efe3f9ab9ac817b1e6d35f4f3cfb0324ef2d328223d350");
        CAPES.put("purple_heart", "cb40a92e32b57fd732a00fc325e7afb00a7ca74936ad50d8e860152e482cfbde");
        CAPES.put("mojang", "5786fe99be377dfb6858859f926c4dbc995751e91cee373468c5fbf4865e7151");
        CAPES.put("mojang_studios", "9e507afc56359978a3eb3e32367042b853cddd0995d17d0da995662913fb00f7");
        CAPES.put("translator", "1bf91499701404e21bd46b0191d63239a4ef76ebde88d27e4d430ac211df681e");
        CAPES.put("mojira_moderator", "ae677f7d98ac70a533713518416df4452fe5700365c09cf45d0d156ea9396551");
        CAPES.put("realms_mapmaker", "17912790ff164b93196f08ba71d0e62129304776d0f347334f8a6eae509f8a56");
        CAPES.put("prismarine", "d8f8d13a1adf9636a16c31d47f3ecc9bb8d8533108aa5ad2a01b13b1a0c55eac");
        CAPES.put("birthday", "2056f2eebd759cce93460907186ef44e9192954ae12b227d817eb4b55627a7fc");
        CAPES.put("millionth_customer", "70efffaf86fe5bc089608d3cb297d3e276b9eb7a8f9f2fe6659c23a2d8b18edf");
        CAPES.put("scrolls", "3efadf6510961830f9fcc077f19b4daf286d502b5f5aafbd807c7bbffcaca245");
        CAPES.put("founders", "99aba02ef05ec6aa4d42db8ee43796d6cd50e4b2954ab29f0caeb85f96bf52a1");
        CAPES.put("cobalt", "ca35c56efe71ed290385f4ab5346a1826b546a54d519e6a3ff01efa01acce81");
        CAPES.put("turtle", "5048ea61566353397247d2b7d946034de926b997d5e66c86483dfb1e031aee95");
        CAPES.put("mojang_classic", "8f120319222a9f4a104e2f5cb97b2cda93199a2ee9e1585cb8d09d6f687cb761");
        CAPES.put("yearn", "308b32a9e303155a0b4262f9e5483ad4a22e3412e84fe8385a0bdd73dc41fa89");
        CAPES.put("spade", "2e002d5e1758e79ba51d08d92a0f3a95119f2f435ae7704916507b6c565a7da8");
        CAPES.put("home", "1de21419009db483900da6298a1e6cbf9f1bc1523a0dcdc16263fab150693edd");
        CAPES.put("menace", "dbc21e222528e30dc88445314f7be6ff12d3aeebc3c192054fba7e3b3f8c77b1");
        CAPES.put("office", "5c29410057e32abec02d870ecb52ec25fb45ea81e785a7854ae8429d7236ca26");
        CAPES.put("mcc_15th", "56c35628fe1c4d59dd52561a3d03bfa4e1a76d397c8b9c476c2f77cb6aebb1df");
        CAPES.put("minecraft_experience", "7658c5025c77cfac7574aab3af94a46a8886e3b7722a895255fbf22ab8652434");
    }

    private Capes() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> {
            for (String root : new String[]{"capa", "cape"})
                e.getDispatcher().register(Commands.literal(root)
                        .then(Commands.literal("quitar").executes(c -> set(c, "")))
                        .then(Commands.literal("remove").executes(c -> set(c, "")))
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(CAPES.keySet(), b))
                                .executes(c -> set(c, StringArgumentType.getString(c, "name")))));
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {   // las capas de los demás para el que entra
                String h = hash(o);
                if (o != p && !h.isEmpty()) PacketDistributor.sendToPlayer(p, new Net.CapeSync(o.getUUID(), h));
            }
            String h = hash(p);
            if (!h.isEmpty()) PacketDistributor.sendToAllPlayers(new Net.CapeSync(p.getUUID(), h));
        });
    }

    private static String hash(ServerPlayer p) { return CAPES.getOrDefault(Skins.data(p).getString("Cape"), ""); }

    private static int set(CommandContext<CommandSourceStack> c, String name) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (!name.isEmpty() && !CAPES.containsKey(name)) {
            c.getSource().sendFailure(Component.translatable("qolskills.cape.unknown", name));
            return 0;
        }
        if (name.isEmpty()) Skins.data(p).remove("Cape");
        else Skins.data(p).putString("Cape", name);
        PacketDistributor.sendToAllPlayers(new Net.CapeSync(p.getUUID(), hash(p)));
        p.sendSystemMessage((name.isEmpty() ? Component.translatable("qolskills.cape.removed") : Component.translatable("qolskills.cape.set", name))
                .withStyle(ChatFormatting.GREEN));
        return 1;
    }
}
