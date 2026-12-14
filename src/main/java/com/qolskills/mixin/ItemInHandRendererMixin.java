package com.qolskills.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Escudo más abajo en primera persona (como Low Shield) para que no tape tanto. */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"))
    private void qolskills$lowShieldPush(AbstractClientPlayer p, float pt, float pitch, InteractionHand hand, float swing, ItemStack st,
                                         float equip, PoseStack ps, MultiBufferSource buf, int light, CallbackInfo ci) {
        ps.pushPose();
        if (st.getItem() instanceof ShieldItem) ps.translate(0, -0.13, 0);
    }

    @Inject(method = "renderArmWithItem", at = @At("RETURN"))
    private void qolskills$lowShieldPop(AbstractClientPlayer p, float pt, float pitch, InteractionHand hand, float swing, ItemStack st,
                                        float equip, PoseStack ps, MultiBufferSource buf, int light, CallbackInfo ci) {
        ps.popPose();
    }
}
