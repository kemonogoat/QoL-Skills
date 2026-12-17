package com.qolskills;

import com.qolskills.client.ClientUI;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

@Mod(QolSkills.MODID)
public class QolSkills {
    public static final String MODID = "qolskills";
    public static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MODID);

    /** Inventario cosmético del jugador (4 piezas + flags de visibilidad). Se copia al morir (si keepInventory). */
    public static final Supplier<AttachmentType<CosmeticData>> DATA = ATTACHMENTS.register("data",
            () -> AttachmentType.serializable(() -> new CosmeticData()).copyOnDeath().build());

    /** Niveles de las habilidades (se conservan siempre al morir). */
    public static final Supplier<AttachmentType<com.qolskills.skills.SkillData>> SKILLS = ATTACHMENTS.register("skills",
            () -> AttachmentType.serializable(() -> new com.qolskills.skills.SkillData()).copyOnDeath().build());

    private static final DeferredRegister<net.minecraft.world.item.ArmorMaterial> MATERIALS =
            DeferredRegister.create(net.minecraft.core.registries.Registries.ARMOR_MATERIAL, MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);

    /** Respirador (placeholder copiado de Thin Air - Relived, MIT): protege del aire enrarecido. Va en el casco o en el casco secundario. */
    public static final net.minecraft.core.Holder<net.minecraft.world.item.ArmorMaterial> RESPIRATOR_MAT = MATERIALS.register("respirator",
            () -> new net.minecraft.world.item.ArmorMaterial(
                    java.util.Map.of(net.minecraft.world.item.ArmorItem.Type.HELMET, 0, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, 0,
                            net.minecraft.world.item.ArmorItem.Type.LEGGINGS, 0, net.minecraft.world.item.ArmorItem.Type.BOOTS, 0,
                            net.minecraft.world.item.ArmorItem.Type.BODY, 0),
                    10, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER,
                    () -> net.minecraft.world.item.crafting.Ingredient.of(net.minecraft.world.item.Items.PAPER),
                    java.util.List.of(new net.minecraft.world.item.ArmorMaterial.Layer(id("respirator"))), 0f, 0f));
    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.ArmorItem> RESPIRATOR = ITEMS.register("respirator",
            () -> new net.minecraft.world.item.ArmorItem(RESPIRATOR_MAT, net.minecraft.world.item.ArmorItem.Type.HELMET,
                    new net.minecraft.world.item.Item.Properties().stacksTo(1)));

    public QolSkills(IEventBus modBus, ModContainer container) {
        ATTACHMENTS.register(modBus);
        MATERIALS.register(modBus);
        ITEMS.register(modBus);
        com.qolskills.gear.Gear.register(modBus);
        com.qolskills.storage.Storage.register(modBus);
        Stacking.register(modBus);
        com.qolskills.revive.Revive.register(modBus);
        com.qolskills.gear.Tiers.register(modBus);
        com.qolskills.world.Timber.register(modBus);
        com.qolskills.gear.Canvases.register(modBus);
        com.qolskills.pets.Pets.register(modBus);
        com.qolskills.recipes.RecipeEdits.register(modBus);
        com.qolskills.social.Tpa.register();
        com.qolskills.social.ChatExtras.register();
        com.qolskills.world.Wildlife.register();
        com.qolskills.gear.Glints.register(modBus);
        com.qolskills.social.Skins.register();
        com.qolskills.social.Capes.register();
        com.qolskills.social.TabHealth.register();
        com.qolskills.sleep.Sleep.register();
        com.qolskills.skills.Altitude.register();
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        container.registerConfig(ModConfig.Type.SERVER, com.qolskills.skills.SkillConfig.SPEC);
        modBus.addListener((net.neoforged.fml.event.config.ModConfigEvent.Loading e) -> com.qolskills.skills.Requirements.reload());
        modBus.addListener((net.neoforged.fml.event.config.ModConfigEvent.Reloading e) -> com.qolskills.skills.Requirements.reload());
        com.qolskills.skills.SkillEvents.register();
        modBus.addListener(Net::register);
        ServerEvents.register();
        if (FMLEnvironment.dist.isClient()) { ClientUI.init(); com.qolskills.client.SkillsClient.init(modBus, container); }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
