package tours.db;

import tours.GraphConnectivityValidator;
import tours.HotspotLinksValidator;
import tours.PanoramaFormatValidator;
import tours.Tour;
import tours.TourStatus;
import tours.TourValidator;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Scanner;

/**
 * Консольное приложение КТ4: пользовательский ввод, бизнес-логика
 * (валидаторы из пакета tours) и работа с данными (TourRepository)
 * разделены. Данные читаются и изменяются в СУБД; изменения сохраняются
 * и доступны после перезапуска программы.
 *
 * Команды:
 *   tours                     — список туров и статусы;
 *   check &lt;id&gt;               — проверить тур всеми валидаторами;
 *   checkall                  — проверить все туры;
 *   publish &lt;id&gt;              — проверить и опубликовать тур;
 *   addhall &lt;тур&gt; &lt;имя&gt; &lt;url&gt; &lt;ext&gt; &lt;w&gt; &lt;h&gt; &lt;целевой зал&gt;
 *                             — добавить зал с точкой перехода (транзакция);
 *   help                      — справка;
 *   exit                      — выход.
 */
public class ConsoleApp {

    public static void main(String[] args) {
        try (Connection connection = Db.getConnection()) {
            TourRepository repository = new TourRepository(connection);
            List<TourValidator> validators = List.of(
                    new PanoramaFormatValidator(),
                    new HotspotLinksValidator(),
                    new GraphConnectivityValidator());
            run(repository, validators);
        } catch (SQLException e) {
            System.err.println("Ошибка подключения к БД: " + e.getMessage());
            System.err.println("Проверьте настройки DB_URL/DB_USER/DB_PASSWORD (см. README.md)");
        }
    }

    private static void run(TourRepository repository, List<TourValidator> validators) {
        System.out.println("Подключение к БД выполнено. Введите help для списка команд.");
        printHelp();
        Scanner scanner = new Scanner(System.in);
        while (scanner.hasNextLine()) {
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\\s+");
            try {
                switch (parts[0].toLowerCase()) {
                    case "help" -> printHelp();
                    case "tours" -> listTours(repository);
                    case "check" -> checkTour(repository, validators, Long.parseLong(parts[1]));
                    case "checkall" -> checkAll(repository, validators);
                    case "publish" -> publishTour(repository, validators, Long.parseLong(parts[1]));
                    case "addhall" -> addHall(repository, parts);
                    case "exit" -> {
                        System.out.println("Работа завершена.");
                        return;
                    }
                    default -> System.out.println("Неизвестная команда. Введите help.");
                }
            } catch (NumberFormatException e) {
                System.out.println("Ожидается числовой аргумент: " + e.getMessage());
            } catch (SQLException e) {
                System.out.println("Ошибка БД: " + e.getMessage());
            }
        }
    }

    private static void printHelp() {
        System.out.println("Команды: tours | check <id> | checkall | publish <id> | "
                + "addhall <тур> <имя> <url> <ext> <w> <h> <целевой зал> | help | exit");
    }

    private static void listTours(TourRepository repository) throws SQLException {
        for (Tour tour : repository.loadAll()) {
            String url = tour.getStatus() == TourStatus.PUBLISHED
                    ? tour.getPublishUrl() : "-";
            System.out.println("Тур " + tour.getTourId() + ": \"" + tour.getTitle()
                    + "\", статус " + tour.getStatus() + ", ссылка: " + url);
        }
    }

    private static void checkTour(TourRepository repository, List<TourValidator> validators,
                                  long tourId) throws SQLException {
        Tour tour = repository.loadTour(tourId);
        if (tour == null) {
            System.out.println("Тур id=" + tourId + " не найден.");
            return;
        }
        runValidators(tour, validators);
    }

    private static void checkAll(TourRepository repository, List<TourValidator> validators)
            throws SQLException {
        for (Tour tour : repository.loadAll()) {
            runValidators(tour, validators);
        }
    }

    /**
     * Прогон валидаторов по туру (бизнес-логика из пакета tours, КТ3).
     */
    private static void runValidators(Tour tour, List<TourValidator> validators) {
        System.out.println("=== Тур \"" + tour.getTitle() + "\" (id " + tour.getTourId() + ") ===");
        int totalErrors = 0;
        for (TourValidator validator : validators) {
            List<String> errors = validator.validate(tour);
            totalErrors += errors.size();
            for (String error : errors) {
                System.out.println("[" + validator.getClass().getSimpleName() + "] " + error);
            }
        }
        System.out.println(totalErrors == 0
                ? "Ошибок не найдено. Тур корректен."
                : "Итого ошибок: " + totalErrors);
    }

    private static void publishTour(TourRepository repository, List<TourValidator> validators,
                                    long tourId) throws SQLException {
        Tour tour = repository.loadTour(tourId);
        if (tour == null) {
            System.out.println("Тур id=" + tourId + " не найден.");
            return;
        }
        if (tour.getStatus() == TourStatus.PUBLISHED) {
            System.out.println("Тур \"" + tour.getTitle() + "\" уже опубликован: "
                    + tour.getPublishUrl());
            return;
        }
        int totalErrors = 0;
        for (TourValidator validator : validators) {
            totalErrors += validator.validate(tour).size();
        }
        if (totalErrors > 0) {
            System.out.println("Публикация отменена: тур содержит " + totalErrors
                    + " ошибок. Состояние БД не изменено.");
            return;
        }
        tour.markReady();
        tour.publish();
        repository.publishTour(tour.getTourId(), tour.getPublishUrl());
        System.out.println("Тур \"" + tour.getTitle() + "\" опубликован по ссылке "
                + tour.getPublishUrl() + ". Изменения сохранены в БД.");
    }

    /**
     * addhall <тур> <имя> <url> <ext> <w> <h> <целевой зал> — добавляет зал
     * и точку перехода одной транзакцией.
     */
    private static void addHall(TourRepository repository, String[] parts) throws SQLException {
        if (parts.length != 8) {
            System.out.println("Формат: addhall <тур> <имя> <url> <ext> <w> <h> <целевой зал>");
            return;
        }
        long tourId = Long.parseLong(parts[1]);
        String name = parts[2];
        String url = parts[3];
        String ext = parts[4];
        int width = Integer.parseInt(parts[5]);
        int height = Integer.parseInt(parts[6]);
        long targetHallId = Long.parseLong(parts[7]);
        try {
            long hallId = repository.addHallWithTransition(tourId, name, url, ext,
                    width, height, targetHallId);
            System.out.println("Создан зал " + hallId + " («" + name + "») с точкой перехода в зал "
                    + targetHallId + ". Транзакция зафиксирована.");
        } catch (SQLException e) {
            System.out.println("Транзакция отменена, БД в исходном состоянии. Причина: "
                    + e.getMessage());
        }
    }
}
