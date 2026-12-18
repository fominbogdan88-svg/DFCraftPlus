package ru.dfcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Подменяет ванильную модель сапог на 3D-кроссовки «Траки Назара». */
public final class SneakerClientExtension implements IClientItemExtensions {
    public static final SneakerClientExtension INSTANCE = new SneakerClientExtension();
    private SneakerArmorModel cached;

    private SneakerClientExtension() { }

    @Override
    public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
        if (slot != EquipmentSlot.FEET) return original;
        if (cached == null) {
            cached = new SneakerArmorModel(Minecraft.getInstance().getEntityModels().bakeLayer(SneakerArmorModel.LAYER));
        }
        return cached;
    }
}
