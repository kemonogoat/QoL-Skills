package com.qolskills.mixin;

import net.minecraft.network.CompressionDecoder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Paquetes descomprimidos de hasta 128 MB (antes 8 MB). */
@Mixin(CompressionDecoder.class)
public class NetCompressionMixin {
    @ModifyConstant(method = "decode", constant = @Constant(intValue = 8388608), require = 0)
    private int qolskills$max(int v) { return 134217728; }
}
