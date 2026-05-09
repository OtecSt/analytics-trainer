-- =============================================================================
-- Сидовый контент: 3 тренажёра × (1 TEST + 1 BUG_HUNT + 1-2 OPEN) = 10 заданий
-- Сценарий: задания берутся из открытых источников и переформулированы.
-- Все задания имеют автопроверку (часть OPEN — без эталонного ответа,
-- идут в PENDING_REVIEW, что демонстрирует обработку обоих веток).
-- =============================================================================

INSERT INTO trainers(slug, title, description, position) VALUES
  ('sql-basics',     'SQL для аналитика',          'Базовые SELECT, JOIN, агрегации, группировки.', 1),
  ('excel-formulas', 'Excel: формулы и сводные',   'Условные функции, ВПР, сводные таблицы.',       2),
  ('product-metrics','Метрики продукта',           'DAU/MAU, retention, воронки, юнит-экономика.',  3);

-- =================================================================== SQL
-- TEST
WITH t AS (
  INSERT INTO tasks(trainer_id, type, title, statement, points, position)
  SELECT id, 'TEST',
         'SELECT DISTINCT',
         'Какая команда вернёт уникальные значения колонки `country` из таблицы `users`?',
         10, 1
    FROM trainers WHERE slug = 'sql-basics'
  RETURNING id
)
INSERT INTO task_options(task_id, label, is_correct, position)
SELECT id, label, is_correct, pos FROM t,
  (VALUES
    ('SELECT UNIQUE country FROM users',  FALSE, 1),
    ('SELECT DISTINCT country FROM users', TRUE, 2),
    ('SELECT country FROM users GROUP BY country', TRUE, 3),
    ('SELECT * FROM users WHERE country IS UNIQUE', FALSE, 4)
  ) AS opts(label, is_correct, pos);

-- BUG_HUNT
INSERT INTO tasks(trainer_id, type, title, statement, points, position, expected_markers, bug_penalty)
SELECT id, 'BUG_HUNT',
       'Найдите ошибки в SQL',
       E'Найдите все ошибки в запросе ниже.\n\nSELECT user_id, SUM(amount)\n  FROM orders\n  WHERE status = ''paid''\n  GROUP BY 1\n  WHERE amount > 100\n  ORDER BY status DESC;\n\nОтправьте список маркеров найденных ошибок:\n  - "double_where" — два WHERE подряд\n  - "having_vs_where" — фильтр по агрегату должен идти в HAVING\n  - "order_by_wrong_column" — ORDER BY ссылается на колонку, не выбранную в SELECT после агрегации\n  - "missing_alias" — отсутствует алиас у SUM(amount)',
       15, 2,
       ARRAY['double_where','having_vs_where','order_by_wrong_column'],
       0.25
  FROM trainers WHERE slug = 'sql-basics';

-- OPEN
INSERT INTO tasks(trainer_id, type, title, statement, points, position, expected_open_answer)
SELECT id, 'OPEN',
       'Топ-5 продуктов по выручке',
       E'Напишите SQL, возвращающий топ-5 продуктов по выручке за 2025 год.\n\nТаблицы:\n  orders(id, product_id, amount, created_at)\n\nЭталонная нормализованная форма ответа (для автопроверки): ключевые слова без учёта регистра и пробелов.\n\nПодсказка: используйте SUM(amount), GROUP BY, ORDER BY DESC, LIMIT 5.',
       20, 3,
       'select product_id sum(amount) from orders where created_at between ''2025-01-01'' and ''2025-12-31'' group by product_id order by sum(amount) desc limit 5'
  FROM trainers WHERE slug = 'sql-basics';

-- =================================================================== EXCEL
WITH t AS (
  INSERT INTO tasks(trainer_id, type, title, statement, points, position)
  SELECT id, 'TEST',
         'Условное среднее',
         'Какая функция Excel вычисляет среднее по диапазону с учётом условия?',
         10, 1
    FROM trainers WHERE slug = 'excel-formulas'
  RETURNING id
)
INSERT INTO task_options(task_id, label, is_correct, position)
SELECT id, label, is_correct, pos FROM t,
  (VALUES
    ('AVG()',         FALSE, 1),
    ('AVERAGEIF()',   TRUE,  2),
    ('AVERAGEIFS()',  TRUE,  3),
    ('SUMIF()',       FALSE, 4)
  ) AS opts(label, is_correct, pos);

INSERT INTO tasks(trainer_id, type, title, statement, points, position, expected_markers, bug_penalty)
SELECT id, 'BUG_HUNT',
       'Ошибки в формуле ВПР',
       E'Найдите все ошибки в формуле ниже.\n\n=ВПР(A2; D:F; 4; 1)\n\nКонтекст: нужно подтянуть точное соответствие из 3-колоночного диапазона D:F и вернуть значение из 3-й колонки.\n\nСписок маркеров:\n  - "wrong_col_index" — индекс колонки 4 при ширине 3\n  - "approximate_match" — указано приближённое сопоставление (1) вместо точного (0/ЛОЖЬ)\n  - "absolute_ranges" — отсутствуют абсолютные ссылки на диапазон\n  - "merge_cells" — формула не работает на объединённых ячейках',
       15, 2,
       ARRAY['wrong_col_index','approximate_match'],
       0.25
  FROM trainers WHERE slug = 'excel-formulas';

INSERT INTO tasks(trainer_id, type, title, statement, points, position, expected_open_answer)
SELECT id, 'OPEN',
       'Сводная таблица',
       E'Опишите кратко (одной строкой) сетап сводной таблицы для отчёта "выручка по месяцам и регионам".\n\nЭталонный ответ (для автопроверки сравнивает после нормализации): названия секций сводной без знаков препинания.',
       15, 3,
       'строки регион столбцы месяц значения сумма выручки'
  FROM trainers WHERE slug = 'excel-formulas';

-- =================================================================== METRICS
WITH t AS (
  INSERT INTO tasks(trainer_id, type, title, statement, points, position)
  SELECT id, 'TEST',
         'Метрика удержания',
         'Какие из метрик отражают удержание пользователей в продукте?',
         10, 1
    FROM trainers WHERE slug = 'product-metrics'
  RETURNING id
)
INSERT INTO task_options(task_id, label, is_correct, position)
SELECT id, label, is_correct, pos FROM t,
  (VALUES
    ('Retention rate',         TRUE,  1),
    ('Churn rate (обратная)',  TRUE,  2),
    ('Bounce rate',            FALSE, 3),
    ('Conversion rate',        FALSE, 4)
  ) AS opts(label, is_correct, pos);

INSERT INTO tasks(trainer_id, type, title, statement, points, position, expected_markers, bug_penalty)
SELECT id, 'BUG_HUNT',
       'Ошибки в расчёте DAU/MAU',
       E'Аналитик считает sticky-метрику DAU/MAU так:\n  daily_active_users / monthly_active_users * 100,\nгде MAU = SUM(daily_active_users за 30 дней).\n\nНайдите ошибки:\n  - "sum_vs_unique"   — MAU должен быть числом уникальных пользователей за месяц, а не SUM\n  - "wrong_window"    — окно «30 дней» вместо календарного месяца искажает метрику\n  - "percent_for_sticky" — sticky-метрика по определению — доля (0..1), а не проценты\n  - "missing_timezone"  — таймзона не зафиксирована, ломает агрегацию по дню',
       15, 2,
       ARRAY['sum_vs_unique','wrong_window'],
       0.25
  FROM trainers WHERE slug = 'product-metrics';

-- OPEN с автопроверкой
INSERT INTO tasks(trainer_id, type, title, statement, points, position, expected_open_answer)
SELECT id, 'OPEN',
       'Воронка покупки',
       E'Перечислите этапы стандартной воронки покупки в e-commerce от входа до завершённого заказа (в правильном порядке, через запятую).\n\nАвтопроверка нормализует регистр, пробелы и знаки препинания.',
       15, 3,
       'визит просмотр карточки добавление в корзину переход к оформлению оплата завершённый заказ'
  FROM trainers WHERE slug = 'product-metrics';

-- OPEN без автопроверки → PENDING_REVIEW
INSERT INTO tasks(trainer_id, type, title, statement, points, position, expected_open_answer)
SELECT id, 'OPEN',
       'Три ключевые метрики онлайн-магазина',
       E'Опишите своими словами три ключевые продуктовые метрики онлайн-магазина, обоснуйте выбор.\n\nЭто задание не имеет эталонного ответа — попытка получает статус PENDING_REVIEW (требует ручной проверки).',
       20, 4,
       NULL
  FROM trainers WHERE slug = 'product-metrics';
