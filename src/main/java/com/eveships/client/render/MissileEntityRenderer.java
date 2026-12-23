package com.eveships.client.render;

import com.eveships.EveShipsMod;
import com.eveships.entity.MissileEntity;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Renders the missile as a small glowing-orange rocket. */
public class MissileEntityRenderer extends EntityRenderer<MissileEntity> {
    private static final ResourceLocation TEXTURE = EveShipsMod.id("textures/entity/ship_metal.png");
    private final MissileModel model;

    public MissileEntityRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.model = new MissileModel(MissileModel.createBodyLayer().bakeRoot());
    }

    @Override
    public ResourceLocation getTextureLocation(MissileEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(MissileEntity entity, float entityYaw, float partialTicks, PoseStack stack,
                       MultiBufferSource buffers, int packedLight) {
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180.0f - Mth.lerp(partialTicks, entity.yRotO, entity.getYRot())));
        stack.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(partialTicks, entity.xRotO, entity.getXRot())));
        stack.scale(1.4f, 1.4f, 1.4f);
        RenderSystem.setShaderColor(1.0f, 0.55f, 0.2f, 1.0f);
        VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutout(TEXTURE));
        this.model.renderToBuffer(stack, consumer, packedLight, OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        stack.popPose();
        super.render(entity, entityYaw, partialTicks, stack, buffers, packedLight);
    }
}
