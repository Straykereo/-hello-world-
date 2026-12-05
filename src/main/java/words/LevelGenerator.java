package words;

import words.LevelInput.Config;
import words.LevelInput.DifficultyThresholds;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Генератор уровней игры.
 * На вход получает словарь и список главных слов, на выходе даёт список готовых уровней.
 */
public final class LevelGenerator {

    // Настройки: минимальная длина подслова, пороги сложности и т.д.
    private final Config config;

    public LevelGenerator(Config config) {
        this.config = config;
    }

    /**
     * Главный метод. Проходит по всем главным словам, для каждого ищет подслова
     * и собирает уровень. Если подслов слишком мало — уровень пропускается.
     */
    public LevelOutput generate(LevelInput input) {

        // Шаг 1. Приводим все слова словаря к одному виду (верхний регистр, Ё -> Е).
        List<String> dictionary = normalizeDictionary(input.dictionary());

        // Шаг 2. Собираем главные слова в LinkedHashMap, чтобы:
        //   - сохранить порядок (нужен для ID уровней),
        //   - убрать дубликаты (putIfAbsent).
        Map<String, Integer> mainIndex = new LinkedHashMap<>();
        for (int i = 0; i < input.mainWords().size(); i++) {
            String word = normalize(input.mainWords().get(i));
            if (!word.isEmpty()) {
                mainIndex.putIfAbsent(word, i); // ключ = слово, значение = его позиция
            }
        }

        // Шаг 3. Для каждого главного слова строим уровень.
        List<Level> levels = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : mainIndex.entrySet()) {
            String mainWord = entry.getKey();

            // Ищем все подслова, которые можно собрать из букв главного слова.
            List<SubWord> subWords = findSubWords(mainWord, dictionary);

            // Если подслов меньше минимума — уровень бессмысленный, пропускаем.
            if (subWords.size() < config.minWordsToPass()) {
                continue;
            }

            // Сортируем подслова: сначала длинные, при равной длине — по алфавиту.
            subWords.sort(Comparator.comparingInt((SubWord sw) -> sw.text().length()).reversed()
                    .thenComparing(SubWord::text));

            // ID уровня = позиция главного слова во входном списке + 1 (нумерация с 1).
            int id = entry.getValue() + 1;

            levels.add(new Level(
                    id,
                    mainWord,
                    calculateDifficulty(mainWord, subWords.size()),
                    config.minWordsToPass(),
                    subWords
            ));
        }
        return new LevelOutput(levels);
    }

    /**
     * Ищет все слова из словаря, которые можно составить из букв главного слова.
     * Правила отбора:
     *   - длина не меньше config.minSubWordLength();
     *   - не совпадает с главным словом;
     *   - букв (с учётом повторов) хватает;
     *   - дубликаты отбрасываются.
     */
    private List<SubWord> findSubWords(String mainWord, List<String> dictionary) {

        // Считаем, сколько раз каждая буква встречается в главном слове.
        // Например, для "КОТ" получим {К=1, О=1, Т=1}.
        Map<Integer, Integer> availableLetters = letterCounts(mainWord);

        // Уже добавленные слова — чтобы не было дублей в результате.
        Set<String> seen = new HashSet<>();

        List<SubWord> result = new ArrayList<>();

        for (String candidate : dictionary) {

            // Отсеиваем по очевидным причинам.
            if (candidate.length() < config.minSubWordLength()) continue; // слишком короткое
            if (candidate.equals(mainWord)) continue;                     // совпадает с главным
            if (seen.contains(candidate)) continue;                       // уже добавлено
            if (!canBuild(candidate, availableLetters)) continue;         // не хватает букв

            // Прошли все фильтры — добавляем в результат.
            seen.add(candidate);
            result.add(new SubWord(candidate, ""));
        }
        return result;
    }

    /**
     * Определяет сложность уровня по длине главного слова и количеству подслов.
     * Сравниваем с порогами из конфига: сначала EASY, потом MEDIUM, иначе HARD.
     */
    private Difficulty calculateDifficulty(String mainWord, int subWordCount) {
        DifficultyThresholds t = config.difficultyThresholds();

        if (mainWord.length() <= t.easyMaxMainWordLength()
                && subWordCount <= t.easyMaxSubWords()) {
            return Difficulty.EASY;
        }
        if (mainWord.length() <= t.mediumMaxMainWordLength()
                && subWordCount <= t.mediumMaxSubWords()) {
            return Difficulty.MEDIUM;
        }
        return Difficulty.HARD;
    }

    /**
     * Проверяет, можно ли составить слово candidate из доступных букв.
     * Работает с кодовыми точками (codePointAt), чтобы корректно поддерживать
     * эмодзи и другие символы за пределами базовой плоскости Unicode.
     */
    static boolean canBuild(String candidate, Map<Integer, Integer> availableLetters) {

        // Копируем счётчики, чтобы не испортить исходную карту при проверке.
        Map<Integer, Integer> copy = new HashMap<>(availableLetters);

        for (int i = 0; i < candidate.length(); i++) {
            int codePoint = candidate.codePointAt(i);
            Integer left = copy.get(codePoint);

            // Такой буквы нет или она уже израсходована — слово не собрать.
            if (left == null || left <= 0) {
                return false;
            }

            // Уменьшаем счётчик использованной буквы на 1.
            copy.put(codePoint, left - 1);

            // Если символ занимает две char-ячейки — перепрыгиваем вторую.
            if (Character.isSupplementaryCodePoint(codePoint)) {
                i++;
            }
        }
        return true;
    }

    /**
     * Считает, сколько раз каждая буква (кодовая точка) встречается в слове.
     * Возвращает карту вида: код символа -> количество.
     */
    static Map<Integer, Integer> letterCounts(String word) {
        Map<Integer, Integer> counts = new HashMap<>();

        for (int i = 0; i < word.length(); i++) {
            int codePoint = word.codePointAt(i);
            counts.merge(codePoint, 1, Integer::sum); // +1 к счётчику этой буквы

            // Пропускаем вторую половину суррогатной пары, если символ "широкий".
            if (Character.isSupplementaryCodePoint(codePoint)) {
                i++;
            }
        }
        return counts;
    }

    /**
     * Нормализует весь словарь: убирает null/пустые слова, приводит к верхнему регистру.
     */
    private static List<String> normalizeDictionary(List<String> dictionary) {
        List<String> result = new ArrayList<>();
        for (String word : dictionary) {
            String value = normalize(word);
            if (!value.isEmpty()) {
                result.add(value);
            }
        }
        return result;
    }

    /**
     * Приводит слово к единому виду для сравнения:
     *   - null -> "";
     *   - всё в верхний регистр (без учёта локали);
     *   - буква Ё заменяется на Е.
     */
    static String normalize(String value) {
        if (value == null) {
            return "";
        }
        return value.toUpperCase(Locale.ROOT).replace('Ё', 'Е');
    }
}
