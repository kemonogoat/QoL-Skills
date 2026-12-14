package com.qolskills.mixin;

import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Paquetes de mods cliente→servidor de hasta 8 MB (antes 32 KB). */
@Mixin(ServerboundCustomPayloadPacket.class)
public class NetPayloadInMixin {
    @ModifyConstant(method = {"lambda$static$0", "lambda$static$2"}, constant = @Constant(intValue = 32767), require = 0)
    private static int qolskills$max(int v) { return 8388608; }
}
