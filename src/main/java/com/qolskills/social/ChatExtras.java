package com.qolskills.social;

import com.qolskills.gear.Canvases;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;

/**
 * Chat: emojis como en Discord (:fire:, :heart:, :skull:... con /emojis para verlos todos) e imágenes del portapapeles
 * (Ctrl+V en el chat) que salen como [imagen] y se abren en grande al hacer clic.
 */
public final class ChatExtras {
    private static final Pattern TOKEN = Pattern.compile(":([a-z0-9_+\\-]{1,32}):|\\[img:([0-9a-f]{12,40})]");

    private ChatExtras() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener((ServerChatEvent e) -> {
            Component out = format(e.getPlayer().server, e.getRawText());
            if (out != null) e.setMessage(out);
        });
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("emojis")
                .executes(c -> list(c.getSource(), 1))
                .then(Commands.argument("page", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1))
                        .executes(c -> list(c.getSource(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "page"))))));
    }

    private static final int PER_PAGE = 240;

    private static int list(net.minecraft.commands.CommandSourceStack src, int page) {
        int pages = Math.max(1, (Emojis.MAIN.size() + PER_PAGE - 1) / PER_PAGE);
        final int pg = Math.min(page, pages);
        MutableComponent list = Component.translatable("qolskills.emoji.list", pg, pages).withStyle(ChatFormatting.GOLD).append("\n");
        for (int i = (pg - 1) * PER_PAGE; i < Math.min(Emojis.MAIN.size(), pg * PER_PAGE); i++) {
            String n = ":" + Emojis.MAIN.get(i) + ":";
            list.append(Emojis.glyph(i).withStyle(s -> s.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, n))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(n)))));
        }
        if (pg < pages) list.append("\n").append(Component.literal("[" + (pg + 1) + " »]").withStyle(s -> s.withColor(0x55C8FF)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/emojis " + (pg + 1)))));
        src.sendSystemMessage(list);
        return 1;
    }

    /** Para /msg, /tell, /w, /me, /say...: los mismos emojis e imágenes (decorador de chat del servidor). */
    public static net.minecraft.network.chat.ChatDecorator wrap(MinecraftServer s, net.minecraft.network.chat.ChatDecorator d) {
        return (player, msg) -> {
            Component c = d.decorate(player, msg);
            Component f = format(s, c.getString());
            return f != null ? f : c;
        };
    }

    /** El mensaje con emojis e imágenes, o null si no tiene ninguno. */
    static Component format(MinecraftServer s, String raw) {
        Matcher m = TOKEN.matcher(raw);
        MutableComponent out = Component.empty();
        int last = 0;
        boolean any = false;
        while (m.find()) {
            Component part = null;
            if (m.group(1) != null) {
                Integer i = Emojis.INDEX.get(m.group(1));
                if (i != null) part = Emojis.glyph(i).withStyle(st -> st.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(m.group(0)))));
            } else {
                String hash = Canvases.resolve(s, m.group(2));
                if (hash != null) part = Component.literal("[").append(Component.translatable("qolskills.chat.image")).append("]")
                        .withStyle(st -> st.withColor(0x55C8FF).withUnderlined(true)
                                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/qolimg " + hash))
                                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("qolskills.chat.image.hover"))));
            }
            if (part == null) continue;
            if (m.start() > last) out.append(raw.substring(last, m.start()));
            out.append(part);
            last = m.end();
            any = true;
        }
        if (!any) return null;
        if (last < raw.length()) out.append(raw.substring(last));
        return out;
    }
}
