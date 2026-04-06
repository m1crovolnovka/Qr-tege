# Event Manager Telegram Bot (Java)

Java Telegram bot for managing real-world event quests between participants using QR codes.

## Features

- Users scan/send QR codes that encode another participant.
- Bot creates a quest (task) between scanner and QR owner, based on chosen difficulty.
- Users send photo/video proof to complete quests.
- Admins review and approve/reject submissions.
- Users can:
  - View how many quests they have completed and with whom.
  - Cancel a quest or request another one.
  - Request a quest with a random participant.
- Admins can:
  - View analytics: total completed quests, per-user stats, etc.

## Tech stack

- Java 17
- Maven
- [telegrambots](https://github.com/rubenlagus/TelegramBots) for Telegram integration
- [ZXing](https://github.com/zxing/zxing) for QR-code decoding

By default, all data is stored in memory (no external database). This is enough for events where the bot runs for the duration of the event. You can later replace the in-memory storage with a real database (PostgreSQL, MySQL, etc.).

## Configuration

The bot reads configuration from environment variables:

- `TELEGRAM_BOT_TOKEN` – bot token from BotFather
- `TELEGRAM_BOT_USERNAME` – bot username (without `@`)
- `ADMIN_IDS` – comma-separated list of Telegram user IDs who are admins (e.g. `123456789,987654321`)

## Build & run

```bash
mvn clean package
java -jar target/eventmanager-bot-1.0.0-SNAPSHOT-jar-with-dependencies.jar
```

Make sure `TELEGRAM_BOT_TOKEN`, `TELEGRAM_BOT_USERNAME`, and `ADMIN_IDS` are set in your environment before running.









Что уже сделано
Я создал для вас готовый Java-проект Telegram-бота Event Manager:

Maven-проект (pom.xml) c зависимостями:
telegrambots – работа с Telegram API
zxing – распознавание QR-кодов
slf4j-simple – логирование
Точка входа EventManagerBotApp – читает токен/юзернейм/админов из переменных окружения, поднимает бота.
Модели:
Difficulty – EASY, MEDIUM, HARD
TaskStatus – статусы задания
UserProfile – профиль пользователя + статистика и партнёры
QuestTask – задание (описание + сложность)
QuestAssignment – связка «сканировавший – владелец QR – задание» со статусом и доказательством
Хранилище InMemoryStorage:
Хранит пользователей, задания и назначения в памяти.
Выдаёт задания по сложности без повторов для пользователя.
Умеет завершать, подтверждать, отклонять, отменять задания.
Выдаёт случайного партнёра, отличного от текущего пользователя.
Демо-набор заданий DemoDataLoader – несколько заданий разных сложностей (легкие/средние/сложные).
Регистрация админов AdminRegistry – список Telegram ID админов из ADMIN_IDS.
Главный класс бота:

EventManagerBot (TelegramLongPollingBot) реализует весь сценарий:

Регистрация и меню

/start – приветствие и объяснение логики бота, выдача клавиатуры:
📷 Отправить QR – пользователь присылает фото QR-кода.
🎲 Задание со случайным человеком – бот подбирает случайного участника.
📊 Моя статистика – сколько выполнено заданий и с кем.
❌ Отказаться от задания – отмена текущего активного задания.
/menu – показать главное меню.
/stats – статистика пользователя.
/admin – админ-панель (доступ только по Telegram ID из ADMIN_IDS).
QR-коды

При получении фото:
Бот скачивает файл (GetFile), через ZXing пытается распознать QR.
Считанное значение интерпретируется как Telegram ID другого участника (того, кому принадлежит QR).
Если ID корректный и не равен отправителю – бот запоминает этого участника как партнёра и просит выбрать сложность задания (inline-кнопки: «Лёгкое / Среднее / Сложное»).
После выбора сложности создаётся новое QuestAssignment между сканировавшим и владельцем QR, подбирается уникальное задание нужной сложности.
Задания со случайным человеком

По кнопке 🎲 Задание со случайным человеком:
Из хранилища берётся случайный другой пользователь.
Снова задаётся выбор сложности через inline-клавиатуру.
После выбора – создаётся задание так же, как и при QR.
Выполнение задания и подтверждение

После создания задания бот отправляет текст с описанием:
Сложность
Описание
Инструкция: выполнить вместе и прислать фото/видео.
Когда пользователь с активным заданием присылает фото или видео, бот:
Привязывает fileId к заданию, ставит статус COMPLETED_PENDING_REVIEW.
Уведомляет всех админов: текст с деталями задания + доказательство (фото/видео).
Под доказательством – inline-кнопки для админа: ✅ Подтвердить / ❌ Отклонить.
Работа админа

У админа ADMIN_IDS:
/admin выводит аналитику:
Всего заданий
Сколько одобрено
Сколько ждут проверки
Топ пользователей по количеству выполненных заданий.
В уведомлении о новом выполненном задании админ жмёт:
✅ Подтвердить – статус APPROVED, обоим участникам добавляются выполненные задания и партнёры, участникам отправляется сообщение об успехе.
❌ Отклонить – статус REJECTED, участникам отправляется сообщение об отказе.
Кнопки исчезают после обработки (очистка inline-клавиатуры у админа).
Отказ от задания / новое задание

Кнопка ❌ Отказаться от задания:
Если есть активное задание в статусе ASSIGNED для пользователя – оно переводится в CANCELLED, пользователь может запросить новое задание.
Повторные задания тем же пользователем той же сложности не будут повторяться, пока в пуле остались другие задания: InMemoryStorage фильтрует уже использованные/одобренные.
Статистика пользователя

/stats или 📊 Моя статистика:
Количество выполненных заданий.
Количество уникальных партнёров.
Список Telegram ID партнёров (можно доработать под юзернеймы).
Как запустить
Установите Java 17 и Maven.
В корне проекта (d:\1education\eventmanager) установите переменные окружения:
TELEGRAM_BOT_TOKEN – токен вашего бота.
TELEGRAM_BOT_USERNAME – имя бота без @.
ADMIN_IDS – Telegram ID админов через запятую, например: 123456789,987654321.
Соберите и запустите:
cd d:\1education\eventmanager
mvn clean package
java -jar target/eventmanager-bot-1.0.0-SNAPSHOT-jar-with-dependencies.jar
Как использовать QR-коды
На QR-код вы кодируете Telegram ID участника (число, которое возвращает Telegram как userId).
Участник A сканирует QR участника B и отправляет фото QR боту.
Бот распознаёт ID B, создаёт задание между A и B после выбора сложности.
Если хотите, я могу:

Поменять хранилище с in-memory на реальную БД (PostgreSQL/H2).
Поменять формат QR (например, user:<id> или UUID).
Добавить отдельного админ-бота, если вы не хотите совмещать роли в одном боте.