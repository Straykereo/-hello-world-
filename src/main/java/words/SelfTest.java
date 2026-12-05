package words;

import java.util.ArrayList;
import java.util.List;

// Простой самопроверочный класс — как мини-набор тестов без JUnit.
// Запускается как обычная программа (java words.SelfTest) и проверяет,
// что генератор уровней работает правильно в разных ситуациях.
// В конце печатает "Passed: N, failed: M" и падает с кодом 1, если есть провалы.
public final class SelfTest {

    // Счётчики пройденных и проваленных проверок. Статические,
    // потому что методы ниже статические и им так проще к ним обращаться.
    private static int passed;
    private static int failed;

    public static void main(String[] args) {
        // Прогоняем все проверки по очереди. Каждая — отдельный метод.
        repeatedLetters();            // повторяющиеся буквы в главном слове
        letterMultiplicity();         // нельзя использовать букву больше раз, чем она есть
        mainWordInDictionary();       // главное слово не должно попасть в подслова
        dictionaryDuplicates();       // дубликаты в словаре и результатах
        shortWords();                 // короткие слова отбрасываются
        registerAndYo();              // регистр и Ё/Е нормализуются
        noSuitableSubWords();         // если подслов нет — уровень пропускается
        exactThreshold();             // граница minWordsToPass срабатывает точно
        largeDictionaryPerformance(); // не тормозит на большом словаре
        configIsSeparateFromOutput(); // config не попадает в выходной JSON

        // Итог.
        System.out.println("Passed: " + passed + ", failed: " + failed);

        // Если хоть одна проверка провалилась — выходим с кодом 1,
        // чтобы CI/скрипт понял, что тесты не прошли.
        if (failed > 0) {
            System.exit(1);
        }
    }

    // Проверяем, что буква, встречающаяся в главном слове несколько раз,
    // позволяет собрать слово, где она тоже повторяется.
    // "МАМА" содержит две М и две А, значит "МАМ" собрать можно.
    private static void repeatedLetters() {
        LevelOutput output = generate(List.of("мам", "школа"), List.of("МАМА"), 1);
        check("repeated letters: valid word included", hasSubWord(output, "МАМ"));
    }

    // Проверяем кратность букв: "АНЯ" содержит одну Я, поэтому "ЯНЯ"
    // (две Я) собрать нельзя, а "ЯНА" — можно.
    private static void letterMultiplicity() {
        LevelOutput output = generate(List.of("яня", "яна"), List.of("АНЯ"), 1);
        check("multiplicity: word with two Я rejected", !hasSubWord(output, "ЯНЯ")
                && hasSubWord(output, "ЯНА"));
    }

    // Проверяем, что если в словаре есть главное слово, оно не попадёт в подслова.
    // А если кроме него ничего подходящего нет — уровень вообще пропускается.
    private static void mainWordInDictionary() {
        LevelOutput output = generate(List.of("дом", "д"), List.of("ДОМ"), 1);
        check("main word itself rejected", output.levels().isEmpty()
                && !hasSubWord(output, "ДОМ"));
    }

    // В словаре дубликаты ("дом", "дом", "ДОМ" после нормализации станут "ДОМ").
    // Проверяем, что и уровень один, и подслово "ДОМ" в нём встречается ровно один раз.
    private static void dictionaryDuplicates() {
        LevelOutput output = generate(List.of("дом", "дом", "ДОМ", "д"), List.of("ДОМА"), 1);
        check("duplicates removed", countLevels(output) == 1
                && output.levels().get(0).subWords().stream()
                        .filter(w -> w.text().equals("ДОМ")).count() == 1);
    }

    // Проверяем, что слова короче minSubWordLength (здесь 3) отбрасываются.
    // "да" и "д" — короткие, "дом" и "мод" — нормальные.
    private static void shortWords() {
        LevelOutput output = generate(List.of("да", "дом", "д", "мод"), List.of("МОД"), 1);
        check("short words filtered", hasSubWord(output, "ДОМ")
                && output.levels().get(0).subWords().stream()
                        .noneMatch(w -> w.text().length() < 3));
    }

    // Проверяем нормализацию: "семь", "СЕМЬ" и "СЁМЬЯ" после normalize
    // должны дать одинаковый результат. Слово "сё" (2 буквы) не пройдёт по длине.
    // В итоге должно остаться одно подслово "СЕМЬ".
    private static void registerAndYo() {
        LevelOutput output = generate(List.of("семь", "СЕМЬ", "сё"), List.of("СЁМЬЯ"), 1);
        check("register and Ё normalized", hasSubWord(output, "СЕМЬ")
                && output.levels().get(0).subWords().size() == 1);
    }

    // Главное слово "СЛОН" — из его букв нельзя собрать ни "дом", ни "кот".
    // Значит подслов нет, уровень должен быть отброшен.
    private static void noSuitableSubWords() {
        LevelOutput output = generate(List.of("дом", "кот"), List.of("СЛОН"), 1);
        check("level skipped without subwords", output.levels().isEmpty());
    }

    // Проверяем границу minWordsToPass = 3.
    // Из "МАШИНА" собираются "маш", "шина", "машин" (3 слова, ровно порог)
    // и "машина" (само главное слово, не считается).
    // Ровно 3 — уровень должен пройти.
    private static void exactThreshold() {
        LevelOutput output = generate(List.of("маш", "шина", "машин", "машина"), List.of("МАШИНА"), 3);
        check("exact minWordsToPass", output.levels().size() == 1
                && output.levels().get(0).subWords().size() == 3);
    }

    // Проверяем, что генератор не тормозит на большом словаре (10 000 слов).
    // Заодно убеждаемся, что нужное слово "мод" всё-таки найдено среди шума.
    // Порог 2 секунды — грубая, но разумная граница для такого объёма.
    private static void largeDictionaryPerformance() {
        List<String> dictionary = new ArrayList<>();
        for (int i = 0; i < 10000; i++) {
            dictionary.add("слово" + i);
        }
        dictionary.add("мод"); // единственное подходящее слово
        long started = System.nanoTime();
        LevelOutput output = generate(dictionary, List.of("ДОМ"), 1);
        long millis = (System.nanoTime() - started) / 1_000_000;
        check("large dictionary: correct result", hasSubWord(output, "МОД"));
        check("large dictionary: under 2 seconds (" + millis + " ms)", millis < 2000);
    }

    // Проверяем, что при сериализации в JSON в результат не улетают настройки
    // (config) — они нужны только на входе генератора, в выводе им не место.
    private static void configIsSeparateFromOutput() {
        String json = new JsonIO().toJson(generate(List.of("дом"), List.of("ДОМ"), 1));
        check("config is not in output JSON", !json.contains("minSubWordLength")
                && !json.contains("difficultyThresholds"));
    }

    // Утилита для тестов: собирает Config с нужным minWordsToPass
    // и прогоняет через генератор. Остальные пороги фиксированы,
    // чтобы тесты не зависели от defaults().
    private static LevelOutput generate(List<String> dictionary, List<String> mainWords, int minWordsToPass) {
        LevelInput.Config config = new LevelInput.Config(3, minWordsToPass,
                new LevelInput.DifficultyThresholds(7, 10, 15, 30));
        return new LevelGenerator(config).generate(new LevelInput(dictionary, mainWords, config));
    }

    // Утилита: есть ли в результате хотя бы одно подслово с указанным текстом.
    // Текст сначала нормализуем — чтобы "семь" в тесте и "СЕМЬ" в результате совпали.
    private static boolean hasSubWord(LevelOutput output, String text) {
        String expected = LevelGenerator.normalize(text);
        return output.levels().stream()
                .flatMap(level -> level.subWords().stream())
                .anyMatch(word -> word.text().equals(expected));
    }

    // Утилита: сколько уровней получилось.
    private static int countLevels(LevelOutput output) {
        return output.levels().size();
    }

    // Главная утилита: фиксирует результат одной проверки.
    // Если условие true — счётчик passed растёт, печатаем "OK".
    // Иначе — failed, печатаем "FAIL".
    // Никаких исключений не бросаем: хотим прогнать все проверки до конца,
    // а не остановиться на первой же ошибке.
    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("OK: " + name);
        } else {
            failed++;
            System.out.println("FAIL: " + name);
        }
    }
}
