package com.qolskills.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.qolskills.client.GlintTint;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Brillo de encantamiento con color: recuerda qué objeto se pinta y cambia el buffer del brillo. */
@Mixin(ItemRenderer.class)
public abstract class ItemRendererMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void qolskills$start(ItemStack st, ItemDisplayContext ctx, boolean left, PoseStack pose, MultiBufferSource buf, int light, int overlay, BakedModel m, CallbackInfo ci) {
        GlintTint.CURRENT.set(st);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void qolskills$end(ItemStack st, ItemDisplayContext ctx, boolean left, PoseStack pose, MultiBufferSource buf, int light, int overlay, BakedModel m, CallbackInfo ci) {
        GlintTint.CURRENT.remove();
    }

    @Inject(method = "getFoilBuffer", at = @At("HEAD"), cancellable = true)
    private static void qolskills$foil(MultiBufferSource buf, RenderType rt, boolean isItem, boolean glint, CallbackInfoReturnable<VertexConsumer> cir) {
        VertexConsumer v = GlintTint.foil(buf, rt, isItem, glint);
        if (v != null) cir.setReturnValue(v);
    }

    @Inject(method = "getFoilBufferDirect", at = @At("HEAD"), cancellable = true)
    private static void qolskills$foilDirect(MultiBufferSource buf, RenderType rt, boolean noEntity, boolean glint, CallbackInfoReturnable<VertexConsumer> cir) {
        VertexConsumer v = GlintTint.foilDirect(buf, rt, noEntity, glint);
        if (v != null) cir.setReturnValue(v);
    }
}
