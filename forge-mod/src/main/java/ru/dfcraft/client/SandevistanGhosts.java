package ru.dfcraft.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;
import ru.dfcraft.SandevistanService;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Sandevistan afterimages: while the boost runs, every client tick stores a pose of
 * the local player and the last few of them are re-drawn as fading "ghosts".
 */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class SandevistanGhosts {
    private static final int MAX_GHOSTS = 6;
    private static final Deque<Snapshot> GHOSTS = new ArrayDeque<>();

    private SandevistanGhosts() {
    }

    private record Snapshot(double x, double y, double z, float yaw, float headYaw, float pitch,
                            float limbSwing, float limbSwingAmount, float age, boolean crouching,
                            boolean sprinting, float attackTime) {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        AbstractClientPlayer player = mc.player;
        if (player == null) {
            GHOSTS.clear();
            return;
        }
        if (!SandevistanService.hasSand(player)) {
            GHOSTS.clear();
            return;
        }
        GHOSTS.addFirst(new Snapshot(player.getX(), player.getY(), player.getZ(), player.getYRot(),
                player.yHeadRot, player.getXRot(), player.walkAnimation.position(),
                player.walkAnimation.speed(), player.tickCount, player.isCrouching(),
                player.isSprinting(), player.swingTime));
        while (GHOSTS.size() > MAX_GHOSTS) {
            GHOSTS.removeLast();
        }
    }

    @SubscribeEvent
    public static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || GHOSTS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        AbstractClientPlayer player = mc.player;
        if (player == null) {
            return;
        }
        if (!(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) {
            return;
        }
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        ResourceLocation skin = renderer.getTextureLocation(player);
        var buffer = mc.renderBuffers().bufferSource();
        var vertices = buffer.getBuffer(RenderType.entityTranslucent(skin));
        var camera = event.getCamera().getPosition();
        PoseStack pose = new PoseStack();
        pose.last().pose().set(event.getPoseStack());
        float partial = event.getPartialTick();

        model.crouching = player.isCrouching();
        model.riding = false;
        model.young = player.isBaby();
        model.attackTime = player.swingTime > 0 ? 0.5F : 0.0F;

        int index = 0;
        for (Snapshot snap : GHOSTS) {
            float fade = 0.38F - index * 0.055F;
            if (fade <= 0.02F) {
                break;
            }
            int alpha = (int) (fade * 255.0F) << 24;
            pose.pushPose();
            pose.translate((float) (snap.x() - camera.x), (float) (snap.y() - camera.y),
                    (float) (snap.z() - camera.z));
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - snap.yaw()));
            pose.scale(-1.0F, -1.0F, 1.0F);
            pose.translate(0.0F, -1.501F, 0.0F);
            model.setupAnim(player, snap.limbSwing(), snap.limbSwingAmount(),
                    snap.age() + partial, snap.headYaw() - snap.yaw(), snap.pitch());
            model.renderToBuffer(pose, vertices, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    alpha | 0x66FFFF);
            pose.popPose();
            index++;
        }
        Lighting.setupFor3DItems();
        buffer.endBatch();
    }
}
