package com.eveships.client.render;

import com.eveships.core.ShipSize;
import com.eveships.entity.ShipEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Stylized spaceship model built from boxes. One model per ShipSize; the whole
 * model is tinted with the hull race color by the renderer.
 */
public class ShipModel extends EntityModel<ShipEntity> {
    private final ModelPart ship;

    public ShipModel(ModelPart root) {
        this.ship = root.getChild("ship");
    }

    public static LayerDefinition createBodyLayer(ShipSize size) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition ship = root.addOrReplaceChild("ship", CubeListBuilder.create(), PartPose.ZERO);

        float w, h, l;
        switch (size) {
            case SMALL: w = 1.6f; h = 0.9f; l = 3.4f; break;
            case MEDIUM: w = 2.6f; h = 1.3f; l = 5.6f; break;
            case LARGE: w = 4.0f; h = 1.9f; l = 8.6f; break;
            default: w = 6.5f; h = 3.0f; l = 13.5f;
        }
        float px = 16.0f;
        float hw = w * px / 2.0f, hh = h * px / 2.0f, hl = l * px / 2.0f;

        ship.addOrReplaceChild("hull", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-hw, -hh, -hl, w * px, h * px, l * px),
                PartPose.ZERO);

        float nw = hw * 0.62f, nh = hh * 0.7f;
        ship.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-nw, -nh, -hl - l * px * 0.10f, nw * 2.0f, nh * 2.0f, l * px * 0.24f),
                PartPose.ZERO);

        float wingW = hw * 2.0f, wingT = px * 0.12f, wingL = hl * 0.85f;
        ship.addOrReplaceChild("wingL", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-wingW, -hh * 0.25f, -wingL * 0.5f, wingW - hw, wingT, wingL),
                PartPose.ZERO);
        ship.addOrReplaceChild("wingR", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(hw, -hh * 0.25f, -wingL * 0.5f, wingW - hw, wingT, wingL),
                PartPose.ZERO);

        ship.addOrReplaceChild("fin", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-hw * 0.08f, hh, hl * 0.5f, hw * 0.16f, hh * 1.3f, hl * 0.45f),
                PartPose.ZERO);

        ship.addOrReplaceChild("engineL", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-hw * 0.95f, -hh * 0.15f, hl * 0.55f, hw * 0.4f, hh * 0.7f, hl * 0.45f),
                PartPose.ZERO);
        ship.addOrReplaceChild("engineR", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(hw * 0.55f, -hh * 0.15f, hl * 0.55f, hw * 0.4f, hh * 0.7f, hl * 0.45f),
                PartPose.ZERO);

        ship.addOrReplaceChild("bridge", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-hw * 0.28f, hh, -hl * 0.5f, hw * 0.56f, hh * 0.7f, hl * 0.4f),
                PartPose.ZERO);

        // Texture atlas is 256x256; capital hull faces exceed 64x64 UV space.
        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override
    public void setupAnim(ShipEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
    }

    @Override
    public void renderToBuffer(PoseStack stack, VertexConsumer buffer, int packedLight,
                               int packedOverlay, float red, float green, float blue, float alpha) {
        this.ship.render(stack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}

