package com.qolskills.mixin;

import net.minecraft.network.FriendlyByteBuf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** NBT por red de hasta 64 MB (antes 2 MB): ítems/libros/bloques muy cargados de mods ya no echan del servidor. */
@Mixin(FriendlyByteBuf.class)
public class NetNbtMixin {
    @ModifyConstant(method = "readNbt(Lio/netty/buffer/ByteBuf;)Lnet/minecraft/nbt/CompoundTag;", constant = @Constant(longValue = 2097152L), require = 0)
    private static long qolskills$quota(long v) { return 67108864L; }
}
