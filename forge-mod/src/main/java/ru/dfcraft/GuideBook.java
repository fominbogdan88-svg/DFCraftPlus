package ru.dfcraft;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Патч P8. Книга «DFcraft для идиотов» — внутриигровая инструкция по всем механикам.
 * Выдаётся КАЖДОМУ игроку один раз при первом входе (флаг {@link DfKeys#GUIDE_BOOK_GIVEN}),
 * потерянную можно получить заново командой {@code /guide}. Это обычная подписанная книга,
 * предмет в реестре не добавляется, ресурсов не требует.
 * Полный текст на сайте/в репозитории: {@code docs/BOOK_FOR_IDIOTS.md} — править оба места вместе.
 */
public final class GuideBook {
    /** Заголовок книги: не длиннее 32 символов, иначе кодек предмета отвергнет книгу при отправке клиенту. */
    static final String TITLE = "DFcraft для идиотов";
    /** «Подпись» — автор книги. */
    static final String AUTHOR = "Для идиотов, от идиотов";

    private static final String[] PAGES = {
        "§l§nDFcraft\nдля идиотов§r\n\nВсе механики мода простыми словами.\n\nПодпись:\n§oдля идиотов, от идиотов§r\n\nПотеряли книгу? Команда /guide выдаст новую.",
        "§lТелефон§r\nПредмет «phone». Всё в моде делается через него: приложения, Telegram, такси, магазин.\nСадится батарея — садится жизнь. Зарядка: пауэрбанк или док-станция.\nНет телефона — нет такси и репетиторов.",
        "§lДофамин§r\nШкала 0–100. Сама падает. Пополняется приложениями, едой, музыкой, подарками.\nЧем выше зависимость, тем хуже работает каждый источник.\nНиже 15 — приходит Ди и тащит в Серый мир.",
        "§lДК (ХайпКоины)§r\nВалюта магазина: скины, самокат, апгрейды. Приходят из тап-игр, колеса, стрима, боссов.\nЧасовой потолок тап-игр — 600 ДК, так что не кликайте сутками.",
        "§lНаркота§r\nИскра, Волна, Чёрная. ПКМ — предупреждение, второй ПКМ в течение 10 с — приём.\nДают эффекты и трип только вам. После — отходняк: слабость и голод.\nЗависимость растёт. Вы предупреждены.",
        "§lВолна§r\nСпешка, ночное зрение, дыхание под водой. Вы «рыба» 30 с: камера плавает сама, тело стоит.\nНе бейте и не двигайтесь — тело держится на месте. Получили урон — трип прерывается.",
        "§lЧёрная§r\nСила, защита, поглощение. Вы «летите на элитрах» до 45 с, вокруг салюты и самоцветы — это только у вас в голове. Тело стоит. Урон или смерть прерывают полёт.",
        "§lЕда и тело§r\nБелок 0–200 г: даёт силу. Больше 150 — опасно, 200 — взрыв.\nКалий: мало — слабость, много — вы толстый, широкий и грустный.\nШаурма — универсальный ответ на всё.",
        "§lКарина§r\nСпутница. ПКМ едой — кормить, палкой — сесть/идти. Голодает: орёт на весь мир.\nУбили — навсегда. Тронули — придёт Батёк.\nОна одна на мир и идёт за одним игроком.",
        "§lМомо§r\nОткрывается после первой победы над Батьком. Один спутник на мир.\nЕсли игроков двое и больше — Момо и Карина идут за РАЗНЫМИ людьми.\nПока Момо жива — работает такси.",
        "§lМамо§r\nПриходит с заданием: принеси предметы за 5 минут (ПКМ — взять и сдать).\nПровал — вещи отнимает, извиняйтесь: /mamo apologize (3 раза). Три провала — Дача Батька.\nОтказ: /mamo refuse.",
        "§lБатёк§r\nБосс на Даче. Старт: /batyok start при зависимости 90+ или после трёх провалов Мамо. Победа: опыт, алмазы, водка, ДК и значок. Друга зовите: /batyok join ник.",
        "§lРепетиторы (репики)§r\nЗвонят по телефону. Тапните по ответу за 35 с, иначе штраф дофамина.\nТеперь звонок получают ВСЕ игроки сразу, а не кто-то один. У каждого — свой репик и свой пример.",
        "§lМомо такси§r\nТелефон → «Момо такси» → X и Z. Подъезжает где угодно: поверхность не нужна, хоть над водой и в пещере. Летит само, бесплатно. Отмена: кнопка в приложении.\nЛимита расстояния нет.",
        "§lТакси с другом§r\nПКМ по такси друга — вы садитесь на пассажирское место (мест 2). Выйти: Shift. На месте высадки такси ссаживает обоих.\nВ пути у попутчика медленное падение — не страшно.",
        "§lСандевистан§r\nЧип в слот нагрудника. Клавиша V (или /sandevistan): 15 с работает, потом 35 с остывает.\nПока работает — время стоит для всех вокруг (40 блоков), а вы бегаете и бьёте. За вами остаются синие остаточные образы.",
        "§lСандевистан: правила§r\nНет чипа — вы заморожены, вам время не идёт.\nЕсть чип — нажмите V и двигайтесь так же, как владелец поля (пока у него не кончится время).\nКаждое убийство +2 с. Жар: частое включение вредит.",
        "§lВодка Хаски и Белка§r\nВыпили — появляется Белка. Видите её ТОЛЬКО вы, и бьёт она тоже только вас. Удар — «морда» Древнего стража во весь экран, эффектов нет. Умрёте — Белка исчезнет. Победили — награда.",
        "§lДи и Серый мир§r\nДофамин на нуле — приходит Ди. В Сером мире нет телефона, надо решить три задания на кафедрах. Итог: «Свобода?» — зависимость обнуляется, Ди больше не приходит.",
        "§lКоманды§r\n/guide — эта книга\n/dfcraft — помощь и действия телефона\n/sandevistan — имплант\n/mamo task|apologize|refuse|status\n/batyok start|join ник\n/di_return, /di_invite, /di_answer\n/podik",
        "§lЕсли всё сломалось§r\n1. Обновите мод у ВСЕХ: клиент и сервер одной версии.\n2. Вспышки мешают? reduceFlashes=true в config/dfcraft-client.toml.\n3. Вылет? Пришлите logs/latest.log и crash-reports.\n\n§oУдачи, идиот. Мы тебя любим.§r"
    };

    GuideBook() { }

    static ItemStack create() {
        List<Filterable<Component>> pages = new ArrayList<>();
        for (String text : PAGES) pages.add(Filterable.passThrough(Component.literal(text)));
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT,
            new WrittenBookContent(Filterable.passThrough(TITLE), AUTHOR, 0, pages, true));
        return book;
    }

    static void give(ServerPlayer player) {
        ItemStack book = create();
        if (!player.getInventory().add(book)) player.drop(book, false);
    }

    @SubscribeEvent
    public void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CompoundTag state = DFcraft.state(player);
        if (state.getBoolean(DfKeys.GUIDE_BOOK_GIVEN)) return;
        state.putBoolean(DfKeys.GUIDE_BOOK_GIVEN, true);
        give(player);
        player.sendSystemMessage(Component.literal("Вам выдана книга «DFcraft для идиотов». Потеряете — команда /guide."));
    }

    @SubscribeEvent
    public void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("guide").executes(context -> {
            give(context.getSource().getPlayerOrException());
            return 1;
        }));
    }
}
