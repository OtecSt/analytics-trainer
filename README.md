# Analytics Trainer — МИФИ, Кейс 1

Бэкенд-сервис веб-приложения-тренажёра для аналитиков. Позволяет проходить
задания трёх типов (тестовые, поиск ошибок, открытые), фиксирует попытки,
автоматически проверяет ответы и ведёт прогресс по тренажёрам и общему рейтингу.

Реализованы все обязательные функции кейса + бонусы Критерия 7:
**автоматическая проверка ответов всех трёх типов заданий** и **лидерборд**.

---

## Стек

| Слой              | Технология                                  |
|-------------------|---------------------------------------------|
| Язык / JDK        | Java 21                                     |
| Web               | **Javalin 6** (на Jetty), без Spring        |
| JSON              | Jackson 2.17 + JSR-310                      |
| СУБД              | PostgreSQL 16                               |
| Доступ к БД       | JDBI 3 + HikariCP                           |
| Миграции          | Flyway 10 (включая сидовый контент)         |
| Аутентификация    | JWT (auth0/java-jwt) + BCrypt (Favre)       |
| Сборка            | Maven 3.9 (maven-shade → fat jar)           |
| Контейнеризация   | Docker, docker-compose                      |
| Тесты             | JUnit 5 + Testcontainers                    |

> Spring и Spring Boot **не используются** в соответствии с ограничениями кейса.

---

## Архитектура

Слоистая, всё DI-проводится вручную в `Main.java`.

```
HTTP request ──► ApiServer (Javalin)
              ──► Controller (валидация формы, парсинг path/query)
              ──► Service (бизнес-логика, транзакции, оркестрация)
              ──► Grader (стратегия по TaskType)              ─┐
              ──► Repository (только SQL через JDBI Handle)   ─┴─► PostgreSQL
              ──► Domain (record-и + enum)
```

**Стратегии оценивания** (`grader/`) — изолированы от сервиса; добавление
нового типа задания = новый класс `XxxGrader implements Grader` + регистрация
в `GraderRegistry`.

---

## Модель данных

### Сущности и связи

```
   users 1───────N attempts N───────1 tasks
       │                                  │
       │                                  N
       │                              task_options  (для TEST)
       │                                  │
       └─────N user_task_progress N──────┘
                                          │
                                          N
                                       trainers
```

| Таблица            | Ключевые поля |
|--------------------|---------------|
| `users`            | id, username UNIQUE, password_hash (bcrypt), role (USER/ADMIN), `total_score` (cached), created_at |
| `trainers`         | id, slug UNIQUE, title, description, position |
| `tasks`            | id, trainer_id FK, type (TEST/BUG_HUNT/OPEN), title, statement, points, position, `expected_open_answer` (для OPEN), `expected_markers` text[] (для BUG_HUNT), `bug_penalty` |
| `task_options`     | id, task_id FK, label, is_correct, position (для TEST) |
| `attempts`         | id, user_id FK, task_id FK, status (CORRECT/PARTIAL/INCORRECT/PENDING_REVIEW), score, `payload` JSONB, feedback, created_at, evaluated_at |
| `user_task_progress`| (user_id, task_id) PK, best_score, best_attempt_id, attempts_count, updated_at |

CHECK-ограничения дублируют валидацию статусов и значений на уровне СУБД.

### Жизненный цикл попытки

```
POST /api/tasks/{id}/attempts {"answer": {...}}
         │
         ▼
  TaskRepository.findById  (404 если нет задания)
         │
         ▼
  GraderRegistry.forType(task.type).grade(task, options, answer)
         │
         ├── TEST     : полный балл, если множества выбранных и правильных совпали
         ├── BUG_HUNT : raw = trueHits/|expected| − falsePositives × bug_penalty,
         │              clamped[0..1] × points
         └── OPEN     : нормализованное сравнение с expected_open_answer;
                        нет эталона → status=PENDING_REVIEW
         │
         ▼
  AttemptRepository.create  (сохранение попытки и payload как JSONB)
         │
         ▼
  ProgressRepository: best_score = MAX(старый, новый) (UPSERT)
         │
         ▼
  UserRepository.addToTotalScore(delta = max(0, score − previousBest))
```

Вся последовательность — одна JDBI-транзакция. Повторная попытка с худшим
результатом не уменьшает `best_score` и `total_score` — это инвариант бизнес-логики.

---

## REST API

Все защищённые эндпоинты требуют JWT в `Authorization: Bearer <token>`.

| Метод | Путь | Кто | Назначение |
|-------|------|-----|------------|
| POST  | `/api/auth/register`           | public | Регистрация (роль USER) |
| POST  | `/api/auth/login`              | public | Вход → JWT |
| GET   | `/api/trainers`                | USER   | Список тренажёров с прогрессом |
| GET   | `/api/trainers/{id}`           | USER   | Детали тренажёра + список заданий |
| GET   | `/api/tasks/{id}`              | USER   | Карточка задания (без `is_correct` в options) |
| POST  | `/api/tasks/{id}/attempts`     | USER   | Отправить ответ → автогрейдинг + прогресс |
| GET   | `/api/me`                      | USER   | Личный кабинет: общий счёт, прогресс по тренажёрам |
| GET   | `/api/me/attempts?limit=50`    | USER   | История моих попыток |
| GET   | `/api/me/attempts/{id}`        | USER   | Конкретная попытка (только своя) |
| GET   | `/api/leaderboard?limit=20`    | public | Топ N пользователей по `total_score` (бонус) |
| GET   | `/healthz`                     | public | Liveness |

### Форматы payload ответа в `POST /api/tasks/{id}/attempts`

```jsonc
// TEST
{ "answer": { "selectedOptionIds": [12, 15] } }

// BUG_HUNT
{ "answer": { "foundMarkers": ["double_where", "having_vs_where"] } }

// OPEN
{ "answer": { "text": "SELECT ... FROM ..." } }
```

(поле `answer` опционально — можно отправлять плоский payload в корне)

---

## Запуск

### Через Docker Compose (рекомендуется)

```bash
git clone https://github.com/<username>/analytics-trainer.git
cd analytics-trainer
cp .env.example .env       # опционально отредактировать секреты
docker compose up --build
```

После старта:
- API: `http://localhost:8080`
- Админ: `admin / admin123` (создаётся идемпотентно, переопределяется через `ADMIN_USERNAME`/`ADMIN_PASSWORD`)
- Сидовый контент: 3 тренажёра × 3-4 задания (10 заданий всего) загружаются Flyway при первом старте.

### End-to-end проверка

```bash
bash scripts/smoke-e2e.sh
```

Скрипт проходит: регистрация → список тренажёров → детали → попытка с неверным ответом → проверка `total_score=0` → попытка BUG_HUNT с частичным кредитом → история попыток → лидерборд → дубль регистрации (409) → неверный логин (401).

### Локально без Docker

```bash
export DB_HOST=localhost DB_NAME=trainer DB_USER=trainer DB_PASSWORD=trainer
export JWT_SECRET="please-change-me-to-32+chars-random-secret"
mvn -DskipTests package
java -jar target/analytics-trainer.jar
```

---

## Сидовый контент (V3 миграция)

Три тренажёра, по 3-4 задания в каждом:

| Тренажёр | Slug | TEST | BUG_HUNT | OPEN |
|----------|------|------|----------|------|
| SQL для аналитика       | `sql-basics`      | DISTINCT vs GROUP BY | 4 ошибки в SELECT … GROUP BY | топ-5 продуктов по выручке (с эталоном) |
| Excel: формулы и сводные| `excel-formulas`  | AVERAGEIF/AVERAGEIFS | ВПР с приближённым сопоставлением | сетап сводной таблицы |
| Метрики продукта        | `product-metrics` | Retention vs Bounce  | DAU/MAU sticky-метрика     | воронка покупки + 3 метрики онлайн-магазина (без эталона → PENDING_REVIEW) |

Содержание задано через SQL в миграции и легко расширяется.

---

## Тесты

| Тест | Тип | Что проверяется |
|---|---|---|
| `TestGraderTest`     | unit        | Точное совпадение множества, отказы при extra/empty, валидация payload |
| `BugHuntGraderTest`  | unit        | Полный балл, частичный кредит, штраф за false-positive, дубли не инфлируют, edge cases |
| `OpenGraderTest`     | unit        | Эталон совпадает / не совпадает, нормализация регистра/пунктуации, PENDING_REVIEW без эталона |
| `AuthServiceIT`      | integration | register/login/duplicate, валидация username, ensureAdmin |
| `SubmitFlowIT`       | integration | Полный submit: TEST/BUG_HUNT/OPEN, обновление `best_score` и `total_score`, инвариант «худшая попытка не уменьшает» |
| `LeaderboardIT`      | integration | Сортировка по `total_score` desc, исключение ADMIN из списка |

```bash
mvn test                    # юнит + integration (для IT нужен Docker)
mvn -Dtest='*Test' test     # только юнит, без Testcontainers
```

---

## Соответствие критериям оценивания

| Критерий | Реализация |
|---|---|
| 1. Соответствие кейсу (10) | Все 6 функций: регистрация и аутентификация, список тренажёров, прохождение трёх типов заданий, фиксация результатов, начисление баллов, личный кабинет с прогрессом. |
| 2. Корректность бизнес-логики (10) | Атомарный submit-флоу, инвариант «best_score не уменьшается», `total_score` пересчитывается по дельте, CHECK-ограничения в БД, юнит- и integration-тесты на эту логику. |
| 3. Глубина технической реализации (10) | 11 REST-эндпоинтов, 6 сущностей с FK-связями и индексами, JSONB для payload, версионные миграции Flyway. |
| 4. Структура и качество кода (10) | Чёткое разделение controller/service/grader/repository/domain. Strategy-pattern в `grader/`. README с инструкцией. |
| 5. Практическая применимость (10) | `docker compose up --build` поднимает БД и приложение целиком, healthcheck PostgreSQL, e2e smoke-скрипт, сиды загружаются автоматически. |
| 6. Полнота модели и сценариев (10) | Все 4 сущности (User, Task, Attempt, UserTaskProgress) + Trainer и TaskOption. Поддерживаются все три типа заданий и обе ветки автогрейдинга OPEN. |
| 7. Бонус (+10) | (а) Автоматическая проверка для всех трёх типов заданий (явное требование кейса), (б) Лидерборд `/api/leaderboard` с rank по `total_score`, (в) Различение полного/частичного/нулевого/PENDING_REVIEW статусов попытки. |

Самооценка: 60 + 10 = 70 баллов.

---

## Безопасность

- Пароли — BCrypt с cost 12, сырой пароль не логируется.
- JWT подписан HMAC-SHA256, секрет ≥16 символов, TTL настраивается через `JWT_TTL_MINUTES`.
- В `GET /api/tasks/{id}` поле `is_correct` намеренно не отдаётся — клиент не должен видеть правильные варианты до попытки.
- В `expected_open_answer` (эталон для OPEN) тоже не отдаётся — отдаётся только флаг `hasAutoGrading`.
- Чужая попытка возвращает 404 (не 403), чтобы не раскрывать существование чужих ресурсов.

---

## Расширения

- **Админский CRUD**: добавить `AdminController` с операциями `POST/PUT/DELETE` на `trainers` и `tasks` под `requireRole(ADMIN)`.
- **Ручная проверка PENDING_REVIEW**: эндпоинт для ADMIN `POST /api/admin/attempts/{id}/review {score, status, feedback}`, обновляющий `attempts` и пересчитывающий `user_task_progress`.
- **Категории и теги** заданий: `tasks.tags text[]` + фильтр `GET /api/tasks?tag=...`.
- **Бейджи**: таблица `badges` + `user_badges`, проверка достижений в `AttemptService` после submit.
