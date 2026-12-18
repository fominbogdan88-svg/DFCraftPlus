package ru.dfcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;
import ru.dfcraft.NazarEntity;
import ru.dfcraft.SandevistanService;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Послеобразы Сандевистана (как в «Киберпанк: Бегущие по краю»):
 * пока носитель двигает время, каждые 2 тика за ним остаётся плоский полупрозрачный силуэт,
 * который за ~16 тиков меняет цвет с синего на сине-зелёный (морская волна) и растворяется,
 * окружённый мягким светящимся ореолом. В остановленном мире след остаётся на месте — весь мир
 * замер, а силуэты тянутся за бегущим.
 * Патч P7: раньше силуэты рисовались ВНУТРИ RenderLivingEvent.Post владельца. От первого лица сам игрок не
 * рендерится вообще, поэтому событие не приходило и остаточных изображений не было видно НИКОМУ (ни ему, ни
 * по ощущениям — «след не остаётся»). Теперь силуэты рисуются отдельно, на стадии AFTER_ENTITIES
 * (RenderLevelStageEvent), от любого лица, для всех игроков со Сандевистаном и для Батька.
 * Отдельные сущности не создаются, сеть не нужна.
 */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class SandevistanAfterimages {
    private static final int LIFE_TICKS = 16;
    private static final int SPAWN_EVERY = 2;
    private static final int MAX_GHOSTS = 120;
    // Своя белая текстура (ванильной textures/misc/white.png нет) => однотонный силуэт вместо скина.
    private static final ResourceLocation WHITE =
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/misc/white.png");

    private record Ghost(LivingEntity entity, long born, double x, double y, double z, float bodyYaw,
                         float limbSwing, float limbSpeed, float age, float headYaw, float headPitch) {
    }

    private static final List<Ghost> GHOSTS = new ArrayList<>();
    /** Время последнего клиентского тика — для плавного (дробного) затухания между тиками. */
    private static long lastTickNanos = System.nanoTime();

    private SandevistanAfterimages() {
    }

    /** Оставляет ли эта сущность след прямо сейчас. */
    private static boolean leavesTrail(Entity e) {
        if (e instanceof Player p) {
            return SandevistanService.hasSand(p);
        }
        return e instanceof NazarEntity boss && !boss.isDecoy() && boss.sandMode() > 0;
    }

    /** Тот же масштаб, что применяет рендерер сущности в scale(). */
    private static float ghostScale(LivingEntity e) {
        if (e instanceof NazarEntity boss) {
            return boss.isDecoy() ? 1.1F : 1.95F;
        }
        return 0.9375F;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        lastTickNanos = System.nanoTime();
        if (mc.level == null || mc.isPaused()) {
            GHOSTS.clear();
            return;
        }
        long now = mc.level.getGameTime();
        GHOSTS.removeIf(g -> now - g.born > LIFE_TICKS);
        if (now % SPAWN_EVERY != 0) {
            return;
        }
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity p) || !leavesTrail(p) || GHOSTS.size() >= MAX_GHOSTS) {
                continue;
            }
            double dx = p.getX() - p.xo, dz = p.getZ() - p.zo;
            if (dx * dx + dz * dz < 0.0064) {
                continue; // стоит на месте — не оставляем «слипшихся» силуэтов
            }
            GHOSTS.add(new Ghost(p, now, p.getX(), p.getY(), p.getZ(), p.yBodyRot,
                    p.walkAnimation.position(), p.walkAnimation.speed(), p.tickCount,
                    Mth.wrapDegrees(p.yHeadRot - p.yBodyRot), p.getXRot()));
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || GHOSTS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        try {
            drawAll(event, mc);
        } catch (RuntimeException ex) {
            // след — чисто визуальный; никогда не роняем кадр
            GHOSTS.clear();
            com.mojang.logging.LogUtils.getLogger().error("Sandevistan afterimages failed", ex);
        }
    }

    private static void drawAll(RenderLevelStageEvent event, Minecraft mc) {
        // В Forge 1.21.1 RenderLevelStageEvent.getPoseStack() отдаёт Matrix4f (поза стадии), а не PoseStack:
        // заводим свой стек и стартуем с этой матрицы, иначе translate масштабируется относительно мира.
        PoseStack pose = new PoseStack();
        pose.last().pose().mul(event.getPoseStack());
        var cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.entityTranslucent(WHITE);
        float frac = Mth.clamp((System.nanoTime() - lastTickNanos) / 50_000_000.0F, 0.0F, 1.0F);
        float now = mc.level.getGameTime() + frac;
        for (Ghost g : GHOSTS) {
            float life = (now - g.born()) / LIFE_TICKS;
            if (life >= 1.0F || life < 0.0F) {
                continue;
            }
            double cdx = g.x() - cam.x, cdy = g.y() + 0.9 - cam.y, cdz = g.z() - cam.z;
            if (cdx * cdx + cdy * cdy + cdz * cdz < 3.24) {
                continue; // силуэты вплотную к камере закрывают обзор
            }
            EntityRenderer<?> renderer = mc.getEntityRenderDispatcher().getRenderer(g.entity());
            if (!(renderer instanceof LivingEntityRenderer<?, ?> living)) {
                continue;
            }
            drawGhost(living, g, life, pose, buffers.getBuffer(type), cdx, g.y() - cam.y, cdz);
        }
        buffers.endBatch(type);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void drawGhost(LivingEntityRenderer living, Ghost g, float life, PoseStack pose,
                                  VertexConsumer vc, double ox, double oy, double oz) {
        EntityModel model = living.getModel();
        model.attackTime = 0.0F;
        model.riding = false;
        model.young = false;
        LivingEntity entity = g.entity();
        float scale = ghostScale(entity);
        // Синий (0x2E9BFF) -> сине-зелёный (0x25FFB4), светящийся (полная яркость, без затенения).
        int r = (int) Mth.lerp(life, 0x2E, 0x25);
        int gr = (int) Mth.lerp(life, 0x9B, 0xFF);
        int b = (int) Mth.lerp(life, 0xFF, 0xB4);
        float fade = (1.0F - life) * (1.0F - life);
        int color = ((int) (125 * fade) << 24) | (r << 16) | (gr << 8) | b;
        int haloColor = ((int) (55 * fade) << 24) | (r << 16) | (gr << 8) | b;

        pose.pushPose();
        pose.translate(ox, oy, oz);
        // Те же преобразования, что в LivingEntityRenderer.render().
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - g.bodyYaw()));
        pose.scale(-1.0F, -1.0F, 1.0F);
        pose.scale(scale, scale, scale);
        pose.translate(0.0F, -1.501F, 0.0F);
        model.setupAnim(entity, g.limbSwing(), g.limbSpeed(), g.age(), g.headYaw(), g.headPitch());
        model.renderToBuffer(pose, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, color);
        // Мягкий ореол: тот же силуэт чуть крупнее и почти прозрачный — эффект свечения.
        pose.pushPose();
        pose.translate(0.0F, 1.501F, 0.0F);
        pose.scale(1.09F, 1.06F, 1.09F);
        pose.translate(0.0F, -1.501F, 0.0F);
        model.renderToBuffer(pose, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, haloColor);
        pose.popPose();
        pose.popPose();
    }

    public static void clear() {
        GHOSTS.clear();
    }
}
