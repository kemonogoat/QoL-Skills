package com.qolskills.mixin;

import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Paquetes de mods servidor→cliente de hasta 16 MB (antes 1 MB). */
@Mixin(ClientboundCustomPayloadPacket.class)
public class NetPayloadOutMixin {
    @ModifyConstant(method = {"lambda$static$0", "lambda$static$2"}, constant = @Constant(intValue = 1048576), require = 0)
    private static int qolskills$max(int v) { return 16777216; }
}
