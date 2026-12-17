package ru.dfcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;
import ru.dfcraft.NutritionSystem;
import ru.dfcraft.PotassiumWidth;

import java.util.HashMap;
import java.util.Map;

/** Mirrors potassium width and protein bulk scaling to player dimensions and rendered models. */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class PotassiumWidthClient {
    private static final Map<Integer, Integer> POTASSIUM_BY_ENTITY = new HashMap<>();
    private static final Map<Integer, Integer> PROTEIN_BY_ENTITY = new HashMap<>();
    private static final Map<Integer, Float> APPLIED_RENDER_SCALE = new HashMap<>();

    static {
        PotassiumWidth.setClientLookup(id -> POTASSIUM_BY_ENTITY.getOrDefault(id, NutritionSystem.NEUTRAL_POTASSIUM_MG));
    }

    private PotassiumWidthClient() { }

    public static void receive(int entityId, int potassiumMg) {
        POTASSIUM_BY_ENTITY.put(entityId, potassiumMg);
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(entityId) instanceof Player player) {
            PotassiumWidth.syncDimensions(player, potassiumMg);
        }
    }

    /** Potassium mirrored for a player on the client; falls back to the neutral reserve for unknown entities. */
    public static int potassiumOf(Player player) {
        return PotassiumWidth.potassiumFor(player);
    }

    public static void receiveProtein(int entityId, int proteinGrams) {
        PROTEIN_BY_ENTITY.put(entityId, proteinGrams);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            POTASSIUM_BY_ENTITY.clear();
            PROTEIN_BY_ENTITY.clear();
            APPLIED_RENDER_SCALE.clear();
            return;
        }
        for (Player player : client.level.players()) {
            PotassiumWidth.syncDimensions(player, POTASSIUM_BY_ENTITY.getOrDefault(
                player.getId(), NutritionSystem.NEUTRAL_POTASSIUM_MG));
        }
    }

    @SubscribeEvent
    public static void renderPre(RenderPlayerEvent.Pre event) {
        float scale = (float) widthScale(event.getEntity());
        if (Math.abs(scale - 1.0F) > 0.002F) {
            APPLIED_RENDER_SCALE.put(event.getEntity().getId(), scale);
            event.getPoseStack().scale(scale, 1.0F, scale);
        } else {
            APPLIED_RENDER_SCALE.remove(event.getEntity().getId());
        }
    }

    @SubscribeEvent
    public static void renderPost(RenderPlayerEvent.Post event) {
        Float applied = APPLIED_RENDER_SCALE.remove(event.getEntity().getId());
        if (applied != null && applied > 0.01F) {
            PoseStack pose = event.getPoseStack();
            pose.scale(1.0F / applied, 1.0F, 1.0F / applied);
        }
    }

    private static double widthScale(Player player) {
        int pot = POTASSIUM_BY_ENTITY.getOrDefault(player.getId(), NutritionSystem.NEUTRAL_POTASSIUM_MG);
        int prot = PROTEIN_BY_ENTITY.getOrDefault(player.getId(), 0);
        return NutritionSystem.potassiumWidthScale(pot) * NutritionSystem.proteinBulkScale(prot);
    }
}
