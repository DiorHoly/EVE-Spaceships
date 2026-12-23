package com.eveships.client.render;

import com.eveships.entity.MissileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Tiny box model for the dumb-fire missile. */
public class MissileModel extends EntityModel<MissileEntity> {
    private final ModelPart missile;

    public MissileModel(ModelPart root) {
        this.missile = root.getChild("missile");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition missile = root.addOrReplaceChild("missile", CubeListBuilder.create(), PartPose.ZERO);
        missile.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-2.0f, -2.0f, -8.0f, 4.0f, 4.0f, 12.0f), PartPose.ZERO);
        missile.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-1.5f, -1.5f, -12.0f, 3.0f, 3.0f, 4.0f), PartPose.ZERO);
        missile.addOrReplaceChild("finL", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-4.0f, -1.0f, 2.0f, 2.0f, 2.0f, 3.0f), PartPose.ZERO);
        missile.addOrReplaceChild("finR", CubeListBuilder.create().texOffs(0, 0)
                .addBox(2.0f, -1.0f, 2.0f, 2.0f, 2.0f, 3.0f), PartPose.ZERO);
        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override
    public void setupAnim(MissileEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
    }

    @Override
    public void renderToBuffer(PoseStack stack, VertexConsumer buffer, int packedLight,
                               int packedOverlay, float red, float green, float blue, float alpha) {
        this.missile.render(stack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}

