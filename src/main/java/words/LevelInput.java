package words;

import java.util.List;

// Входные данные для генератора уровней: то, что читается из JSON-файла.
// record — сокращённая запись неизменяемого класса данных.
// Компилятор сам сгенерирует конструктор, геттеры (dictionary(), mainWords(), config()),
// equals, hashCode и toString.
public record LevelInput(

        // Словарь — все слова, из которых генератор выбирает подслова.
        List<String> dictionary,

        // Главные слова — из букв каждого из них строятся уровни.
        List<String> mainWords,

        // Настройки генератора: минимальные длины, пороги сложности и т.д.
        Config config) {

    // Вложенный record с настройками.
    // Вложенный — значит объявлен внутри LevelInput и обращаться к нему снаружи нужно как LevelInput.Config.
    public record Config(

            // Минимальная длина подслова: слова короче не попадут в уровень.
            int minSubWordLength,

            // Сколько подслов нужно отгадать, чтобы пройти уровень.
            int minWordsToPass,

            // Пороги, по которым определяется сложность уровня (EASY/MEDIUM/HARD).
            DifficultyThresholds difficultyThresholds) {

        // Компактный конструктор record.
        // Пишется без списка параметров — Java сама подставляет все поля record.
        // Нужен, чтобы проверить данные до того, как объект будет создан:
        // если что-то не так — бросаем исключение, объект не создастся.
        public Config {
            if (minSubWordLength < 1) {
                throw new IllegalArgumentException("minSubWordLength must be positive");
            }
            if (minWordsToPass < 1) {
                throw new IllegalArgumentException("minWordsToPass must be positive");
            }
            // Без порогов сложности генератор не сможет решить, какой уровень EASY/MEDIUM/HARD.
            if (difficultyThresholds == null) {
                throw new IllegalArgumentException("difficultyThresholds is required");
            }
            // Отдельно проверяем сами пороги — что они не противоречат друг другу.
            difficultyThresholds.validate();
        }

        // Настройки по умолчанию — используются, если в JSON не было блока config.
        // Значения: минимальная длина подслова 3, нужно отгадать 8 слов,
        // пороги сложности: EASY до 7 букв / 10 подслов, MEDIUM до 15 букв / 30 подслов.
        public static Config defaults() {
            return new Config(3, 8, new DifficultyThresholds(7, 10, 15, 30));
        }
    }

    // Пороги для расчёта сложности уровня.
    // Логика: сначала проверяется EASY, потом MEDIUM, иначе HARD (см. LevelGenerator.calculateDifficulty).
    public record DifficultyThresholds(

            // Максимальная длина главного слова для EASY.
            int easyMaxMainWordLength,

            // Максимальная длина главного слова для MEDIUM (должна быть >= easyMaxMainWordLength).
            int mediumMaxMainWordLength,

            // Максимальное количество подслов для EASY.
            int easyMaxSubWords,

            // Максимальное количество подслов для MEDIUM (должно быть >= easyMaxSubWords).
            int mediumMaxSubWords) {

        // Проверяет, что пороги заданы осмысленно.
        // Метод package-private (без public) — вызывается только изнутри пакета words,
        // а конкретно из компактного конструктора Config выше.
        void validate() {
            if (easyMaxMainWordLength < 1
                    || mediumMaxMainWordLength < easyMaxMainWordLength
                    || easyMaxSubWords < 1
                    || mediumMaxSubWords < easyMaxSubWords) {
                throw new IllegalArgumentException("Invalid difficultyThresholds");
            }
        }
    }
}
