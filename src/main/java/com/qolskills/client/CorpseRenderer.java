package com.qolskills.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.qolskills.revive.Corpse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/** Cuerpo tumbado boca arriba con la skin de su dueño. */
public class CorpseRenderer extends EntityRenderer<Corpse> {
    private final PlayerModel<Player> wide, slim;

    public CorpseRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        wide = new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false);
        slim = new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        shadowRadius = 0.5f;
    }

    private PlayerSkin skin(Corpse c) {
        var id = c.owner().orElse(null);
        if (id == null) return DefaultPlayerSkin.get(java.util.UUID.nameUUIDFromBytes(new byte[0]));
        var conn = Minecraft.getInstance().getConnection();
        var info = conn == null ? null : conn.getPlayerInfo(id);
        return info != null ? info.getSkin() : DefaultPlayerSkin.get(id);
    }

    @Override
    public void render(Corpse c, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        PlayerSkin skin = skin(c);
        PlayerModel<Player> m = skin.model() == PlayerSkin.Model.SLIM ? slim : wide;
        m.setAllVisible(true);
        m.young = false;
        m.crouching = false;
        m.riding = false;
        m.attackTime = 0;
        for (var part : new net.minecraft.client.model.geom.ModelPart[]{m.head, m.hat, m.body, m.jacket, m.rightArm, m.rightSleeve,
                m.leftArm, m.leftSleeve, m.rightLeg, m.rightPants, m.leftLeg, m.leftPants}) part.resetPose();
        m.rightArm.zRot = 0.25f;  m.rightSleeve.zRot = 0.25f;
        m.leftArm.zRot = -0.25f;  m.leftSleeve.zRot = -0.25f;
        m.rightLeg.zRot = 0.08f;  m.rightPants.zRot = 0.08f;
        m.leftLeg.zRot = -0.08f;  m.leftPants.zRot = -0.08f;
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180f - c.getYRot()));
        ps.translate(0, 0.13, 0);
        ps.mulPose(Axis.XP.rotationDegrees(-90f));   // tumbado boca arriba
        ps.translate(0, -0.9, 0);
        ps.scale(-0.9375f, -0.9375f, 0.9375f);
        ps.translate(0, -1.501, 0);
        m.renderToBuffer(ps, buf.getBuffer(RenderType.entityTranslucent(skin.texture())), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        ps.popPose();
        super.render(c, yaw, pt, ps, buf, light);
    }

    @Override
    public ResourceLocation getTextureLocation(Corpse c) { return skin(c).texture(); }
}
