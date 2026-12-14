package com.qolskills.mixin;

import net.minecraft.network.Varint21FrameDecoder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Paquetes más grandes: longitud de trama hasta varint de 5 bytes (antes 3 = 2 MB). Compatible con paquetes normales. */
@Mixin(Varint21FrameDecoder.class)
public class NetFrameDecoderMixin {
    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 3), require = 0)
    private int qolskills$buf(int v) { return 5; }

    @ModifyConstant(method = "copyVarint", constant = @Constant(intValue = 3), require = 0)
    private static int qolskills$len(int v) { return 5; }
}
