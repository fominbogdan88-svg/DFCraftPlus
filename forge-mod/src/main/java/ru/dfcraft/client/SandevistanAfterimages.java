package ru.dfcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;
import ru.dfcraft.SandevistanService;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Послеобразы Сандевистана (как в «Киберпанк: Бегущие по краю»):
 * пока эффект активен, каждые 2 тика остаётся плоский полупрозрачный силуэт игрока,
 * который за ~12 тиков меняет цвет с синего на сине-зелёный (морская волна) и растворяется,
 * окружённый мягким светящимся ореолом.
 * Рисуется внутри RenderPlayerEvent.Post — отдельные сущности не создаются, сеть не нужна.
 * Работает для всех игроков в зоне видимости. От первого лица свой силуэт не виден (как и сам игрок).
 */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class SandevistanAfterimages {
    // Было 9 / каждые 3 тика / 48 образов. Теперь образов заметно больше: чаще появляются и живут дольше.
    private static final int LIFE_TICKS = 12;
    private static final int SPAWN_EVERY = 2;
    private static final int MAX_GHOSTS = 80;
    // Своя белая текстура (ванильной textures/misc/white.png нет) => однотонный силуэт вместо скина.
    private static final ResourceLocation WHITE =
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/misc/white.png");

    private record Ghost(UUID owner, long born, double x, double y, double z, float bodyYaw,
                         float limbSwing, float limbSpeed, float age, float headYaw, float headPitch) {
    }

    private static final List<Ghost> GHOSTS = new ArrayList<>();

    private SandevistanAfterimages() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) {
            GHOSTS.clear();
            return;
        }
        long now = mc.level.getGameTime();
        GHOSTS.removeIf(g -> now - g.born > LIFE_TICKS);
        if (now % SPAWN_EVERY != 0) {
            return;
        }
        for (Player p : mc.level.players()) {
            if (!SandevistanService.hasSand(p) || GHOSTS.size() >= MAX_GHOSTS) {
                continue;
            }
            double dx = p.getX() - p.xo, dz = p.getZ() - p.zo;
            if (dx * dx + dz * dz < 0.0064) {
                continue; // стоит на месте — не оставляем «слипшихся» силуэтов
            }
            GHOSTS.add(new Ghost(p.getUUID(), now, p.getX(), p.getY(), p.getZ(), p.yBodyRot,
                    p.walkAnimation.position(), p.walkAnimation.speed(), p.tickCount,
                    Mth.wrapDegrees(p.yHeadRot - p.yBodyRot), p.getXRot()));
        }
    }

    @SubscribeEvent
    public static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        if (GHOSTS.isEmpty() || !(event.getEntity() instanceof AbstractClientPlayer player)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        float partial = event.getPartialTick();
        double px = Mth.lerp(partial, player.xo, player.getX());
        double py = Mth.lerp(partial, player.yo, player.getY());
        double pz = Mth.lerp(partial, player.zo, player.getZ());
        float now = mc.level.getGameTime() + partial;
        PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();
        PoseStack pose = event.getPoseStack();

        for (Ghost g : GHOSTS) {
            if (!g.owner().equals(player.getUUID())) {
                continue;
            }
            float life = (now - g.born()) / LIFE_TICKS;
            if (life >= 1.0F) {
                continue;
            }
            // Силуэты рядом с камерой закрывают обзор — не рисуем их вовсе.
            var cam = mc.gameRenderer.getMainCamera().getPosition();
            double cdx = g.x() - cam.x, cdy = g.y() + 0.9 - cam.y, cdz = g.z() - cam.z;
            if (cdx * cdx + cdy * cdy + cdz * cdz < 6.25) {
                continue;
            }
            // Синий (0x2E9BFF) -> сине-зелёный (0x25FFB4), светящийся (полная яркость, без затенения).
            int r = (int) Mth.lerp(life, 0x2E, 0x25);
            int gr = (int) Mth.lerp(life, 0x9B, 0xFF);
            int b = (int) Mth.lerp(life, 0xFF, 0xB4);
            float fade = (1.0F - life) * (1.0F - life);
            int a = (int) (125 * fade);
            int color = (a << 24) | (r << 16) | (gr << 8) | b;
            int haloColor = ((int) (55 * fade) << 24) | (r << 16) | (gr << 8) | b;

            pose.pushPose();
            pose.translate(g.x() - px, g.y() - py, g.z() - pz);
            // Те же преобразования, что в LivingEntityRenderer.render().
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - g.bodyYaw()));
            pose.scale(-1.0F, -1.0F, 1.0F);
            pose.scale(0.9375F, 0.9375F, 0.9375F);
            pose.translate(0.0F, -1.501F, 0.0F);
            model.setupAnim(player, g.limbSwing(), g.limbSpeed(), g.age(), g.headYaw(), g.headPitch());
            VertexConsumer vc = event.getMultiBufferSource().getBuffer(RenderType.entityTranslucent(WHITE));
            model.renderToBuffer(pose, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, color);
            // Мягкий ореол: тот же силуэт чуть крупнее и почти прозрачный — даёт эффект свечения.
            pose.pushPose();
            pose.translate(0.0F, 1.501F, 0.0F);
            pose.scale(1.09F, 1.06F, 1.09F);
            pose.translate(0.0F, -1.501F, 0.0F);
            model.renderToBuffer(pose, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, haloColor);
            pose.popPose();
            pose.popPose();
        }
    }

    public static void clear() {
        GHOSTS.clear();
    }
}
