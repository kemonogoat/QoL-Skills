package com.qolskills.social;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** /tpa <jugador>, /tpaccept [jugador], /tpdeny [jugador], /tpacancel. Las peticiones caducan a los 60 s. */
public final class Tpa {
    private record Req(UUID from, UUID to, long expires) {}

    private static final int EXPIRE = 60 * 20;
    private static final List<Req> REQS = new ArrayList<>();

    private Tpa() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> commands(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            long now = e.getServer().getTickCount();
            if (now % 20 != 0) return;
            REQS.removeIf(r -> {
                if (r.expires() > now) return false;
                ServerPlayer f = e.getServer().getPlayerList().getPlayer(r.from());
                if (f != null) f.sendSystemMessage(Component.translatable("qolskills.tpa.expired").withStyle(ChatFormatting.GRAY));
                return true;
            });
        });
    }

    private static void commands(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("tpa")
                .then(Commands.literal("on").executes(c -> toggle(c, true)))
                .then(Commands.literal("off").executes(c -> toggle(c, false)))
                .then(Commands.literal("toggle").executes(c -> toggle(c, !accepts(c.getSource().getPlayerOrException()))))
                .then(Commands.argument("player", EntityArgument.player()).executes(Tpa::request)));
        d.register(Commands.literal("tpaccept").executes(c -> answer(c, null, true))
                .then(Commands.argument("player", EntityArgument.player()).executes(c -> answer(c, EntityArgument.getPlayer(c, "player"), true))));
        d.register(Commands.literal("tpdeny").executes(c -> answer(c, null, false))
                .then(Commands.argument("player", EntityArgument.player()).executes(c -> answer(c, EntityArgument.getPlayer(c, "player"), false))));
        d.register(Commands.literal("tpacancel").executes(Tpa::cancel));
    }

    private static MutableComponent button(String key, String cmd, ChatFormatting col) {
        return Component.literal("[").append(Component.translatable(key)).append("]").withStyle(s -> s.withColor(col).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, cmd))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(cmd))));
    }

    /** ¿Acepta solicitudes? (/tpa off para que no te manden; se guarda con el jugador). */
    static boolean accepts(ServerPlayer p) { return !Skins.data(p).getBoolean("tpaOff"); }

    private static int toggle(CommandContext<CommandSourceStack> c, boolean on) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Skins.data(p).putBoolean("tpaOff", !on);
        if (!on) REQS.removeIf(r -> r.to().equals(p.getUUID()));
        p.sendSystemMessage(Component.translatable(on ? "qolskills.tpa.on" : "qolskills.tpa.off").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY)
                .append(" ").append(button(on ? "qolskills.tpa.turn_off" : "qolskills.tpa.turn_on", on ? "/tpa off" : "/tpa on", ChatFormatting.GRAY)));
        return 1;
    }

    private static int request(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer from = c.getSource().getPlayerOrException(), to = EntityArgument.getPlayer(c, "player");
        if (from == to) {
            c.getSource().sendFailure(Component.translatable("qolskills.tpa.self"));
            return 0;
        }
        if (!accepts(to)) {
            c.getSource().sendFailure(Component.translatable("qolskills.tpa.blocked", to.getDisplayName()));
            return 0;
        }
        REQS.removeIf(r -> r.from().equals(from.getUUID()));   // una petición a la vez
        REQS.add(new Req(from.getUUID(), to.getUUID(), from.server.getTickCount() + EXPIRE));
        from.sendSystemMessage(Component.translatable("qolskills.tpa.sent", to.getDisplayName()).withStyle(ChatFormatting.YELLOW)
                .append(" ").append(button("qolskills.tpa.cancel", "/tpacancel", ChatFormatting.GRAY)));
        String n = from.getGameProfile().getName();
        to.sendSystemMessage(Component.translatable("qolskills.tpa.incoming", from.getDisplayName()).withStyle(ChatFormatting.YELLOW)
                .append(" ").append(button("qolskills.tpa.accept", "/tpaccept " + n, ChatFormatting.GREEN))
                .append(" ").append(button("qolskills.tpa.deny", "/tpdeny " + n, ChatFormatting.RED)));
        to.playNotifySound(SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8f, 1.6f);
        return 1;
    }

    private static int answer(CommandContext<CommandSourceStack> c, ServerPlayer who, boolean accept) throws CommandSyntaxException {
        ServerPlayer to = c.getSource().getPlayerOrException();
        long now = to.server.getTickCount();
        Req req = null;
        for (int i = REQS.size() - 1; i >= 0; i--) {   // la más reciente
            Req r = REQS.get(i);
            if (r.to().equals(to.getUUID()) && r.expires() > now && (who == null || r.from().equals(who.getUUID()))) { req = r; break; }
        }
        if (req == null) {
            c.getSource().sendFailure(Component.translatable("qolskills.tpa.none"));
            return 0;
        }
        REQS.remove(req);
        ServerPlayer from = to.server.getPlayerList().getPlayer(req.from());
        if (from == null) {
            c.getSource().sendFailure(Component.translatable("qolskills.tpa.none"));
            return 0;
        }
        if (!accept) {
            to.sendSystemMessage(Component.translatable("qolskills.tpa.denied_you", from.getDisplayName()).withStyle(ChatFormatting.GRAY));
            from.sendSystemMessage(Component.translatable("qolskills.tpa.denied", to.getDisplayName()).withStyle(ChatFormatting.RED));
            return 1;
        }
        if (com.qolskills.revive.Revive.downed(from)) {
            c.getSource().sendFailure(Component.translatable("qolskills.tpa.downed", from.getDisplayName()));
            return 0;
        }
        from.stopRiding();
        from.teleportTo(to.serverLevel(), to.getX(), to.getY(), to.getZ(), to.getYRot(), to.getXRot());
        from.level().playSound(null, from.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.2f);
        to.sendSystemMessage(Component.translatable("qolskills.tpa.accepted_you", from.getDisplayName()).withStyle(ChatFormatting.GREEN));
        from.sendSystemMessage(Component.translatable("qolskills.tpa.accepted", to.getDisplayName()).withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static int cancel(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer from = c.getSource().getPlayerOrException();
        List<Req> mine = REQS.stream().filter(r -> r.from().equals(from.getUUID())).toList();
        if (mine.isEmpty()) {
            c.getSource().sendFailure(Component.translatable("qolskills.tpa.nothing"));
            return 0;
        }
        REQS.removeAll(mine);
        for (Req r : mine) {
            ServerPlayer to = from.server.getPlayerList().getPlayer(r.to());
            if (to != null) to.sendSystemMessage(Component.translatable("qolskills.tpa.cancelled_you", from.getDisplayName()).withStyle(ChatFormatting.GRAY));
        }
        from.sendSystemMessage(Component.translatable("qolskills.tpa.cancelled").withStyle(ChatFormatting.GRAY));
        return 1;
    }
}
