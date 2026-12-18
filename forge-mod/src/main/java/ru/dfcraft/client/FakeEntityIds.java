package ru.dfcraft.client;

import net.minecraft.world.entity.Entity;

/**
 * Клиентские «галлюцинации» (камера-рыба, камера-полёт, алмазы, тени) — это настоящие Entity,
 * добавленные только в ClientLevel. Свой id они берут из статического счётчика Entity, который на
 * мультиплеере НЕ связан со счётчиком сервера, поэтому id легко совпадал с id реального моба/игрока.
 * Тогда реальная сущность вытеснялась из ClientLevel, а пакеты сервера (SetEntityData, Move, Remove…)
 * применялись к фейку (Cod/Enderman) и падали с исключением -> «Ошибка сетевого протокола».
 *
 * Здесь id выдаются из диапазона, до которого серверный счётчик никогда не дойдёт.
 */
public final class FakeEntityIds {
    private static final int BASE = 0x7E000000;
    private static final int LIMIT = 0x7FF00000;
    private static int next = BASE;

    private FakeEntityIds() { }

    /** Назначить сущности уникальный клиентский id. Вызывать ДО level.addEntity(...). */
    public static <T extends Entity> T assign(T entity) {
        entity.setId(next++);
        if (next >= LIMIT) next = BASE;
        return entity;
    }
}
