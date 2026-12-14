-- ============================================================================
-- Запросы для проверки состояния БД и результатов операций.
-- Использовались при тестировании (см. tests/test_cases.md).
-- ============================================================================

-- Q1. Список туров и их статусы (проверка публикации после перезапуска)
SELECT id, title, status, publish_url
FROM tour
ORDER BY id;

-- Q2. Залы тура с параметрами панорам (исходные данные операции
-- «Проверить формат панорам»)
SELECT id, name, panorama_url, panorama_ext,
       panorama_width, panorama_height,
       round(panorama_width::numeric / panorama_height, 6) AS ratio
FROM hall
WHERE tour_id = 1
ORDER BY id;

-- Q3. Точки перехода тура с признаком петли (исходные данные алгоритма № 1)
SELECT p.id, p.hall_id, p.target_hall_id,
       CASE WHEN p.hall_id = p.target_hall_id
            THEN 'ПЕТЛЯ' ELSE '-' END AS flag
FROM transition_point p
JOIN hall h ON p.hall_id = h.id
WHERE h.tour_id = 2
ORDER BY p.id;

-- Q4. Тупики: залы без исходящих переходов (алгоритм № 2)
SELECT h.id, h.name
FROM hall h
WHERE h.tour_id = 2
  AND NOT EXISTS (SELECT 1 FROM transition_point p WHERE p.hall_id = h.id)
ORDER BY h.id;

-- Q5. Достижимость залов из зала 101 (рекурсивный CTE — контроль алгоритма № 2)
WITH RECURSIVE reachable(hall_id) AS (
    SELECT 101::bigint
    UNION
    SELECT p.target_hall_id
    FROM transition_point p
    JOIN reachable r ON p.hall_id = r.hall_id
)
SELECT hall_id FROM reachable ORDER BY hall_id;

-- Q6. Содержимое карточки экспоната 601 (порядок отображения медиа)
SELECT e.name AS exhibit, mf.id AS media_id, mf.media_type, mf.file_url,
       em.display_order
FROM exhibit e
JOIN exhibit_media em ON em.exhibit_id = e.id
JOIN media_file  mf ON mf.id = em.media_id
WHERE e.id = 601
ORDER BY em.display_order;

-- Q7. Счётчики записей по всем таблицам (проверка согласованности данных)
SELECT 'tour'             AS tbl, count(*) FROM tour
UNION ALL SELECT 'hall',             count(*) FROM hall
UNION ALL SELECT 'transition_point', count(*) FROM transition_point
UNION ALL SELECT 'exhibit',          count(*) FROM exhibit
UNION ALL SELECT 'exhibit_point',    count(*) FROM exhibit_point
UNION ALL SELECT 'media_file',       count(*) FROM media_file
UNION ALL SELECT 'exhibit_media',    count(*) FROM exhibit_media
ORDER BY tbl;

-- Q8. Точек перехода в туре 3 — пустой набор (граничный случай)
SELECT count(*) AS transition_points_in_tour3
FROM transition_point p
JOIN hall h ON p.hall_id = h.id
WHERE h.tour_id = 3;
