package ru.dfcraft;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Applies meaningful combat, mining, health, and visual bulk buffs scaling with Protein grams. */
public final class ProteinSystem {
    private static final ResourceLocation MOD_DAMAGE = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "protein_damage");
    private static final ResourceLocation MOD_MINING = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "protein_mining");
    private static final ResourceLocation MOD_HEALTH = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "protein_health");
    private static final ResourceLocation MOD_KB = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "protein_kb");
    private static final ResourceLocation MOD_SPEED = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "protein_speed");

    private ProteinSystem() { }

    public static void tick(ServerPlayer player, CompoundTag state) {
        int grams = NutritionSystem.proteinGrams(state);

        // Metabolism: above the "high" threshold protein burns off 1 g per 20 s.
        // Reaching 200 g and exploding now requires deliberately topping up, not just waiting.
        if (grams > NutritionSystem.HIGH_PROTEIN_GRAMS && player.tickCount % 400 == 0
            && NutritionSystem.spendProtein(player, 1)) {
            grams = NutritionSystem.proteinGrams(state);
        }

        if (!state.contains(DfKeys.PROTEIN_SYNCED_GRAMS) || state.getInt(DfKeys.PROTEIN_SYNCED_GRAMS) != grams) {
            state.putInt(DfKeys.PROTEIN_SYNCED_GRAMS, grams);
            applyAttributes(player, grams);
            PhoneNetwork.broadcastProteinBulk(player, grams);
            if (grams >= NutritionSystem.HIGH_PROTEIN_GRAMS) {
                DFcraft.grantAdvancement(player, "high_protein");
            }
        }
    }

    private static void applyAttributes(ServerPlayer player, int grams) {
        double ratio = Math.clamp(grams / (double) NutritionSystem.MAX_PROTEIN_GRAMS, 0.0, 1.0);
        // Active scaling starts meaningfully above 20g
        double effective = grams < 20 ? 0.0 : ratio;

        setMod(player.getAttribute(Attributes.ATTACK_DAMAGE), MOD_DAMAGE, effective * 4.0, AttributeModifier.Operation.ADD_VALUE);
        setMod(player.getAttribute(Attributes.BLOCK_BREAK_SPEED), MOD_MINING, effective * 0.40, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        setMod(player.getAttribute(Attributes.MAX_HEALTH), MOD_HEALTH, effective * 6.0, AttributeModifier.Operation.ADD_VALUE);
        setMod(player.getAttribute(Attributes.KNOCKBACK_RESISTANCE), MOD_KB, effective * 0.25, AttributeModifier.Operation.ADD_VALUE);
        setMod(player.getAttribute(Attributes.MOVEMENT_SPEED), MOD_SPEED, effective * 0.10, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    private static void setMod(AttributeInstance inst, ResourceLocation id, double value, AttributeModifier.Operation op) {
        if (inst == null) return;
        if (value <= 0.0001) {
            inst.removeModifier(id);
        } else {
            inst.addOrUpdateTransientModifier(new AttributeModifier(id, value, op));
        }
    }
}
