package com.eveships.client.render;

import com.eveships.EveShipsMod;
import com.eveships.core.ShipSize;
import com.eveships.entity.ShipEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Renders the ship. The primary path draws the real EVE Online hull mesh
 * converted from the STL exports (ShipMesh); if no mesh exists the old box
 * ShipModel is used as a fallback. Ships are coloured by race.
 */
public class ShipEntityRenderer extends EntityRenderer<ShipEntity> {
    static final ResourceLocation FALLBACK = EveShipsMod.id("textures/entity/ship_metal.png");
    /** Beyond this distance a non-piloted ship is drawn with the cheap box model. */
    private static final double LOD_DISTANCE = 160.0;
    private final Map<ShipSize, ShipModel> models = new EnumMap<>(ShipSize.class);
    private final Map<String, ResourceLocation> textureCache = new HashMap<>();

    public ShipEntityRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        for (ShipSize size : ShipSize.values()) {
            models.put(size, new ShipModel(ShipModel.createBodyLayer(size).bakeRoot()));
        }
    }

    @Override
    public ResourceLocation getTextureLocation(ShipEntity entity) {
        return textureCache.computeIfAbsent(entity.hullId(), id -> {
            ResourceLocation candidate = EveShipsMod.id("textures/entity/ship_" + id + ".png");
            boolean exists = Minecraft.getInstance().getResourceManager().getResource(candidate).isPresent();
            return exists ? candidate : FALLBACK;
        });
    }

    @Override
    public void render(ShipEntity entity, float entityYaw, float partialTicks, PoseStack stack,
                       MultiBufferSource buffers, int packedLight) {
        // In first-person cockpit view the hull would fill the screen; hide it.
        // Third person (C or F5, i.e. any non-first-person camera type) shows the ship.
        Minecraft mc = Minecraft.getInstance();
        boolean piloting = entity.getControllingPassenger() == mc.player;
        boolean chase = !mc.options.getCameraType().isFirstPerson();
        if (piloting && !chase) {
            super.render(entity, entityYaw, partialTicks, stack, buffers, packedLight);
            return;
        }
        stack.pushPose();
        // rotLerp takes the short way round so a yaw wrap across +-180 does not spin the hull.
        stack.mulPose(Axis.YP.rotationDegrees(180.0f - Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot())));
        // MC's xRot is positive when looking DOWN, but XP(+xRot) would tilt the local
        // -Z nose UP, so the pitch has to be negated for the model to face the view.
        stack.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(partialTicks, entity.xRotO, entity.getXRot())));

        ShipMesh mesh = ShipMesh.get(entity.hullId());
        boolean own = mc.player != null && entity.getControllingPassenger() == mc.player;
        boolean far = !own && mc.player != null
                && mc.player.distanceToSqr(entity) > LOD_DISTANCE * LOD_DISTANCE;
        if (mesh != null && !far) {
            // painted EVE hull livery (race palette x albedo detail x mask x glow)
            renderMesh(mesh, stack, buffers, packedLight, getTextureLocation(entity), 1.0f, 1.0f, 1.0f);
        } else {
            // fallback: the old box model with the per-hull EVE albedo texture
            ShipModel model = models.get(entity.hull().hullClass().size());
            VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutout(getTextureLocation(entity)));
            model.renderToBuffer(stack, consumer, packedLight, OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, 1.0f);
        }
        stack.popPose();
        super.render(entity, entityYaw, partialTicks, stack, buffers, packedLight);
    }

    /**
     * Draws a hull mesh with its per-hull livery texture: smooth per-vertex normals
     * and baked per-vertex light in the vertex colour.
     *
     * Winding is outward-consistent for all hull meshes (signed volume > 0), so the
     * culled {@code entityCutout} type is safe — it halves the rasterised triangles.
     */
    static void renderMesh(ShipMesh mesh, PoseStack stack, MultiBufferSource buffers, int packedLight,
                           ResourceLocation texture, float tintR, float tintG, float tintB) {
        VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutout(texture));
        PoseStack.Pose pose = stack.last();
        org.joml.Matrix4f mat = pose.pose();
        float[] pos = mesh.pos, nrm = mesh.nrm, uv = mesh.uv, shade = mesh.shade;
        int tris = mesh.triCount;
        for (int t = 0; t < tris; t++) {
            int base = t * 9;
            int sb = t * 3;
            int ub = t * 6;
            // RenderType.entityCutout uses VertexFormat.Mode.QUADS: a triangle is
            // emitted as a quad whose 4th vertex repeats the 3rd (degenerate 2nd tri).
            for (int k = 0; k < 4; k++) {
                int kk = k < 3 ? k : 2;
                int i = base + kk * 3;
                float sh = shade[sb + kk];
                consumer.vertex(mat, pos[i], pos[i + 1], pos[i + 2])
                        .color(tintR * sh, tintG * sh, tintB * sh, 1.0f)
                        .uv(uv[ub + kk * 2], uv[ub + kk * 2 + 1])
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(packedLight)
                        .normal(pose.normal(), nrm[i], nrm[i + 1], nrm[i + 2])
                        .endVertex();
            }
        }
    }
}
