package tours.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Подключение к СУБД. Параметры берутся из переменных окружения,
 * реальные пароли не хранятся в коде и не попадают в репозиторий.
 */
public final class Db {

    private Db() {
    }

    /**
     * Создаёт подключение по JDBC.
     * DB_URL      — адрес базы (по умолчанию локальный PostgreSQL);
     * DB_USER     — имя пользователя;
     * DB_PASSWORD — пароль (можно не задавать при локальном trust-доступе).
     */
    public static Connection getConnection() throws SQLException {
        String url = envOrDefault("DB_URL",
                "jdbc:postgresql://localhost:5432/museum_tours");
        String user = envOrDefault("DB_USER", "postgres");
        String password = envOrDefault("DB_PASSWORD", "");
        return DriverManager.getConnection(url, user, password);
    }

    private static String envOrDefault(String name, String defaultValue) {
        String value = System.getenv(name);
        return (value == null || value.isBlank()) ? defaultValue : value;
    }
}
