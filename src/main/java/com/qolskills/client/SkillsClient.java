package com.qolskills.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.qolskills.QolSkills;
import com.qolskills.skills.Requirements;
import com.qolskills.skills.Skill;
import com.qolskills.skills.SkillData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Cliente de las habilidades: tecla, tooltips de requisitos y la barra de stamina. */
public final class SkillsClient {
    public static final KeyMapping KEY = new KeyMapping("key.qolskills.skills", InputConstants.Type.KEYSYM,
            InputConstants.KEY_K, "key.categories.qolskills");
    /** Mantener para agarrarse a la pared (en el aire, tocando una pared). */
    public static final KeyMapping GRAB = new KeyMapping("key.qolskills.grab", InputConstants.Type.KEYSYM,
            InputConstants.KEY_SPACE, "key.categories.qolskills");
    public static final KeyMapping DASH = new KeyMapping("key.qolskills.dash", InputConstants.Type.KEYSYM,
            InputConstants.KEY_LALT, "key.categories.qolskills");

    private SkillsClient() {}

    public static void init(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, HudConfig.SPEC);
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                (net.neoforged.neoforge.client.gui.IConfigScreenFactory) net.neoforged.neoforge.client.gui.ConfigurationScreen::new);
        Bars.register();
        DashFx.register();
        SortButtons.register();
        FoodTip.register(modBus);
        GearClient.register();
        CorpseClient.register(modBus);
        ScreenshotClipboard.register();
        ItemBorders.register();
        BedClient.register();
        JeiBridge.register();
        ChatImages.register();
        TableClient.register();
        NoRecipeBook.register();
        EmojiComplete.register();
        modBus.addListener(BeltLayer::addLayers);
        modBus.addListener(FaceLayer::addLayers);
        GlintTint.register(modBus);
        ModernGui.register(modBus);
        com.qolskills.storage.client.StorageClient.register(modBus);
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item e) -> e.register(
                (st, layer) -> layer == 0 ? 0xFF000000 | com.qolskills.gear.HeartCrystalItem.color(st) : -1, com.qolskills.gear.Gear.HEART_CRYSTAL.get()));
        modBus.addListener((RegisterKeyMappingsEvent e) -> { e.register(KEY); e.register(GRAB); e.register(DASH); });
        modBus.addListener((RegisterGuiLayersEvent e) -> {
            e.registerAbove(VanillaGuiLayers.FOOD_LEVEL, QolSkills.id("stamina"), Stamina::render);
            e.registerAbove(VanillaGuiLayers.HOTBAR, QolSkills.id("hud"), Hud::render);
        });
        KeysScreen.hook();
        NeoForge.EVENT_BUS.addListener(SkillsClient::tick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingEvent.LivingJumpEvent e) -> {
            if (e.getEntity() == Minecraft.getInstance().player) Stamina.jumped();
        });
        NeoForge.EVENT_BUS.addListener(SkillsClient::tooltip);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn e) -> { Stamina.reset(); CapeClient.clear(); CanvasClient.clear(); PetClient.clear(); com.qolskills.revive.Revive.clientDowned = false; });
    }

    private static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        Stamina.tick(mc);
        DynLights.tick(mc);
        while (KEY.consumeClick()) if (mc.player != null && mc.screen == null) mc.setScreen(new SkillsScreen(null));
    }

    /** "Requiere: Ataque 15" en verde si lo tienes, en rojo si no. */
    private static void tooltip(ItemTooltipEvent e) {
        var req = Requirements.of(e.getItemStack());
        if (req.isEmpty() || e.getEntity() == null) return;
        SkillData d = SkillData.get(e.getEntity());
        e.getToolTip().add(Component.translatable("qolskills.requires").withStyle(ChatFormatting.GRAY));
        for (var n : req) {
            boolean ok = d.has(n) || e.getEntity().isCreative();
            e.getToolTip().add(Component.literal("  ").append(Requirements.name(n)).withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
    }
}
