package ru.dfcraft;

/** Catalog of 9 distinct annoying math tutors ("Репики") and 27 Russian Profile Math (ЕГЭ) questions. */
public final class MathTutorCatalog {
    public record Tutor(String name, String catchphrase) { }
    public record Task(String question, String[] options, int correctIndex) { }

    public static final Tutor[] TUTORS = {
        new Tutor("Виктор Петрович", "Алло! Опять играешь?! А параметры ЕГЭ кто решать будет?!"),
        new Tutor("Галина Ивановна", "Здравствуй! Ты формулы тригонометрии повторил или опять в тиктоках?!"),
        new Tutor("Аркадий Семёнович", "Срочный созвон! Без логарифмов на бюджет не пройдёшь!"),
        new Tutor("Елена Сергеевна", "Я звоню напомнить: до Профмата осталось меньше, чем кажется!"),
        new Tutor("Борис Львович", "Так, отложи телефон и реши мне производную за 20 секунд!"),
        new Tutor("Тамара Николаевна", "Мама просила проверить твои знания по стереометрии!"),
        new Tutor("Игорь Валерьевич", "Эй, абитуриент! Теория вероятностей сама себя не выучит!"),
        new Tutor("Зинаида Павловна", "Выключай свои игры! Сейчас будем разбирать 15-е задание!"),
        new Tutor("Дмитрий Олегович", "Не сбрасывай трубку! Экономическая задача по кредитам ждёт!")
    };

    public static final Task[] TASKS = {
        new Task("Найдите корень уравнения: log₂(x − 3) = 4", new String[]{"11", "19", "16", "13"}, 1),
        new Task("Решите уравнение: 2^(x + 1) = 32", new String[]{"3", "4", "5", "6"}, 1),
        new Task("Найдите sin(α), если cos(α) = 0,6 и α ∈ (0; π/2)", new String[]{"0,8", "−0,8", "0,4", "0,6"}, 0),
        new Task("Найдите производную функции f(x) = x³ − 4x в точке x₀ = 2", new String[]{"4", "8", "12", "10"}, 1),
        new Task("Вероятность орла 0,5. Какова вероятность 2 орлов из 2 бросков?", new String[]{"0,5", "0,25", "0,75", "0,125"}, 1),
        new Task("Объём куба равен 27. Найдите площадь его полной поверхности", new String[]{"27", "54", "36", "81"}, 1),
        new Task("Найдите значение выражения: log₃(81) + log₃(9)", new String[]{"4", "5", "6", "7"}, 2),
        new Task("Уравнение касательной к y = x² в точке x₀ = 3 имеет угловой коэффициент:", new String[]{"3", "6", "9", "2"}, 1),
        new Task("В треугольнике ABC угол C = 90°, AC = 6, BC = 8. Найдите AB", new String[]{"10", "12", "14", "√28"}, 0),
        new Task("Найдите наименьшее значение функции y = x² − 6x + 11", new String[]{"2", "3", "11", "−2"}, 0),
        new Task("Сколько целых решений имеет неравенство x² − 5x ≤ 0?", new String[]{"4", "5", "6", "7"}, 2),
        new Task("Найдите корень уравнения √(3x + 7) = 4", new String[]{"3", "9", "4", "5"}, 0),
        new Task("Высота правильного треугольника со стороной 4√3 равна:", new String[]{"4", "6", "8", "2√3"}, 1),
        new Task("Найдите значение cos(2π/3)", new String[]{"0,5", "−0,5", "√3/2", "−√3/2"}, 1),
        new Task("В классе 25 человек, 10 девочек. Шанс выбрать мальчика:", new String[]{"0,4", "0,6", "0,5", "0,75"}, 1),
        new Task("Найдите точку максимума функции y = −x² + 8x − 5", new String[]{"−4", "4", "8", "11"}, 1),
        new Task("Сумма корней уравнения x² − 7x + 10 = 0 равна:", new String[]{"−7", "7", "10", "5"}, 1),
        new Task("Площадь боковой поверхности цилиндра R=2, h=5 равна:", new String[]{"10π", "20π", "40π", "15π"}, 1),
        new Task("Чему равен интеграл ∫₀² 3x² dx ?", new String[]{"6", "8", "12", "4"}, 1),
        new Task("Решите: 3^(2x − 1) = 27", new String[]{"1", "2", "3", "1,5"}, 1),
        new Task("Найдите |a⃗|, если координаты вектора a⃗ = (3; −4)", new String[]{"1", "5", "7", "25"}, 1),
        new Task("Если lg(x) = 3, то x равен:", new String[]{"30", "100", "1000", "300"}, 2),
        new Task("Диагональ квадрата равна 5√2. Найдите его площадь", new String[]{"25", "50", "10", "20"}, 0),
        new Task("Количество вершин правильной треугольной призмы:", new String[]{"5", "6", "8", "9"}, 1),
        new Task("Средняя линия трапеции с основаниями 7 и 13 равна:", new String[]{"10", "20", "6", "9"}, 0),
        new Task("Найдите остаток от деления 2026 на 9", new String[]{"1", "2", "4", "7"}, 0),
        new Task("Найдите скалярное произведение векторов (2; 3) и (4; −1)", new String[]{"5", "11", "8", "−3"}, 0)
    };

    private MathTutorCatalog() { }

    public static int tutorCount() { return TUTORS.length; }

    public static String tutorName(int index) {
        return TUTORS[Math.floorMod(index, TUTORS.length)].name();
    }

    public static String catchphrase(int index) {
        return TUTORS[Math.floorMod(index, TUTORS.length)].catchphrase();
    }

    public static Task task(int index) {
        return TASKS[Math.floorMod(index, TASKS.length)];
    }
}
