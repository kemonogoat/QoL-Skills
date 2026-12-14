package com.qolskills.mixin;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.qolskills.client.GlintTint;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.SequencedMap;

/** Los brillos con color van en buffers fijos, al final (se pintan después del objeto). */
@Mixin(RenderBuffers.class)
public abstract class RenderBuffersMixin {
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/MultiBufferSource;immediateWithBuffers(Ljava/util/SequencedMap;Lcom/mojang/blaze3d/vertex/ByteBufferBuilder;)Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;"), index = 0)
    private SequencedMap<RenderType, ByteBufferBuilder> qolskills$glints(SequencedMap<RenderType, ByteBufferBuilder> map) {
        for (RenderType t : GlintTint.ALL) map.put(t, new ByteBufferBuilder(t.bufferSize()));
        return map;
    }
}
