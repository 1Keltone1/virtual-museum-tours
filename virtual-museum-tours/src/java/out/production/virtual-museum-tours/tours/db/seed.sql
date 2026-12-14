-- ============================================================================
-- Демонстрационные данные для «Создание виртуальных экскурсий для музеев»
-- Загружать ПОСЛЕ schema.sql:  psql -d museum_tours -f seed.sql
--
-- Данные согласованы с демонстрацией КТ3 (DemoTour): залы корректного тура
-- 101-103, залы тура с ошибками 301-305. Включены случаи для тестирования:
-- корректный тур, тур с ошибками, граничные случаи (один зал без точек,
-- панорамы на границе допуска соотношения 2:1).
-- ============================================================================

-- Тур 1 — корректный: три зала, кольцо переходов, один экспонат с тремя медиа
INSERT INTO tour (id, title, status) VALUES
    (1, 'Классическая экспозиция', 'DRAFT');

INSERT INTO hall (id, tour_id, name, panorama_url, panorama_ext, panorama_width, panorama_height) VALUES
                                                                                                      (101, 1, 'Входной зал',      'pano/hall101.jpg', 'jpg', 4096, 2048),
                                                                                                      (102, 1, 'Зал портретов',    'pano/hall102.png', 'png', 4096, 2048),
                                                                                                      (103, 1, 'Зал пейзажей',     'pano/hall103.jpg', 'jpg', 4096, 2048);

-- Кольцо: 101 -> 102 -> 103 -> 101 (как в демо-туре КТ3)
INSERT INTO transition_point (id, hall_id, target_hall_id, x_coord, y_coord) VALUES
                                                                                 (11, 101, 102, 72.5, 50.0),
                                                                                 (12, 102, 103, 30.0, 55.5),
                                                                                 (13, 103, 101, 50.0, 82.0);

INSERT INTO exhibit (id, tour_id, name, description) VALUES
    (601, 1, 'Бронзовая статуэтка Афины',
     'Бронзовая статуэтка богини Афины. Греция, копия IV в. до н. э. Высота 34 см.');

INSERT INTO exhibit_point (id, hall_id, exhibit_id, x_coord, y_coord) VALUES
    (61, 102, 601, 45.5, 60.0);

INSERT INTO media_file (id, file_url, media_type) VALUES
                                                      (801, 'media/audio/athena_audio.mp3',  'AUDIO'),
                                                      (802, 'media/photo/athena_hi.jpg',     'PHOTO'),
                                                      (803, 'media/model/athena_bust.glb',   'MODEL_3D');

-- Один и тот же аудиофайл дополнительно подключён к карточке второго экспоната
-- (обоснование связи M:N из КТ2: медиафайл может использоваться несколькими
-- экспонатами)
INSERT INTO exhibit (id, tour_id, name, description) VALUES
    (602, 1, 'Фронтон храма Афины (макет)',
     'Макет фронта храма Афины в масштабе 1:20. Демонстрируется вместе со статуэткой.');

INSERT INTO exhibit_point (id, hall_id, exhibit_id, x_coord, y_coord) VALUES
    (62, 103, 602, 62.0, 48.0);

INSERT INTO exhibit_media (exhibit_id, media_id, display_order) VALUES
                                                                    (601, 801, 1), (601, 802, 2), (601, 803, 3),
                                                                    (602, 801, 1);

-- Тур 2 — тур с ошибками (случаи для негативных тестов):
--   зал 301  — недопустимое расширение .gif;
--   зал 302  — неверное соотношение сторон 1:1;
--   точка 23 — петля (303 -> 303);
--   зал 305  — изолирован: нет ни входящих, ни исходящих переходов (тупик).
INSERT INTO tour (id, title, status) VALUES
    (2, 'Пробный тур (с ошибками)', 'DRAFT');

INSERT INTO hall (id, tour_id, name, panorama_url, panorama_ext, panorama_width, panorama_height) VALUES
                                                                                                      (301, 2, 'Вестибюль',          'pano/hall301.gif', 'gif', 4096, 2048),
                                                                                                      (302, 2, 'Библиотека',         'pano/hall302.jpg', 'jpg', 1024, 1024),
                                                                                                      (303, 2, 'Гобеленовый зал',    'pano/hall303.jpg', 'jpg', 4096, 2048),
                                                                                                      (304, 2, 'Конференц-зал',      'pano/hall304.jpg', 'jpg', 4096, 2048),
                                                                                                      (305, 2, 'Кабинет реставрации','pano/hall305.jpg', 'jpg', 4096, 2048);

INSERT INTO transition_point (id, hall_id, target_hall_id, x_coord, y_coord) VALUES
                                                                                 (21, 301, 302, 50.0, 50.0),
                                                                                 (22, 302, 301, 80.0, 20.0),
                                                                                 (23, 303, 303, 55.0, 60.0),  -- петля
                                                                                 (24, 304, 303, 40.0, 30.0);

-- Тур 3 — граничный случай: один зал, точек перехода нет
INSERT INTO tour (id, title, status) VALUES
    (3, 'Мини-тур из одного зала', 'DRAFT');

INSERT INTO hall (id, tour_id, name, panorama_url, panorama_ext, panorama_width, panorama_height) VALUES
    (401, 3, 'Единственный зал', 'pano/hall401.jpg', 'jpg', 4096, 2048);

-- Тур 4 — граничные значения допуска соотношения сторон 2:1 (допуск 0,01):
--   зал 501 — 2038/1024 = 1,990234375, отклонение 0,0098 — внутри допуска;
--   зал 502 — 2037/1024 = 1,9892578125, отклонение 0,0107 — вне допуска.
INSERT INTO tour (id, title, status) VALUES
    (4, 'Граничные пропорции панорам', 'DRAFT');

INSERT INTO transition_point (id, hall_id, target_hall_id, x_coord, y_coord) VALUES
                                                                                 (31, 501, 502, 50.0, 50.0),
                                                                                 (32, 502, 501, 50.0, 50.0);

INSERT INTO hall (id, tour_id, name, panorama_url, panorama_ext, panorama_width, panorama_height) VALUES
                                                                                                      (501, 4, 'Зал с панорамой на границе допуска', 'pano/hall501.jpg', 'jpg', 2038, 1024),
                                                                                                      (502, 4, 'Зал с панорамой вне допуска',        'pano/hall502.jpg', 'jpg', 2037, 1024);

-- Синхронизация identity-последовательностей с явно заданными id:
-- чтобы новые записи (например, зал из транзакционной операции) получали
-- id, продолжающий нумерацию
SELECT setval(pg_get_serial_sequence('tour', 'id'),             (SELECT max(id) FROM tour));
SELECT setval(pg_get_serial_sequence('hall', 'id'),             (SELECT max(id) FROM hall));
SELECT setval(pg_get_serial_sequence('transition_point', 'id'), (SELECT max(id) FROM transition_point));
SELECT setval(pg_get_serial_sequence('exhibit', 'id'),          (SELECT max(id) FROM exhibit));
SELECT setval(pg_get_serial_sequence('exhibit_point', 'id'),    (SELECT max(id) FROM exhibit_point));
SELECT setval(pg_get_serial_sequence('media_file', 'id'),       (SELECT max(id) FROM media_file));
