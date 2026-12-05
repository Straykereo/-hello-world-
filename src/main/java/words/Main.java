package words;

import java.io.IOException;
import java.nio.file.Path;

// Точка входа  в. Программу — класс с методом main.
// final — чтобы от него нельзя было наследоваться (это просто запускалка, не для расширения).
public final class Main {

    public static void main(String[] args) {

        // Путь ко входному файлу. Если программу запустили с аргументом — берём его,
        // иначе по умолчанию "examples/input.json".
        Path inputPath = args.length > 0 ? Path.of(args[0]) : Path.of("examples", "input.json");

        // Путь к выходному файлу. Если передан второй аргумент — берём его,
        // иначе по умолчанию "output.json" в текущей папке.
        Path outputPath = args.length > 1 ? Path.of(args[1]) : Path.of("output.json");

        // Вся работа обёрнута в try/catch: при ошибке печатаем сообщение и выходим с кодом 1.
        try {
            // 1. Читаем входной JSON и получаем LevelInput (словарь, главные слова, настройки).
            JsonIO io = new JsonIO();
            LevelInput input = io.readInput(inputPath);

            // 2. Создаём генератор с настройками из входных данных
            //    и генерируем список уровней.
            LevelOutput output = new LevelGenerator(input.config()).generate(input);

            // 3. Записываем результат в выходной JSON-файл.
            io.writeOutput(output, outputPath);

            // 4. Печатаем, сколько уровней получилось и куда записан файл.
            //    toAbsolutePath() — чтобы было видно полный путь, а не просто "output.json".
            System.out.println("Generated " + output.levels().size()
                    + " level(s): " + outputPath.toAbsolutePath());

        } catch (IOException | IllegalArgumentException e) {
            // IOException — проблемы с файлами (нет файла, нет прав, битый JSON).
            // IllegalArgumentException — некорректные настройки (например, minSubWordLength < 1).
            // Печатаем сообщение в stderr и завершаем программу с кодом 1 (признак ошибки).
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        }
    }
}
