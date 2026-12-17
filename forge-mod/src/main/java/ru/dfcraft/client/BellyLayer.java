package ru.dfcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ru.dfcraft.DFcraft;
import ru.dfcraft.NutritionSystem;

/**
 * Fat mode: a separate skin-textured belly part that bulges forward out of the torso while potassium is low.
 * It replaces the old uniform whole-body growth and hides as soon as the chest slot holds armor.
 */
public final class BellyLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
        ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "fat_belly"), "main");
    /** Same bulge, but UV-mapped onto the humanoid armor sheet so it can be drawn over a chestplate. */
    public static final ModelLayerLocation ARMOR_LAYER = new ModelLayerLocation(
        ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "fat_armor_belly"), "main");

    private final PlayerRenderer renderer;
    private final ModelPart belly;
    private final ModelPart armorBelly;

    public BellyLayer(PlayerRenderer parent, ModelPart root, ModelPart armorRoot) {
        super(parent);
        this.renderer = parent;
        this.belly = root.getChild("belly");
        this.armorBelly = armorRoot.getChild("belly");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // Skin-textured box in the lower torso. Model front is -Z, so the box sits from -3 to +2 and
        // pokes 1 px past the body front (-2); the UV layout matches the body part, so the front face
        // samples the chest area of the player skin instead of a flat colour.
        root.addOrReplaceChild("belly", CubeListBuilder.create()
                .texOffs(16, 16)
                .addBox(-4.0F, -8.0F, -3.0F, 8.0F, 8.0F, 5.0F, new CubeDeformation(0.0F)),
            PartPose.offset(0.0F, 12.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createArmorLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("belly", CubeListBuilder.create()
                .texOffs(16, 16)
                .addBox(-4.0F, -8.0F, -3.0F, 8.0F, 8.0F, 5.0F, new CubeDeformation(0.6F)),
            PartPose.offset(0.0F, 12.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 32);
    }

    /** Vanilla chestplate sheet for the equipped piece, or null when we have no such texture. */
    private static ResourceLocation armorTexture(ItemStack stack) {
        Item item = stack.getItem();
        String name;
        if (item == Items.LEATHER_CHESTPLATE) name = "leather";
        else if (item == Items.CHAINMAIL_CHESTPLATE) name = "chainmail";
        else if (item == Items.IRON_CHESTPLATE) name = "iron";
        else if (item == Items.GOLDEN_CHESTPLATE) name = "gold";
        else if (item == Items.DIAMOND_CHESTPLATE) name = "diamond";
        else if (item == Items.NETHERITE_CHESTPLATE) name = "netherite";
        else return null;
        return ResourceLocation.withDefaultNamespace("textures/models/armor/" + name + "_layer_1.png");
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (player.isInvisible()) return;
        double fat = NutritionSystem.fatSeverity(PotassiumWidthClient.potassiumOf(player));
        if (fat <= 0.02) return;
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!chest.isEmpty()) {
            ResourceLocation armorTex = armorTexture(chest);
            if (armorTex == null) return;
            ModelPart torso = getParentModel().body;
            this.armorBelly.xRot = torso.xRot;
            this.armorBelly.yRot = torso.yRot;
            this.armorBelly.zRot = torso.zRot;
            VertexConsumer armorConsumer = buffers.getBuffer(RenderType.armorCutoutNoCull(armorTex));
            pose.pushPose();
            pose.translate(0.0F, 0.02F * (1.0F - (float) fat), -0.06F * (float) fat);
            pose.scale(1.0F + 0.24F * (float) fat, 1.02F, 1.0F + 0.14F * (float) fat);
            this.armorBelly.render(pose, armorConsumer, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
            return;
        }

        // Follow the torso so the belly does not float away while sneaking.
        ModelPart body = getParentModel().body;
        this.belly.xRot = body.xRot;
        this.belly.yRot = body.yRot;
        this.belly.zRot = body.zRot;

        VertexConsumer consumer = buffers.getBuffer(
            RenderType.entityCutoutNoCull(this.renderer.getTextureLocation(player)));
        pose.pushPose();
        pose.translate(0.0F, 0.03F * (1.0F - (float) fat), -0.05F * (float) fat);
        pose.scale(1.0F + 0.18F * (float) fat, 1.0F, 1.0F + 0.10F * (float) fat);
        this.belly.render(pose, consumer, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
