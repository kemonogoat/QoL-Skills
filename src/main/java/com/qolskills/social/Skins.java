package com.qolskills.social;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.properties.Property;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.qolskills.Net;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * /skin set <nombre>: ponerte la skin de cualquier cuenta de Minecraft.
 * /skin refresh: volver a descargar tu skin (o la que elegiste) — sirve también en servidores no premium.
 * /skin reset: volver a la skin de tu propio nombre.
 * La skin elegida se guarda y se vuelve a poner al entrar.
 */
public final class Skins {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    private Skins() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("skin")
                .then(Commands.literal("set").then(Commands.argument("name", StringArgumentType.word()).executes(c -> set(c, StringArgumentType.getString(c, "name")))))
                .then(Commands.literal("refresh").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    String n = data(p).getString("SkinName");
                    return set(c, n.isEmpty() ? p.getGameProfile().getName() : n);
                }))
                .then(Commands.literal("reset").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    data(p).remove("SkinName");
                    return set(c, p.getGameProfile().getName());
                }))));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            CompoundTag d = data(p);
            if (d.contains("SkinValue")) apply(p, d.getString("SkinValue"), d.getString("SkinSig"));
        });
    }

    /** Datos que sobreviven a la muerte (NeoForge copia PlayerPersisted). */
    static CompoundTag data(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        CompoundTag per = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!per.contains("qolskills")) per.put("qolskills", new CompoundTag());
        return per.getCompound("qolskills");
    }

    private static int set(CommandContext<CommandSourceStack> c, String name) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        p.sendSystemMessage(Component.translatable("qolskills.skin.loading", name).withStyle(ChatFormatting.GRAY));
        fetch(name).whenComplete((tex, err) -> p.server.execute(() -> {
            if (tex == null || p.hasDisconnected()) {
                p.sendSystemMessage(Component.translatable("qolskills.skin.fail", name).withStyle(ChatFormatting.RED));
                return;
            }
            CompoundTag d = data(p);
            if (!name.equalsIgnoreCase(p.getGameProfile().getName())) d.putString("SkinName", name);
            d.putString("SkinValue", tex.value());
            d.putString("SkinSig", tex.signature() == null ? "" : tex.signature());
            apply(p, tex.value(), tex.signature());
            p.sendSystemMessage(Component.translatable("qolskills.skin.done", name).withStyle(ChatFormatting.GREEN));
        }));
        return 1;
    }

    /** Descarga la propiedad "textures" (firmada) de una cuenta de Mojang. */
    private static CompletableFuture<Property> fetch(String name) {
        HttpRequest r1 = HttpRequest.newBuilder(URI.create("https://api.mojang.com/users/profiles/minecraft/" + name)).timeout(Duration.ofSeconds(10)).build();
        return HTTP.sendAsync(r1, HttpResponse.BodyHandlers.ofString()).thenCompose(res -> {
            if (res.statusCode() != 200) return CompletableFuture.completedFuture(null);
            String id = JsonParser.parseString(res.body()).getAsJsonObject().get("id").getAsString();
            HttpRequest r2 = HttpRequest.newBuilder(URI.create("https://sessionserver.mojang.com/session/minecraft/profile/" + id + "?unsigned=false"))
                    .timeout(Duration.ofSeconds(10)).build();
            return HTTP.sendAsync(r2, HttpResponse.BodyHandlers.ofString()).thenApply(r -> {
                if (r.statusCode() != 200) return null;
                for (var el : JsonParser.parseString(r.body()).getAsJsonObject().getAsJsonArray("properties")) {
                    JsonObject o = el.getAsJsonObject();
                    if (o.get("name").getAsString().equals("textures"))
                        return new Property("textures", o.get("value").getAsString(), o.has("signature") ? o.get("signature").getAsString() : null);
                }
                return null;
            });
        }).exceptionally(t -> null);
    }

    /** Cambia la skin en el perfil y se la reenvía a todos. */
    static void apply(ServerPlayer p, String value, String sig) {
        var props = p.getGameProfile().getProperties();
        props.removeAll("textures");
        props.put("textures", new Property("textures", value, sig == null || sig.isEmpty() ? null : sig));
        var list = p.server.getPlayerList();
        list.broadcastAll(new ClientboundPlayerInfoRemovePacket(List.of(p.getUUID())));
        list.broadcastAll(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(p)));
        PacketDistributor.sendToAllPlayers(new Net.SkinRefresh(p.getUUID()));
    }
}
