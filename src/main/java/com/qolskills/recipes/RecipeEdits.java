package com.qolskills.recipes;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.qolskills.Net;
import com.qolskills.QolSkills;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundUpdateRecipesPacket;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Editor de recetas del servidor (solo operadores): quitar cualquier receta o crear recetas de mesa de crafteo desde
 * una interfaz. Se guarda en <mundo>/qolskills_recipes.json, se aplica al momento a todo el servidor (y a JEI) y se
 * vuelve a aplicar tras cada /reload y al arrancar.
 */
public final class RecipeEdits {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, QolSkills.MODID);
    public static final Supplier<MenuType<RecipeEditorMenu>> MENU = MENUS.register("recipe_editor",
            () -> new MenuType<>(RecipeEditorMenu::new, FeatureFlags.DEFAULT_FLAGS));

    private static final Set<ResourceLocation> REMOVED = new LinkedHashSet<>();
    private static final Map<ResourceLocation, JsonElement> ADDED = new LinkedHashMap<>();
    private static List<RecipeHolder<?>> original = List.of();
    private static WeakReference<RecipeManager> snapOf = new WeakReference<>(null);

    private RecipeEdits() {}

    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> { load(e.getServer()); apply(e.getServer(), false); });
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent e) -> {
            if (e.getPlayer() == null) apply(e.getPlayerList().getServer(), true);   // tras /reload
        });
    }

    private static Path file(MinecraftServer s) { return s.getWorldPath(LevelResource.ROOT).resolve("qolskills_recipes.json"); }

    private static void load(MinecraftServer s) {
        REMOVED.clear();
        ADDED.clear();
        try {
            Path f = file(s);
            if (!Files.exists(f)) return;
            JsonObject o = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
            for (JsonElement el : o.getAsJsonArray("removed")) REMOVED.add(ResourceLocation.parse(el.getAsString()));
            for (var en : o.getAsJsonObject("added").entrySet()) ADDED.put(ResourceLocation.parse(en.getKey()), en.getValue());
        } catch (Exception ex) {
            QolSkills.LOG.warn("No se pudo leer qolskills_recipes.json", ex);
        }
    }

    private static void save(MinecraftServer s) {
        JsonObject o = new JsonObject();
        var arr = new com.google.gson.JsonArray();
        for (ResourceLocation r : REMOVED) arr.add(r.toString());
        o.add("removed", arr);
        JsonObject add = new JsonObject();
        for (var en : ADDED.entrySet()) add.add(en.getKey().toString(), en.getValue());
        o.add("added", add);
        try {
            Files.writeString(file(s), new GsonBuilder().setPrettyPrinting().create().toJson(o));
        } catch (Exception ex) {
            QolSkills.LOG.warn("No se pudo guardar qolskills_recipes.json", ex);
        }
    }

    /** Recalcula las recetas (originales del datapack - quitadas + añadidas) y las manda a todos. */
    private static void apply(MinecraftServer s, boolean sync) {
        RecipeManager rm = s.getRecipeManager();
        if (snapOf.get() != rm) {   // datapacks recargados: nueva base
            original = new ArrayList<>(rm.getRecipes());
            snapOf = new WeakReference<>(rm);
        }
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, s.registryAccess());
        List<RecipeHolder<?>> out = new ArrayList<>();
        for (RecipeHolder<?> h : original) if (!REMOVED.contains(h.id()) && !ADDED.containsKey(h.id())) out.add(h);
        for (var en : ADDED.entrySet()) {
            Recipe.CODEC.parse(ops, en.getValue()).resultOrPartial(err -> QolSkills.LOG.warn("Receta {} inválida: {}", en.getKey(), err))
                    .ifPresent(r -> out.add(new RecipeHolder<>(en.getKey(), r)));
        }
        rm.replaceRecipes(out);
        if (sync) {
            var pkt = new ClientboundUpdateRecipesPacket(rm.getOrderedRecipes());
            for (ServerPlayer p : s.getPlayerList().getPlayers()) p.connection.send(pkt);
        }
    }

    // ------------------------------------------------------------ acciones (desde el cliente)

    /** 0 abrir, 1 guardar la rejilla como receta, 2 quitar receta id, 3 restaurar/borrar id. */
    public static void action(ServerPlayer p, int action, String id, boolean shapeless) {
        if (!p.hasPermissions(2)) {
            p.displayClientMessage(Component.translatable("qolskills.recipes.no_perm").withStyle(ChatFormatting.RED), true);
            return;
        }
        MinecraftServer s = p.server;
        switch (action) {
            case 0 -> {
                p.openMenu(new SimpleMenuProvider((cid, inv, pl) -> new RecipeEditorMenu(cid, inv, new net.minecraft.world.SimpleContainer(10)),
                        Component.translatable("qolskills.recipes.title")));
                state(p);
                return;
            }
            case 1 -> {
                if (!(p.containerMenu instanceof RecipeEditorMenu m)) return;
                Recipe<?> r = build(m, shapeless);
                if (r == null) {
                    p.displayClientMessage(Component.translatable("qolskills.recipes.incomplete").withStyle(ChatFormatting.RED), true);
                    return;
                }
                ResourceLocation rid = QolSkills.id("custom/" + Long.toString(System.currentTimeMillis(), 36));
                ADDED.put(rid, Recipe.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE, s.registryAccess()), r).getOrThrow());
                p.displayClientMessage(Component.translatable("qolskills.recipes.added").withStyle(ChatFormatting.GREEN), true);
            }
            case 2 -> {
                ResourceLocation rid = ResourceLocation.tryParse(id);
                if (rid == null) return;
                if (ADDED.remove(rid) == null) REMOVED.add(rid);
            }
            case 3 -> {
                ResourceLocation rid = ResourceLocation.tryParse(id);
                if (rid == null) return;
                if (!REMOVED.remove(rid)) ADDED.remove(rid);
            }
            default -> { return; }
        }
        save(s);
        apply(s, true);
        for (ServerPlayer o : s.getPlayerList().getPlayers()) if (o.containerMenu instanceof RecipeEditorMenu) state(o);
    }

    private static void state(ServerPlayer p) {
        List<String> rem = new ArrayList<>(), add = new ArrayList<>();
        for (ResourceLocation r : REMOVED) rem.add(r.toString());
        for (ResourceLocation r : ADDED.keySet()) add.add(r.toString());
        PacketDistributor.sendToPlayer(p, new Net.RecipeEditorState(rem, add));
    }

    private static Recipe<?> build(RecipeEditorMenu m, boolean shapeless) {
        ItemStack result = m.grid.getItem(9).copy();
        if (result.isEmpty()) return null;
        if (shapeless) {
            NonNullList<Ingredient> ings = NonNullList.create();
            for (int i = 0; i < 9; i++) if (!m.grid.getItem(i).isEmpty()) ings.add(Ingredient.of(m.grid.getItem(i).getItem()));
            if (ings.isEmpty()) return null;
            return new ShapelessRecipe("", CraftingBookCategory.MISC, result, ings);
        }
        int r0 = 3, r1 = -1, c0 = 3, c1 = -1;
        for (int i = 0; i < 9; i++)
            if (!m.grid.getItem(i).isEmpty()) {
                int r = i / 3, c = i % 3;
                r0 = Math.min(r0, r); r1 = Math.max(r1, r); c0 = Math.min(c0, c); c1 = Math.max(c1, c);
            }
        if (r1 < 0) return null;
        Map<net.minecraft.world.item.Item, Character> keys = new HashMap<>();
        Map<Character, Ingredient> key = new LinkedHashMap<>();
        List<String> pattern = new ArrayList<>();
        for (int r = r0; r <= r1; r++) {
            StringBuilder row = new StringBuilder();
            for (int c = c0; c <= c1; c++) {
                ItemStack st = m.grid.getItem(r * 3 + c);
                if (st.isEmpty()) { row.append(' '); continue; }
                Character ch = keys.get(st.getItem());
                if (ch == null) {
                    ch = (char) ('A' + keys.size());
                    keys.put(st.getItem(), ch);
                    key.put(ch, Ingredient.of(st.getItem()));
                }
                row.append(ch);
            }
            pattern.add(row.toString());
        }
        return new ShapedRecipe("", CraftingBookCategory.MISC, ShapedRecipePattern.of(key, pattern), result);
    }
}
