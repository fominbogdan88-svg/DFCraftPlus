package ru.dfcraft;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/**
 * «Игрок в траках»: надел «Траки Назара» (кибер-кроссовки) или едет на кибер-самокате.
 * Там не играют страшные звуки — ни эмбиент пещер, ни шёпоты Ди.
 */
public final class TraksGuard {
    private TraksGuard() { }

    public static boolean inside(Entity e) {
        if (e == null) return false;
        if (e.getVehicle() instanceof CyberScooterEntity) return true;
        if (!(e instanceof LivingEntity living)) return false;
        return living.getItemBySlot(EquipmentSlot.FEET).is(DFcraft.CYBER_SNEAKERS.get());
    }
}
