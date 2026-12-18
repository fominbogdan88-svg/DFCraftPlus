package ru.dfcraft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.function.IntUnaryOperator;

/** Applies potassium-driven horizontal hitbox resizing directly to Entity.dimensions and AABB. */
public final class PotassiumWidth {
    private static final double MIN_WIDTH = 0.42;
    private static final double[][] UNSTICK_DIRS = {
        {1, 0}, {-1, 0}, {0, 1}, {0, -1},
        {0.7071, 0.7071}, {0.7071, -0.7071}, {-0.7071, 0.7071}, {-0.7071, -0.7071}
    };
    private static final double[] UNSTICK_DISTS = {0.06, 0.12, 0.18, 0.24};
    private static volatile IntUnaryOperator clientLookup = id -> NutritionSystem.NEUTRAL_POTASSIUM_MG;

    public PotassiumWidth() { }

    public static void setClientLookup(IntUnaryOperator lookup) {
        clientLookup = lookup != null ? lookup : id -> NutritionSystem.NEUTRAL_POTASSIUM_MG;
    }

    public static int potassiumFor(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            return NutritionSystem.potassiumMg(DFcraft.state(serverPlayer));
        }
        return clientLookup.applyAsInt(player.getId());
    }

    @SubscribeEvent
    public void onPlayerTickPre(TickEvent.PlayerTickEvent.Pre event) {
        syncDimensions(event.player, potassiumFor(event.player));
    }

    public static void syncDimensions(Player player, int potassiumMg) {
        // LivingEntity#getDimensions already applies the SCALE attribute; scaling again squared it.
        EntityDimensions base = player.getDimensions(player.getPose());
        // Fat mode widens the hitbox by up to 25% on top of the potassium width, so the belly has room.
        double widthScale = NutritionSystem.potassiumWidthScale(potassiumMg)
            * NutritionSystem.fatHitboxScale(potassiumMg);
        float targetWidth = (float) Math.max(MIN_WIDTH, base.width() * widthScale);

        if (Math.abs(player.dimensions.width() - targetWidth) <= 0.004F
            && Math.abs(player.getBbWidth() - targetWidth) <= 0.004F) {
            return;
        }

        float oldWidth = player.getBbWidth();
        EntityDimensions resized = base.fixed()
            ? EntityDimensions.fixed(targetWidth, base.height()).withEyeHeight(base.eyeHeight())
            : EntityDimensions.scalable(targetWidth, base.height()).withEyeHeight(base.eyeHeight());
        player.dimensions = resized;
        player.setBoundingBox(resized.makeBoundingBox(player.position()));

        if (targetWidth > oldWidth + 0.002F && !player.noPhysics
            && !player.level().noCollision(player, player.getBoundingBox())) {
            AABB box = player.getBoundingBox();
            for (double dist : UNSTICK_DISTS) {
                for (double[] dir : UNSTICK_DIRS) {
                    double dx = dir[0] * dist;
                    double dz = dir[1] * dist;
                    if (player.level().noCollision(player, box.move(dx, 0.0, dz))) {
                        player.setPos(player.getX() + dx, player.getY(), player.getZ() + dz);
                        return;
                    }
                }
            }
        }
    }

    @Deprecated
    public static void apply(Player player, int potassiumMg) {
        syncDimensions(player, potassiumMg);
    }
}
