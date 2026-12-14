package com.qolskills.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.qolskills.CosmeticData;
import com.qolskills.gear.CanvasItem;
import com.qolskills.gear.Curios;
import com.qolskills.gear.Gear;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Cuadro en la cabeza (o en el slot de cabeza de Curios): su imagen tapando la cara, ajustada a 1x1. */
public class FaceLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public FaceLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> p) { super(p); }

    static void addLayers(EntityRenderersEvent.AddLayers e) {
        for (PlayerSkin.Model m : e.getSkins()) {
            if (e.getSkin(m) instanceof PlayerRenderer r) r.addLayer(new FaceLayer(r));
        }
    }

    private static CompoundTag sign(AbstractClientPlayer p) {
        ItemStack head = CosmeticData.visible(p, EquipmentSlot.HEAD, p.getItemBySlot(EquipmentSlot.HEAD));
        CompoundTag t = head.is(Gear.CANVAS.get()) ? CanvasItem.saved(head) : null;
        if (t == null) t = CanvasItem.saved(Curios.find(p, s -> s.is(Gear.CANVAS.get()) && CanvasItem.saved(s) != null));
        return t;
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float limb, float limbAmt, float pt, float age, float yaw, float pitch) {
        if (p.isInvisible()) return;
        CompoundTag t = sign(p);
        if (t == null) return;
        ps.pushPose();
        getParentModel().getHead().translateAndRotate(ps);
        ps.scale(1f, -1f, -1f);                  // ahora +Y arriba y +Z hacia delante de la cara
        ps.translate(0, 4 / 16f, 5 / 16f + 0.01f);   // centro de la cara, por delante del casco
        CanvasRenderer.board(ps, buf, light, 1, 1, t.contains("Frame") ? t.getInt("Frame") : -1, t.getString("Image"), t.getInt("Filter"), 3);
        ps.popPose();
    }
}
