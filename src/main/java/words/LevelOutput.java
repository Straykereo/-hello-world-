package words;

import java.util.List;

// Результат работы генератора — то, что записывается в выходной JSON-файл.
// record — сокращённая запись неизменяемого класса данных:
// компилятор сам сгенерирует конструктор, геттер levels(),
// equals, hashCode и toString.
public record LevelOutput(

        // Готовые уровни игры.
        // Собираются в LevelGenerator.generate(...) и уже отсортированы
        // в порядке появления главных слов во входном списке.
        List<Level> levels) { }
