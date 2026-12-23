package com.eveships.client.render;

import com.eveships.entity.DroneEntity;
import com.eveships.EveShipsMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * Renders drones / fighters as small scaled-down EVE hull meshes: light drones reuse a
 * shuttle mesh, fighters a frigate mesh, both in an amber "wing" colour.
 */
public class DroneEntityRenderer extends EntityRenderer<DroneEntity> {
    private static final String[] MESH = {"ibis", "rifter"};
    private static final float[] SCALE = {0.13f, 0.34f};
    private static final float[][] COLOR = {
            {0.95f, 0.82f, 0.45f}, // drones: amber
            {1.00f, 0.55f, 0.30f}, // fighters: hot orange
    };

    public DroneEntityRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(DroneEntity entity) {
        return ShipEntityRenderer.FALLBACK;
    }

    @Override
    public void render(DroneEntity entity, float entityYaw, float partialTicks, PoseStack stack,
                       MultiBufferSource buffers, int packedLight) {
        int kind = Math.max(0, Math.min(MESH.length - 1, entity.kind()));
        ShipMesh mesh = ShipMesh.get(MESH[kind]);
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180.0f - Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot())));
        stack.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(partialTicks, entity.xRotO, entity.getXRot())));
        float s = SCALE[kind];
        stack.scale(s, s, s);
        if (mesh != null) {
            ShipEntityRenderer.renderMesh(mesh, stack, buffers, packedLight,
                    EveShipsMod.id("textures/entity/ship_" + MESH[kind] + ".png"),
                    COLOR[kind][0], COLOR[kind][1], COLOR[kind][2]);
        } else {
            // tiny fallback marker so a missing mesh never makes the wing invisible
            VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(ShipEntityRenderer.FALLBACK));
            PoseStack.Pose pose = stack.last();
            float h = 3.0f;
            for (int i = 0; i < 4; i++) {
                float sx = (i == 0 || i == 3) ? -h : h;
                float sy = (i < 2) ? -h : h;
                consumer.vertex(pose.pose(), sx, sy, 0.0f).color(COLOR[kind][0], COLOR[kind][1], COLOR[kind][2], 1.0f)
                        .uv(0.5f, 0.5f).overlayCoords(0).uv2(packedLight)
                        .normal(pose.normal(), 0.0f, 0.0f, 1.0f).endVertex();
            }
        }
        stack.popPose();
        super.render(entity, entityYaw, partialTicks, stack, buffers, packedLight);
    }
}
