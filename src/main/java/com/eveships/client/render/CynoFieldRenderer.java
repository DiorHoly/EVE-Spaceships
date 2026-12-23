package com.eveships.client.render;

import com.eveships.entity.CynoFieldEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Draws a lit cynosural field as a tall, pulsing cyan beacon (EVE style):
 * a vertical light column plus a cage of bright lines so it can be spotted
 * from far away. The geometry is only a handful of lines, so it stays cheap.
 */
public class CynoFieldRenderer extends EntityRenderer<CynoFieldEntity> {
    public CynoFieldRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(CynoFieldEntity entity) {
        return ShipEntityRenderer.FALLBACK;
    }

    @Override
    public void render(CynoFieldEntity entity, float entityYaw, float partialTicks, PoseStack stack,
                       MultiBufferSource buffers, int packedLight) {
        float t = entity.tickCount + partialTicks;
        float pulse = 0.72f + 0.28f * Mth.sin(t * 0.22f);
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        PoseStack.Pose pose = stack.last();

        // central column
        line(lines, pose, 0f, -24f, 0f, 0f, 54f, 0f, 0.35f, 0.92f, 1.0f, pulse);
        line(lines, pose, 0.35f, -24f, 0.35f, 0.35f, 46f, 0.35f, 0.25f, 0.70f, 1.0f, 0.55f * pulse);
        line(lines, pose, -0.35f, -24f, -0.35f, -0.35f, 46f, -0.35f, 0.25f, 0.70f, 1.0f, 0.55f * pulse);

        // cage: 4 verticals + rings
        float r = 1.6f;
        for (int i = 0; i < 4; i++) {
            float sx = (i == 0 || i == 3) ? -r : r;
            float sz = (i < 2) ? -r : r;
            line(lines, pose, sx, -18f, sz, sx, 30f, sz, 0.30f, 0.85f, 1.0f, 0.65f * pulse);
        }
        float[] ys = {-18f, -6f, 6f, 18f, 30f};
        for (float yy : ys) {
            line(lines, pose, -r, yy, -r, r, yy, -r, 0.30f, 0.85f, 1.0f, 0.65f * pulse);
            line(lines, pose, r, yy, -r, r, yy, r, 0.30f, 0.85f, 1.0f, 0.65f * pulse);
            line(lines, pose, r, yy, r, -r, yy, r, 0.30f, 0.85f, 1.0f, 0.65f * pulse);
            line(lines, pose, -r, yy, r, -r, yy, -r, 0.30f, 0.85f, 1.0f, 0.65f * pulse);
        }

        // ground ring / cross
        line(lines, pose, -3.5f, 0f, 0f, 3.5f, 0f, 0f, 0.45f, 0.95f, 1.0f, pulse);
        line(lines, pose, 0f, 0f, -3.5f, 0f, 0f, 3.5f, 0.45f, 0.95f, 1.0f, pulse);
        super.render(entity, entityYaw, partialTicks, stack, buffers, packedLight);
    }

    private static void line(VertexConsumer v, PoseStack.Pose pose, float x1, float y1, float z1,
                             float x2, float y2, float z2, float r, float g, float b, float a) {
        v.vertex(pose.pose(), x1, y1, z1).color(r, g, b, a).normal(pose.normal(), 0.0f, 1.0f, 0.0f).endVertex();
        v.vertex(pose.pose(), x2, y2, z2).color(r, g, b, a).normal(pose.normal(), 0.0f, 1.0f, 0.0f).endVertex();
    }
}
