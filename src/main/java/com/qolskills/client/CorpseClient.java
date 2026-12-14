package com.qolskills.client;

import com.qolskills.Net;
import com.qolskills.revive.Revive;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Pose;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Cliente del sistema de derribo y cadáveres. */
public final class CorpseClient {
    private CorpseClient() {}

    static void register(IEventBus modBus) {
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent e) ->
                e.register(com.qolskills.recipes.RecipeEdits.MENU.get(), RecipeEditorScreen::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerEntityRenderer(Revive.CORPSE.get(), CorpseRenderer::new);
            e.registerEntityRenderer(com.qolskills.gear.Canvases.CANVAS.get(), CanvasRenderer::new);
        });
    }

    static {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ScreenEvent.Init.Post e) -> {
            if (!(e.getScreen() instanceof net.minecraft.client.gui.screens.PauseScreen) || !Revive.clientDowned) return;
            var s = e.getScreen();
            e.addListener(new Ui.Btn(s.width / 2 - 60, 8, 120, 20, net.minecraft.network.chat.Component.translatable("qolskills.revive.give_up"), () -> {
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.qolskills.Net.GiveUp(true));
                net.minecraft.client.Minecraft.getInstance().setScreen(null);
            }).danger());
        });
    }

    public static void downed(boolean on) {
        Revive.clientDowned = on;
        var p = Minecraft.getInstance().player;
        if (p != null) p.setForcedPose(on ? Pose.SWIMMING : null);
    }

    public static void open(Net.CorpseOpen msg) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof CorpseScreen cs && cs.entity == msg.entity()) cs.update(msg.items());
        else mc.setScreen(new CorpseScreen(msg.entity(), msg.name(), msg.items()));
    }
}
