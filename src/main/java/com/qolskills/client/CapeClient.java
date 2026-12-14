package com.qolskills.client;

import com.qolskills.QolSkills;
import com.qolskills.mixin.AbstractClientPlayerAccessor;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.HttpTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

/** Capas cosméticas (/capa) y refresco de skins (/skin) en el cliente. */
public final class CapeClient {
    private static final Map<UUID, ResourceLocation> CAPES = new HashMap<>();

    private CapeClient() {}

    public static void set(UUID player, String hash) {
        if (hash.isEmpty()) { CAPES.remove(player); return; }
        ResourceLocation rl = QolSkills.id("capes/" + hash);
        var tm = Minecraft.getInstance().getTextureManager();
        if (tm.getTexture(rl, null) == null) {
            File cache = new File(Minecraft.getInstance().gameDirectory, "qolskills/capes/" + hash + ".png");
            tm.register(rl, new HttpTexture(cache, "https://textures.minecraft.net/texture/" + hash,
                    ResourceLocation.withDefaultNamespace("textures/entity/elytra.png"), false, null));
        }
        CAPES.put(player, rl);
    }

    /** Devuelve la skin con la capa elegida (si tiene). */
    public static PlayerSkin withCape(UUID player, PlayerSkin s) {
        ResourceLocation c = CAPES.get(player);
        return c == null ? s : new PlayerSkin(s.texture(), s.textureUrl(), c, c, s.model(), s.secure());
    }

    public static void refreshSkin(UUID player) {
        var lvl = Minecraft.getInstance().level;
        if (lvl == null) return;
        if (lvl.getPlayerByUUID(player) instanceof AbstractClientPlayer p) ((AbstractClientPlayerAccessor) p).qolskills$setPlayerInfo(null);
    }

    public static void clear() { CAPES.clear(); }
}
