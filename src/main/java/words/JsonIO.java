package words;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

// Класс для чтения входных данных из JSON-файла и записи результата обратно в JSON.
// Внутри использует библиотеку Gson (от Google) для превращения объектов в JSON и обратно.
public final class JsonIO {

    // Один общий экземпляр Gson на весь класс.
    // setPrettyPrinting() — чтобы JSON был с отступами и переносами строк, а не одной длинной строкой.
    // Экземпляр создаём один раз, потому что Gson потокобезопасен и его дорого создавать заново.
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // Читает входной JSON-файл и превращает его в объект LevelInput.
    // throws IOException — потому что файл может не открыться, быть пустым или битым.
    public LevelInput readInput(Path path) throws IOException {

        // Читаем весь файл как строку в UTF-8 и сразу парсим в LevelInput.
        // Gson сам разложит поля JSON по полям record-класса LevelInput.
        LevelInput input = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), LevelInput.class);

        // Если файл пустой или в нём не JSON — fromJson вернёт null.
        if (input == null) {
            throw new IOException("Empty input file: " + path);
        }

        // Проверяем, что обязательные поля на месте — без них генерировать уровни нельзя.
        if (input.dictionary() == null || input.mainWords() == null) {
            throw new IOException("Input must contain dictionary and mainWords");
        }

        // Возвращаем новый LevelInput. Отличие от прочитанного:
        // если в JSON не было блока config — подставляем настройки по умолчанию.
        // Так остальной код всегда получает config, а не null.
        return new LevelInput(
                input.dictionary(),
                input.mainWords(),
                input.config() == null ? LevelInput.Config.defaults() : input.config()
        );
    }

    // Превращает объект LevelOutput в строку JSON (с отступами, т.к. GSON создан с prettyPrinting).
    public String toJson(LevelOutput output) {
        return GSON.toJson(output);
    }

    // Записывает результат в файл по указанному пути.
    public void writeOutput(LevelOutput output, Path path) throws IOException {

        // Берём родительскую папку файла. Может быть null, если path — просто имя файла без папки.
        Path parent = path.toAbsolutePath().getParent();

        // Если папка указана — создаём её и все недостающие родительские папки.
        // Если папка уже есть — createDirectories ничего не сделает, ошибки не будет.
        if (parent != null) {
            Files.createDirectories(parent);
        }

        // Пишем JSON в файл в UTF-8. Если файл существует — перезаписываем.
        Files.writeString(path, toJson(output), StandardCharsets.UTF_8);
    }
}
