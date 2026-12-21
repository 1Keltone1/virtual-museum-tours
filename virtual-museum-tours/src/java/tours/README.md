# Исходный код КТ4 - «Создание виртуальных экскурсий для музеев»

Консольное приложение на Java 21 с постоянным хранением данных в PostgreSQL 16.
Реализует операции проверки тура (формат панорам, связи точек перехода,
связность графа), публикацию тура и добавление зала с точкой перехода
одной транзакцией.

## Структура проекта

```
репозиторий (корень)
├── db/                        # schema.sql, seed.sql, queries.sql
├── models/                    # er_physical.puml, er_physical.png
├── src/java/
│   ├── README.md              # этот файл
│   ├── lib/                   # postgresql-42.7.4.jar (скачивается, в Git не входит)
│   ├── tours/                 # пакет tours: ООП-версия КТ3 (16 классов)
│   └── tours/db/              # пакет tours.db: ConsoleApp, Db, TourRepository
├── tests/                     # test_cases.md - протокол из 17 сценариев
└── vcs/                       # git_log.txt, repo_url.txt
```

## Версии и зависимости

- **JDK**: 21 (LTS), например Eclipse Temurin 21
- **СУБД**: PostgreSQL 16
- **JDBC-драйвер**: `postgresql-42.7.4.jar` — скачать один раз
  https://repo1.maven.org/maven2/org/postgresql/postgresql/42.7.4/postgresql-42.7.4.jar
  и положить в `src/java/lib/`
- **Клиент БД**: DBeaver или `psql`

## Шаг 1. Создание базы данных и загрузка данных

Команды выполняются из корня репозитория (в psql или DBeaver → Execute Script):

```sql
CREATE DATABASE museum_tours ENCODING 'UTF8';
```

```bash
psql -U postgres -d museum_tours -f db/schema.sql    # 7 таблиц, ключи, индексы
psql -U postgres -d museum_tours -f db/seed.sql      # 4 тура и демо-данные
```

Проверка: в базе museum_tours созданы 7 таблиц (tour, hall, transition_point,
exhibit, exhibit_point, media_file, exhibit_media) и 4 тура (id 1–4).
Контрольные запросы — `db/queries.sql`.

Имя базы `museum_tours` совпадает со значением по умолчанию DB_URL в Db.java.
Если создаёте базу с другим именем, задайте DB_URL при запуске (шаг 3).

## Шаг 2. Настройка подключения

Параметры читаются из переменных окружения, пароль не хранится в коде
и не попадает в репозиторий:

| Переменная   | Значение по умолчанию (Db.java)               | Описание        |
|--------------|-----------------------------------------------|-----------------|
| DB_URL       | jdbc:postgresql://localhost:5432/museum_tours | JDBC-адрес базы |
| DB_USER      | postgres                                      | Имя пользователя|
| DB_PASSWORD  | (пусто)                                       | Пароль          |

Windows (cmd):
```
set DB_URL=jdbc:postgresql://localhost:5432/museum_tours
set DB_USER=postgres
set DB_PASSWORD=<ваш_пароль>
```

Windows (PowerShell):
```
$env:DB_URL="jdbc:postgresql://localhost:5432/museum_tours"
$env:DB_USER="postgres"
$env:DB_PASSWORD="<ваш_пароль>"
```

Linux/macOS (bash):
```
export DB_URL=jdbc:postgresql://localhost:5432/museum_tours
export DB_USER=postgres
export DB_PASSWORD=<ваш_пароль>
```

## Шаг 3. Компиляция и запуск с JDBC-драйвером

Сборка — из каталога `src/java` (драйвер лежит в `src/java/lib/`):

```bash
cd src/java
javac -encoding UTF-8 -cp lib/postgresql-42.7.4.jar -d out \
  tours/*.java tours/db/*.java
```

Демонстрация КТ3 (данные в памяти, БД не нужна):

```bash
java -cp "out;lib/postgresql-42.7.4.jar" tours.Main
```

Консольное приложение КТ4 — класс **`tours.db.ConsoleApp`** (нужны база из
шага 1 и переменные из шага 2):

```bash
java -cp "out;lib/postgresql-42.7.4.jar" tours.db.ConsoleApp
```

На Linux/macOS разделитель classpath — `:` вместо `;`.
Ожидаемый вывод при старте ConsoleApp:

```
Подключение к БД выполнено. Введите help для списка команд.
Команды: tours | check <id> | checkall | publish <id> | addhall ... | help | exit
```

## Команды консольного приложения

| Команда | Действие |
|---------|----------|
| `tours` | список туров со статусами и ссылками |
| `check <id>` | проверить тур всеми тремя валидаторами |
| `checkall` | проверить все туры |
| `publish <id>` | проверить и опубликовать тур (транзакция) |
| `addhall <тур> <имя> <url> <ext> <w> <h> <целевой_зал>` | добавить зал с точкой перехода (транзакция) |
| `help`, `exit` | справка / выход |

**Ограничение парсера.** Имя зала в команде addhall — одним словом, без
пробелов и кавычек (например, `Новый_зал`): ConsoleApp разделяет ввод через
`split("\\s+")` и кавычки не обрабатывает.

## Как повторить публикацию и проверить результат запросом Q1

1. Убедитесь, что тур 1 ещё не опубликован: выполните Q1
   (`db/queries.sql`, первый запрос — статусы всех туров) или команду `tours`.
2. В ConsoleApp выполните `publish 1`. Ожидаемый вывод:
   `Тур "Классическая экспозиция" опубликован по ссылке https://tours.example.ru/t/1. Изменения сохранены в БД.`
3. Проверьте результат запросом Q1 (psql или DBeaver):
   `psql -U postgres -d museum_tours -f db/queries.sql` — строка id=1 должна
   вернуть `PUBLISHED` и `https://tours.example.ru/t/1` в столбце publish_url.
4. Повторяемость: выйдите (`exit`), запустите ConsoleApp снова, выполните
   `tours` — статус PUBLISHED и ссылка сохраняются после перезапуска
   (интеграционный сценарий T-12).
5. Чтобы повторить публикацию с чистого состояния, пересоздайте базу
   (DROP/CREATE + schema.sql + seed.sql) и выполните `publish 1` заново.

## Порядок прогона протокола тестирования

Полный протокол из 17 сценариев — `tests/test_cases.md`. Рекомендуемый порядок:

1. Неизменяющие сценарии (T-01…T-11, T-13, T-16, T-17): команды `check`,
   отказные `publish`, SQL-проверки ограничений.
2. Изменяющие сценарии (T-12, T-14, T-15): `publish 1`, `addhall`,
   перезапуск программы, сверка через SQL.

**Важно для T-14.** Протокол фиксирует идентификаторы, получаемые на чистой
базе: зал 503 (после seed максимум hall.id = 502) и точку перехода 25
(максимум transition_point.id = 24). Identity-последовательности PostgreSQL
не откатываются при отклонённой вставке: каждая попытка T-03/T-11 расходует
один номер. Поэтому перед прогоном T-14 пересоздайте базу — иначе номера
будут смещены (504, 505, …).

## Запуск в IntelliJ IDEA

1. Откройте папку репозитория, пометьте `src/java` как Sources Root.
2. File → Project Structure → Libraries → «+» → Java → выберите
   `src/java/lib/postgresql-42.7.4.jar`.
3. Run → Edit Configurations → ConsoleApp → Environment variables:
   `DB_URL=jdbc:postgresql://localhost:5432/museum_tours;DB_USER=postgres;DB_PASSWORD=<ваш_пароль>`
4. Запустите `tours.db.ConsoleApp.main()`.

## Ключевые свойства реализации

- Все SQL-запросы параметризованы (PreparedStatement) — исключены SQL-инъекции.
- Изменяющие операции выполняются в транзакциях (setAutoCommit(false) /
  commit / rollback) — атомарность подтверждена сценарием T-15.
- Пароли читаются из переменных окружения, в коде и репозитории не хранятся.
- Слои разделены: ввод — ConsoleApp (пакет tours.db), бизнес-логика —
  валидаторы пакета tours, данные — TourRepository (пакет tours.db).

## Ограничения реализации

- Подключение к БД создаётся один раз на сеанс без пула соединений
  (для веб-версии потребуется пул, например HikariCP).
- Агрегат Tour загружается отдельным запросом на каждую таблицу без
  JOIN-агрегации (при текущих объёмах данных это не влияет на производительность).
- Версионирование схемы выполняется вручную скриптом schema.sql без
  инструмента миграций (Flyway/Liquibase).
