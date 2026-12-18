package ru.dfcraft;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Страховка от «модовой пустоты»: Серый мир и Дача Батёка — измерения без обычного рельефа.
 *
 * <p>Смерть или «висящий» флаг боя раньше могли оставить игрока в серой пустоте: тик Серого мира
 * переносил его в измерение по устаревшему {@code greyActive}, а с арены без активного боя выхода
 * не было вовсе. Здесь раз в секунду проверяется, что игрок стоит на твёрдой площадке и что событие,
 * ради которого он в измерении, действительно идёт. Если нет — игрока возвращает в обычный мир
 * (сначала в сохранённую точку возврата, затем на мировой спавн).
 */
final class DimRescue {
    /**
     * Площадки обоих измерений стоят на {@code y = 64…65}; ниже {@value #FLOOR_Y} — уже падение
     * в пустоту, откуда обычным ходом не выбраться.
     */
    private static final double FLOOR_Y = 50.0;

    DimRescue() { }

    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent.Post event) {
        if (!(event.player instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        CompoundTag s = DFcraft.state(p);
        if (GreyWorld.inside(p)) {
            // В сером измерении теперь ещё и город заброшенных земель, поэтому без активного испытания
            // оттуда не вытаскиваем — только при падении в пустоту. Старая пустота (dfcraft:grey_world)
            // осталась без рельефа: из неё вытаскиваем всегда, если испытание не идёт.
            boolean trial = GreyWorld.inTrialDimension(p);
            boolean rescue = p.getY() < FLOOR_Y || (!trial && !s.getBoolean(DfKeys.GREY_ACTIVE));
            if (!rescue) return;
            if (!GreyWorld.rescue(p)) sendHome(p);
            return;
        }
        if (NazarArena.inside(p)) {
            if (s.getBoolean(DfKeys.NAZAR_ACTIVE) && p.getY() >= FLOOR_Y) return;
            if (!NazarArena.rescue(p)) sendHome(p);
        }
    }

    /** Последний рубеж: обычный мир, мировой спавн, ближайшее безопасное место. */
    static boolean sendHome(ServerPlayer p) {
        ServerLevel ow = p.getServer().overworld();
        BlockPos spawn = ow.getSharedSpawnPos();
        BlockPos safe = SafeReturn.find(ow, spawn.getX() + .5, spawn.getY() + 1, spawn.getZ() + .5, 16);
        BlockPos target = safe != null ? safe : spawn.above();
        if (!p.teleportTo(ow, target.getX() + .5, target.getY(), target.getZ() + .5, java.util.Set.of(),
                p.getYRot(), p.getXRot())) return false;
        CompoundTag s = DFcraft.state(p);
        if (s.getBoolean(DfKeys.GREY_ACTIVE)) DopaminePit.markUnfinishedExit(s);
        s.putBoolean(DfKeys.GREY_ACTIVE, false);
        s.putBoolean(DfKeys.NAZAR_ACTIVE, false);
        s.putInt(DfKeys.GREY_SIT, 0);
        p.sendSystemMessage(Component.literal("Вы вернулись в обычный мир."));
        return true;
    }
}
