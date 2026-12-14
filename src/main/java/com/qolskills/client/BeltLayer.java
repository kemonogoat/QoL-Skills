package com.qolskills.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.qolskills.gear.Curios;
import com.qolskills.gear.Gear;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Farol (vanilla) o linterna colgados en el cinturón de Curios: se ven en la cadera izquierda. */
public class BeltLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public BeltLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> p) { super(p); }

    static void addLayers(EntityRenderersEvent.AddLayers e) {
        for (PlayerSkin.Model m : e.getSkins()) {
            if (e.getSkin(m) instanceof PlayerRenderer r) r.addLayer(new BeltLayer(r));
        }
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float limb, float limbAmt, float pt, float age, float yaw, float pitch) {
        if (p.isInvisible()) return;
        ItemStack st = Curios.find(p, s -> s.is(Items.LANTERN) || s.is(Items.SOUL_LANTERN) || s.is(Gear.FLASHLIGHT.get()));
        if (st.isEmpty()) return;
        ps.pushPose();
        getParentModel().body.translateAndRotate(ps);
        var mc = Minecraft.getInstance();
        if (st.is(Items.LANTERN) || st.is(Items.SOUL_LANTERN)) {
            // colgando del cinturón y balanceándose un poco al andar
            ps.translate(0.32, 0.60, -0.02);
            ps.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(limb * 0.6f) * 12f * limbAmt));
            ps.mulPose(Axis.XP.rotationDegrees(180));
            ps.scale(0.42f, 0.42f, 0.42f);
            ps.translate(-0.5, -1.0, -0.5);
            var state = (st.is(Items.LANTERN) ? Blocks.LANTERN : Blocks.SOUL_LANTERN).defaultBlockState().setValue(LanternBlock.HANGING, true);
            mc.getBlockRenderer().renderSingleBlock(state, ps, buf, (light & 0xFFFF0000) | (15 << 4), OverlayTexture.NO_OVERLAY);
        } else {
            ps.translate(0.30, 0.66, 0);
            ps.mulPose(Axis.XP.rotationDegrees(180));
            ps.mulPose(Axis.YP.rotationDegrees(90));
            ps.scale(0.45f, 0.45f, 0.45f);
            mc.getItemRenderer().renderStatic(st, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, ps, buf, p.level(), p.getId());
        }
        ps.popPose();
    }
}
