package com.qolskills.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BedRenderer;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.entity.BedBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Camas contiguas (mismo sentido, lado a lado) se ven unidas: el borde de la colcha del lado que toca a la otra cama
 * se tapa con la tela del interior, así parecen una cama doble.
 */
@Mixin(BedRenderer.class)
public abstract class BedRendererMixin {
    @Unique private static BedBlockEntity qolskills$be;

    @Inject(method = "render(Lnet/minecraft/world/level/block/entity/BedBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At("HEAD"))
    private void qolskills$capture(BedBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay, CallbackInfo ci) {
        qolskills$be = be;
    }

    @Inject(method = "renderPiece", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/geom/ModelPart;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V",
            shift = At.Shift.AFTER))
    private void qolskills$seams(PoseStack ps, MultiBufferSource buf, ModelPart part, Direction dir, Material mat, int light, int overlay, boolean item, CallbackInfo ci) {
        BedBlockEntity be = qolskills$be;
        if (be == null || be.getLevel() == null) return;
        BlockState st = be.getBlockState();
        if (!(st.getBlock() instanceof BedBlock)) return;
        Direction facing = st.getValue(BedBlock.FACING);
        boolean foot = st.getValue(BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.FOOT;   // cada mitad se dibuja sola
        BlockPos pos = be.getBlockPos();
        var pose = ps.last();
        // qué lado del mundo es el borde x=0 del modelo
        Vector3f a = pose.pose().transformPosition(new Vector3f(0.5f / 16, 0.5f, 0), new Vector3f());
        Vector3f b = pose.pose().transformPosition(new Vector3f(15.5f / 16, 0.5f, 0), new Vector3f());
        Direction toX16 = Direction.getNearest(b.x - a.x, 0, b.z - a.z);
        if (toX16.getAxis().isVertical()) return;
        VertexConsumer vc = mat.buffer(buf, RenderType::entitySolid);
        float v0 = (foot ? 22 : 0) + 6;
        if (qolskills$joined(be, pos, toX16.getOpposite(), facing, foot)) qolskills$strip(vc, pose, 0, 1, 6 + 3, v0, light, overlay);
        if (qolskills$joined(be, pos, toX16, facing, foot)) qolskills$strip(vc, pose, 15, 16, 6 + 12, v0, light, overlay);
    }

    @Unique
    private static boolean qolskills$joined(BedBlockEntity be, BlockPos pos, Direction side, Direction facing, boolean foot) {
        BlockState n = be.getLevel().getBlockState(pos.relative(side));
        return n.getBlock() instanceof BedBlock && n.getValue(BedBlock.FACING) == facing
                && n.getValue(BedBlock.PART) == (foot ? net.minecraft.world.level.block.state.properties.BedPart.FOOT : net.minecraft.world.level.block.state.properties.BedPart.HEAD);
    }

    /** Tira de 1 px sobre la cara de arriba (z = 0 del modelo), con la columna de textura del interior. */
    @Unique
    private static void qolskills$strip(VertexConsumer vc, PoseStack.Pose pose, float x0, float x1, float texU, float v0, int light, int overlay) {
        float z = -0.02f / 16;
        float u0 = texU / 64f, u1 = (texU + 1) / 64f, va = v0 / 64f, vb = (v0 + 16) / 64f;
        float X0 = x0 / 16, X1 = x1 / 16, Y0 = 0, Y1 = 1;
        // las dos caras (así no importa el sentido de giro)
        qolskills$v(vc, pose, X0, Y0, z, u0, va, light, overlay); qolskills$v(vc, pose, X0, Y1, z, u0, vb, light, overlay);
        qolskills$v(vc, pose, X1, Y1, z, u1, vb, light, overlay); qolskills$v(vc, pose, X1, Y0, z, u1, va, light, overlay);
        qolskills$v(vc, pose, X1, Y0, z, u1, va, light, overlay); qolskills$v(vc, pose, X1, Y1, z, u1, vb, light, overlay);
        qolskills$v(vc, pose, X0, Y1, z, u0, vb, light, overlay); qolskills$v(vc, pose, X0, Y0, z, u0, va, light, overlay);
    }

    @Unique
    private static void qolskills$v(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v, int light, int overlay) {
        vc.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, -1);
    }
}
