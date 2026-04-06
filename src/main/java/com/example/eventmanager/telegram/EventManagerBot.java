package com.example.eventmanager.telegram;

import com.example.eventmanager.entity.*;
import com.example.eventmanager.service.AdminService;
import com.example.eventmanager.service.QuestService;
import com.example.eventmanager.service.UserService;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.Result;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.commands.SetMyCommands;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.send.SendPhoto;
import org.telegram.telegrambots.meta.api.methods.send.SendVideo;
import org.telegram.telegrambots.meta.api.methods.send.SendVideoNote;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageReplyMarkup;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.*;
import org.telegram.telegrambots.meta.api.objects.commands.BotCommand;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.net.URL;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.ConcurrentHashMap;

public class EventManagerBot extends TelegramLongPollingBot {
    private static final Logger log = LoggerFactory.getLogger(EventManagerBot.class);

    private final String token;
    private final String username;
    private final UserService userService;
    private final QuestService questService;
    private final AdminService adminService;
    private final TelegramFileFetcher fileFetcher;

    private final Map<Long, UserSession> sessions = new ConcurrentHashMap<>();

    public EventManagerBot(
            String token,
            String username,
            UserService userService,
            QuestService questService,
            AdminService adminService,
            TelegramFileFetcher fileFetcher
    ) {
        super(token);
        this.token = token;
        this.username = username;
        this.userService = userService;
        this.questService = questService;
        this.adminService = adminService;
        this.fileFetcher = fileFetcher;
        registerCommands();
    }

    @Override
    public String getBotToken() {
        return token;
    }

    @Override
    public String getBotUsername() {
        return username;
    }

    private UserSession session(long chatId) {
        return sessions.computeIfAbsent(chatId, k -> new UserSession());
    }

    private void registerCommands() {
        List<BotCommand> commands = List.of(
                new BotCommand("/start", "Начало работы с ботом"),
                new BotCommand("/menu", "Главное меню"),
                new BotCommand("/stats", "Моя статистика"),
                new BotCommand("/admin", "Панель администратора")
        );
        try {
            execute(SetMyCommands.builder().commands(commands).build());
        } catch (TelegramApiException e) {
            log.warn("Failed to set bot commands", e);
        }
    }

    @Override
    public void onUpdateReceived(Update update) {
        try {
            if (update.hasMessage()) {
                handleMessage(update.getMessage());
            } else if (update.hasCallbackQuery()) {
                handleCallback(update.getCallbackQuery());
            }
        } catch (Exception e) {
            log.error("Error handling update", e);
        }
    }

    private void handleMessage(Message message) throws Exception {
        if (!message.hasText() && !message.hasPhoto() && !message.hasVideo() && !message.hasVideoNote()) return;

        long chatId = message.getChatId();
        User from = message.getFrom();
        String tgUsername = from.getUserName();

        if (tgUsername == null || tgUsername.isBlank()) {
            sendText(chatId, "У вас не установлен Telegram username. Пожалуйста, задайте его в настройках Telegram и повторите /start.");
            return;
        }

        UserEntity me = userService.getOrCreateByTelegram(tgUsername, chatId, from.getFirstName(), from.getLastName());
        UserSession sess = session(chatId);

        sess.setAwaitingProof(questService.findActiveForUser(me).isPresent());

        if (message.hasText()) {
            String text = message.getText();
            if (text.startsWith("/start")) {
                sess.clearPending();
                // Проверяем на админа
                boolean isAdmin = adminService.isAdmin(from.getId(), tgUsername);
                sendWelcome(chatId, isAdmin);
                return;
            }

            if ("/menu".equalsIgnoreCase(text)) {
                boolean isAdmin = adminService.isAdmin(from.getId(), tgUsername);
                sendMainMenu(chatId, isAdmin);
                return;
            }
            if ("/stats".equalsIgnoreCase(text) || "📊 Моя статистика".equals(text)) {
                sendUserStats(chatId, me);
                return;
            }
            if ("/admin".equalsIgnoreCase(text)) {
                if (adminService.isAdmin(from.getId(), me.getUsername())) {
                    sendAdminMenu(chatId);
                } else {
                    sendText(chatId, "Эта команда доступна только администраторам.");
                }
                return;
            }
            if ("👑 Админ-панель".equals(text)) {
                if (adminService.isAdmin(from.getId(), me.getUsername())) {
                    sendAdminMenu(chatId);
                } else {
                    sendText(chatId, "У вас нет прав доступа.");
                }
                return;
            }
            if (text.startsWith("/deltask")) {
                if (adminService.isAdmin(from.getId(), tgUsername)) {
                    try {
                        Long id = Long.parseLong(text.replace("/deltask", ""));
                        adminService.deleteTask(id);
                        sendText(chatId, "✅ Квест #" + id + " удален.");
                        // Можно заново вызвать список, чтобы он обновился
                        sendTasksList(chatId, 0);
                    } catch (Exception e) {
                        sendText(chatId, "❌ Ошибка при удалении.");
                    }
                }
                return;
            }
            switch (text) {
                case "📷 Отправить QR" -> {
                    if (sess.isAwaitingProof()) {
                        sendText(chatId, "У вас уже есть активное задание. Пришлите фото/видео доказательства или нажмите «❌ Отказаться от задания».");
                        return;
                    }
                    sess.setAwaitingQr(true);
                    sendText(chatId, "Отправьте фото QR-кода. В QR должен быть закодирован username участника (например: @someuser).");
                }
                case "🎲 Задание со случайным человеком" -> startRandomQuestFlow(me, chatId);
                case "❌ Отказаться от задания" -> cancelCurrentAssignment(me, chatId);
                default -> {
                    if (sess.isAwaitingProof()) {
                        sendText(chatId, "Пришлите фото или видео как подтверждение выполнения задания.");
                    } else if (sess.isAwaitingNewTaskText()) {
                        sess.setNewTaskText(text);
                        sess.setAwaitingNewTaskText(false);

                        sendAdminDifficultyChoice(chatId, "Текст принят. Выберите сложность этого задания:");
                        return;
                    }
                    else {
                        sendText(chatId, "Я не понял команду. Используйте /menu для отображения меню.");
                    }
                }
            }
            return;
        }

        if (message.hasPhoto() && sess.isAwaitingQr() && !sess.isAwaitingProof()) {
            handlePhotoQr(message, me, sess);
            return;
        }

        if (message.hasVideo() || message.hasPhoto()) {
            handleProofMedia(message, me);
        }
        if (message.hasVideo() || message.hasPhoto() || message.hasVideoNote()) {
            handleProofMedia(message, me);
        }
    }

    private void sendWelcome(long chatId, boolean isAdmin) throws TelegramApiException {
        String msg = """
                Привет! Я *Event Manager Bot*.

                - Нажмите «📷 Отправить QR» и отправьте фото QR с username участника.
                - Выберите сложность.
                - Оба участника получают одинаковое задание и не могут начать новое, пока текущее не завершено/не отменено.
                - Следующее сообщение — фото/видео доказательство.
                - Админ подтверждает выполнение.

                Используйте /menu, чтобы открыть меню.""";
        SendMessage sendMessage = SendMessage.builder()
                .chatId(chatId)
                .text(msg)
                .parseMode("Markdown")
                .replyMarkup(mainMenuKeyboard(isAdmin))
                .build();
        execute(sendMessage);
    }

    private void sendMainMenu(long chatId, boolean isAdmin) throws TelegramApiException {
        execute(SendMessage.builder()
                .chatId(chatId)
                .text("Выберите действие:")
                .replyMarkup(mainMenuKeyboard(isAdmin))
                .build());
    }

    private ReplyKeyboardMarkup mainMenuKeyboard(boolean isAdmin) {
        List<KeyboardRow> rows = new ArrayList<>();

        KeyboardRow row1 = new KeyboardRow();
        row1.add(new KeyboardButton("📷 Отправить QR"));
        row1.add(new KeyboardButton("🎲 Задание со случайным человеком"));
        rows.add(row1);

        KeyboardRow row2 = new KeyboardRow();
        row2.add(new KeyboardButton("📊 Моя статистика"));
        row2.add(new KeyboardButton("❌ Отказаться от задания"));
        rows.add(row2);

        if (isAdmin) {
            KeyboardRow adminRow = new KeyboardRow();
            adminRow.add(new KeyboardButton("👑 Админ-панель"));
            rows.add(adminRow);
        }

        ReplyKeyboardMarkup markup = new ReplyKeyboardMarkup();
        markup.setKeyboard(rows);
        markup.setResizeKeyboard(true);
        markup.setOneTimeKeyboard(false);
        return markup;
    }

    private void startRandomQuestFlow(UserEntity me, long chatId) throws TelegramApiException {
        if (questService.findActiveForUser(me).isPresent()) {
            sendText(chatId, "У вас уже есть активное задание. Сначала выполните его или откажитесь.");
            return;
        }

        List<UserEntity> candidates = userService.all().stream()
                .filter(u -> !u.getId().equals(me.getId()))
                .filter(u -> questService.findActiveForUser(u).isEmpty())
                .toList();

        if (candidates.isEmpty()) {
            sendText(chatId, "Недостаточно свободных участников для случайного задания. Попробуйте позже.");
            return;
        }

        UserEntity partner = candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
        UserSession sess = session(chatId);
        sess.setPendingDifficulty(UserSession.PendingDifficulty.random(partner.getUsername()));
        sendDifficultyChoice(chatId, "Случайный участник: @" + partner.getUsername() + "\nВыберите сложность задания:", chatId);
    }

    private void cancelCurrentAssignment(UserEntity me, long chatId) throws TelegramApiException {
        Optional<QuestAssignmentEntity> cancelledOpt = questService.cancelActiveForUser(me);
        if (cancelledOpt.isEmpty()) {
            sendText(chatId, "У вас нет активного задания.");
            return;
        }

        QuestAssignmentEntity a = cancelledOpt.get();
        UserEntity other = a.other(me);
        sendText(chatId, "Текущее задание отменено. Можете запросить новое.");
        try {
            sendText(other.getTelegramChatId(), "Ваш партнёр @" + me.getUsername() + " отменил текущее задание. Теперь вы можете запросить новое.");
        } catch (TelegramApiException e) {
            log.warn("Failed to notify partner about cancellation", e);
        }
    }

    private void sendUserStats(long chatId, UserEntity me) throws TelegramApiException {
        StringBuilder sb = new StringBuilder();
        sb.append("📊 Ваша статистика:\n\n");
        sb.append("🔥 Очков: ").append(me.getPoints()).append("\n\n");;
        sb.append("Выполненных заданий: ").append(me.getCompletedTasksCount()).append("\n\n");
        sb.append("Топ партнёров:\n");
        var top = questService.topPartnersFor(me);
        if (top.isEmpty()) {
            sb.append("- пока нет\n");
        } else {
            top.stream().limit(10).forEach(rel -> sb.append("- @")
                    .append(rel.getPartner().getUsername())
                    .append(": ")
                    .append(rel.getCompletedTogetherCount())
                    .append("\n"));
        }
        sendText(chatId, sb.toString());
    }

    private void sendAdminMenu(long chatId) throws TelegramApiException {
        String text = "⚙️ **Панель управления администратора**\nВыберите раздел:";
        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        rows.add(List.of(
                createInlineBtn("🔍 Проверить квесты (" + questService.countByStatus(TaskStatus.COMPLETED_PENDING_REVIEW) + ")", "admin:view_pending"),
                createInlineBtn("➕ Добавить квест", "admin:start_add_task")
        ));
        rows.add(List.of(
                createInlineBtn("📊 Топ игроков", "admin:stats_users"),
                createInlineBtn("📋 Список всех квестов", "admin:list_tasks")
        ));
        markup.setKeyboard(rows);
        execute(SendMessage.builder()
                .chatId(chatId)
                .text(text)
                .parseMode("Markdown")
                .replyMarkup(markup)
                .build());
    }

    private void sendText(long chatId, String text) throws TelegramApiException {
        SendMessage msg = SendMessage.builder()
                .chatId(chatId)
                .text(text)
                .build();
        execute(msg);
    }

    private void sendDifficultyChoice(long chatId, String text, long forChatId) throws TelegramApiException {
        InlineKeyboardButton easy = new InlineKeyboardButton("Лёгкое");
        easy.setCallbackData("diff:easy:" + forChatId);
        InlineKeyboardButton medium = new InlineKeyboardButton("Среднее");
        medium.setCallbackData("diff:medium:" + forChatId);
        InlineKeyboardButton hard = new InlineKeyboardButton("Сложное");
        hard.setCallbackData("diff:hard:" + forChatId);
        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        markup.setKeyboard(List.of(List.of(easy, medium, hard)));
        SendMessage msg = SendMessage.builder()
                .chatId(chatId)
                .text(text)
                .replyMarkup(markup)
                .build();
        execute(msg);
    }

    private void handlePhotoQr(Message message, UserEntity me, UserSession sess) throws Exception {
        long chatId = message.getChatId();
        List<PhotoSize> photos = message.getPhoto();
        if (photos == null || photos.isEmpty()) {
            sendText(chatId, "Не удалось получить фото.");
            return;
        }
        PhotoSize bestPhoto = photos.stream()
                .max(Comparator.comparing(PhotoSize::getFileSize))
                .orElse(photos.get(0));
        String decodedText = decodeQrFromTelegramFile(bestPhoto.getFileId());
        if (decodedText == null || decodedText.isBlank()) {
            sendText(chatId, "Не удалось распознать QR-код.");
            return;
        }
        String targetUsername = decodedText.trim().replace("@", "");
        if (targetUsername.equalsIgnoreCase(me.getUsername())) {
            sendText(chatId, "Нельзя создавать задание с самим собой.");
            return;
        }
        sess.setAwaitingQr(false);
        sess.setPendingDifficulty(UserSession.PendingDifficulty.qr(targetUsername));
        sendDifficultyChoice(chatId, "QR распознан (пользователь: @" + targetUsername + ").\nВыберите сложность задания:", chatId);
    }

    private String decodeQrFromTelegramFile(String fileId) {
        try {
            URL url = fileFetcher.getFileUrl(this, fileId);
            try (InputStream is = url.openStream()) {
                BufferedImage image = ImageIO.read(is);
                if (image == null) return null;
                BinaryBitmap bitmap = new BinaryBitmap(
                        new HybridBinarizer(new BufferedImageLuminanceSource(image)));
                Result result = new MultiFormatReader().decode(bitmap);
                return result.getText();
            }
        } catch (Exception e) {
            log.warn("Failed to decode QR", e);
            return null;
        }
    }

    private void handleProofMedia(Message message, UserEntity me) throws TelegramApiException {
        long chatId = message.getChatId();

        String fileId;
        ProofType type;
        if (message.hasVideo()) {
            fileId = message.getVideo().getFileId();
            type = ProofType.VIDEO;
        } else if (message.hasPhoto()) {
            PhotoSize best = message.getPhoto().stream()
                    .max(Comparator.comparing(PhotoSize::getFileSize))
                    .orElse(message.getPhoto().get(0));
            fileId = best.getFileId();
            type = ProofType.PHOTO;
        } else if (message.hasVideoNote()) { // Логика для кружочков
            fileId = message.getVideoNote().getFileId();
            type = ProofType.VIDEO_NOTE;
        }else {
            sendText(chatId, "Не удалось получить файл из сообщения.");
            return;
        }
        QuestService.CompleteProofResult res = questService.submitProof(me, fileId, type);
        if (!res.ok()) {
            sendText(chatId, res.error());
            return;
        }
        QuestAssignmentEntity a = res.assignment();
        sendText(chatId, "Спасибо! Доказательство получено. Администратор проверит и подтвердит выполнение.");
        try {
            sendText(a.other(me).getTelegramChatId(), "Партнёр @" + me.getUsername() + " отправил доказательство по заданию. Ожидаем подтверждения админа.");
        } catch (TelegramApiException e) {
            log.warn("Failed to notify partner about proof", e);
        }
        notifyAdminsAboutPendingAssignment(a);
    }

    private void notifyAdminsAboutPendingAssignment(QuestAssignmentEntity a) {
        String text = "Новое задание ожидает проверки:\n\n" +
                "ID: " + a.getId() + "\n" +
                "Участники: @" + a.getUserA().getUsername() + " и @" + a.getUserB().getUsername() + "\n" +
                "Сложность: " + a.getTask().getDifficulty() + "\n" +
                "Описание: " + a.getTask().getDescription();
        InlineKeyboardButton approve = new InlineKeyboardButton("✅ Подтвердить");
        approve.setCallbackData("admin:approve:" + a.getId());
        InlineKeyboardButton reject = new InlineKeyboardButton("❌ Отклонить");
        reject.setCallbackData("admin:reject:" + a.getId());

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        markup.setKeyboard(List.of(List.of(approve, reject)));

        List<Long> adminChatIds = userService.adminChatIds();
        for (Long adminChatId : adminChatIds) {
            try {
                SendMessage msg = SendMessage.builder()
                        .chatId(adminChatId)
                        .text(text)
                        .replyMarkup(markup)
                        .build();
                execute(msg);

                if (a.getProofFileId() != null && a.getProofType() != null) {
                    if (a.getProofType() == ProofType.PHOTO) {
                        SendPhoto photo = new SendPhoto();
                        photo.setChatId(adminChatId);
                        photo.setPhoto(new InputFile(a.getProofFileId()));
                        execute(photo);
                    } else if (a.getProofType() == ProofType.VIDEO) {
                        SendVideo video = new SendVideo();
                        video.setChatId(adminChatId);
                        video.setVideo(new InputFile(a.getProofFileId()));
                        execute(video);
                    }
                    else if (a.getProofType() == ProofType.VIDEO_NOTE) {
                        SendVideoNote videoNote = new SendVideoNote();
                        videoNote.setChatId(adminChatId);
                        videoNote.setVideoNote(new InputFile(a.getProofFileId()));
                        execute(videoNote);
                    }
                }
            } catch (TelegramApiException e) {
                log.warn("Failed to notify admin {}", adminChatId, e);
            }
        }
    }

    private void handleCallback(CallbackQuery callback) throws TelegramApiException {
        String data = callback.getData();
        User from = callback.getFrom();
        if (!(callback.getMessage() instanceof Message message)) return;
        long chatId = message.getChatId();
        UserSession sess = session(chatId);
        if (data.startsWith("diff:")) {
            String[] parts = data.split(":");
            if (parts.length < 3) return;
            long forChatId = Long.parseLong(parts[2]);
            if (forChatId != chatId) return;
            Difficulty difficulty = switch (parts[1]) {
                case "easy" -> Difficulty.EASY;
                case "medium" -> Difficulty.MEDIUM;
                case "hard" -> Difficulty.HARD;
                default -> Difficulty.EASY;
            };
            processDifficultyChoice(chatId, from, difficulty, message);
            return;
        }

        if (data.startsWith("admin:")) {
            if (!adminService.isAdmin(from.getId(), from.getUserName())) {
                sendText(chatId, "У вас нет прав администратора.");
                return;
            }
            String[] parts = data.split(":");
            if (parts.length < 2) return;
            String action = parts[1];
            if ("main_menu".equals(action)) {
                clearInlineKeyboard(chatId, message.getMessageId());
                sendAdminMenu(chatId);
                return;
            }
            if ("view_pending".equals(action)) {
                Optional<QuestAssignmentEntity> nextPending = questService.findFirstPending();
                if (nextPending.isPresent()) {
                    notifyAdminsAboutPendingAssignment(nextPending.get());
                } else {
                    sendText(chatId, "✅ Все задания проверены!");
                }
                return;
            }

            if ("stats_users".equals(action)) {
                sendUserLeaderboard(chatId);
                return;
            }

            if ("list_tasks".equals(action)) {
                int page = (parts.length > 2) ? Integer.parseInt(parts[2]) : 0;
                clearInlineKeyboard(chatId, message.getMessageId());
                sendTasksList(chatId, page);
                return;
            }
            if ("start_add_task".equals(action)) {
                sess.setAwaitingNewTaskText(true);
                sendText(chatId, "Введите текст нового задания:");
                clearInlineKeyboard(chatId, message.getMessageId());
                return;
            }

            if ("save_diff".equals(action)) {
                if (parts.length < 3) return;
                Difficulty diff = Difficulty.valueOf(parts[2]);
                String taskText = sess.getNewTaskText();

                if (taskText == null || taskText.isBlank()) {
                    sendText(chatId, "Ошибка: текст задания потерян. Начните сначала.");
                } else {
                    adminService.addNewTask(taskText, diff);
                    sess.setNewTaskText(null);
                    sendText(chatId, "✅ Квест успешно добавлен в базу!");
                }
                clearInlineKeyboard(chatId, message.getMessageId());
                return;
            }
            if ("delete_task".equals(action)) {
                if (parts.length < 3) return;
                try {
                    long taskId = Long.parseLong(parts[2]);
                    adminService.deleteTask(taskId);
                    answerCallback(callback.getId(), "Квест #" + taskId + " удален");
                    execute(EditMessageText.builder()
                            .chatId(chatId)
                            .messageId(message.getMessageId())
                            .text("🗑 Квест #" + taskId + " был удален администратором.")
                            .build());
                } catch (Exception e) {
                    log.error("Ошибка при удалении квеста: ", e);
                    answerCallback(callback.getId(), "Ошибка при удалении");
                }
                return;
            }

            if (parts.length < 3) return;
            try {
                long assignmentId = Long.parseLong(parts[2]);
                processAdminDecision(action, assignmentId, chatId, message);
            } catch (NumberFormatException e) {
                log.error("Invalid assignment ID in callback: {}", parts[2]);
            }
        }
    }

    private void processDifficultyChoice(long chatId, User from, Difficulty difficulty, Message messageWithKeyboard) throws TelegramApiException {
        String tgUsername = from.getUserName();
        if (tgUsername == null || tgUsername.isBlank()) {
            sendText(chatId, "У вас не установлен Telegram username.");
            return;
        }

        UserEntity me = userService.getOrCreateByTelegram(tgUsername, chatId, from.getFirstName(), from.getLastName());
        UserSession sess = session(chatId);
        UserSession.PendingDifficulty pending = sess.getPendingDifficulty();
        if (pending == null) {
            sendText(chatId, "Не удалось определить, для какого действия выбрана сложность. Попробуйте ещё раз.");
            return;
        }

        Optional<UserEntity> partnerOpt = userService.findByUsername(pending.targetUsername());
        if (partnerOpt.isEmpty()) {
            sendText(chatId, "Пользователь @" + pending.targetUsername() + " не найден. Он должен хотя бы раз запустить бота.");
            return;
        }

        UserEntity partner = partnerOpt.get();
        QuestService.CreateQuestResult res = questService.createQuest(me, partner, difficulty);
        if (!res.ok()) {
            sendText(chatId, res.error());
            return;
        }

        sess.setPendingDifficulty(null);
        clearInlineKeyboard(chatId, messageWithKeyboard.getMessageId());

        QuestAssignmentEntity a = res.assignment();
        String info = questText(a);
        sendText(chatId, info);
        try {
            sendText(partner.getTelegramChatId(), "Вам назначено новое задание!\n\n" + info);
        } catch (TelegramApiException e) {
            log.warn("Failed to send assignment to partner", e);
        }
    }

    private String questText(QuestAssignmentEntity a) {
        return "Ваше задание:\n\n" +
                "Сложность: " + a.getTask().getDifficulty() + "\n" +
                "Описание: " + a.getTask().getDescription() + "\n\n" +
                "Следующее сообщение — фото или видео как подтверждение.\n" +
                "Если хотите отказаться, нажмите «❌ Отказаться от задания».";
    }

    private void processAdminDecision(String action, long assignmentId, long chatId, Message messageWithKeyboard) throws TelegramApiException {
        Optional<QuestAssignmentEntity> opt = switch (action) {
            case "approve" -> questService.approveAssignment(Long.valueOf(assignmentId));
            case "reject" -> questService.reject(assignmentId);
            default -> Optional.empty();
        };

        if (opt.isEmpty()) {
            sendText(chatId, "Задание не найдено.");
            return;
        }

        QuestAssignmentEntity a = opt.get();
        clearInlineKeyboard(chatId, messageWithKeyboard.getMessageId());

        if ("approve".equals(action)) {
            sendText(chatId, "Задание #" + assignmentId + " подтверждено.");
            notifyUsersAboutDecision(a, true);
        } else if ("reject".equals(action)) {
            sendText(chatId, "Задание #" + assignmentId + " отклонено.");
            notifyUsersAboutDecision(a, false);
        }
        Optional<QuestAssignmentEntity> next = questService.findFirstPending();
        if (next.isPresent()) {
            sendText(chatId, "--- Следующее задание на очереди ---");
            notifyAdminsAboutPendingAssignment(next.get());
        } else {
            sendText(chatId, "🎉 Красава! Ты проверил все задания.");
        }
    }

    private void notifyUsersAboutDecision(QuestAssignmentEntity a, boolean approved) {
        String text = approved
                ? "🎉 Задание \"" + a.getTask().getDescription() + "\" одобрено администратором!"
                : "Задание \"" + a.getTask().getDescription() + "\" отклонено администратором.";
        for (UserEntity u : List.of(a.getUserA(), a.getUserB())) {
            try {
                sendText(u.getTelegramChatId(), text);
            } catch (TelegramApiException e) {
                log.warn("Failed to notify user {}", u.getUsername(), e);
            }
        }
    }

    private void clearInlineKeyboard(long chatId, Integer messageId) {
        if (messageId == null) return;
        EditMessageReplyMarkup edit = new EditMessageReplyMarkup();
        edit.setChatId(chatId);
        edit.setMessageId(messageId);
        edit.setReplyMarkup(null);
        try {
            execute(edit);
        } catch (TelegramApiException e) {
            log.debug("Failed to clear inline keyboard", e);
        }
    }
    private void sendAdminDifficultyChoice(long chatId, String text) throws TelegramApiException {
        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        markup.setKeyboard(List.of(List.of(
                createInlineBtn("Лёгкое", "admin:save_diff:EASY"),
                createInlineBtn("Среднее", "admin:save_diff:MEDIUM"),
                createInlineBtn("Сложное", "admin:save_diff:HARD")
        )));
        execute(SendMessage.builder().chatId(chatId).text(text).replyMarkup(markup).build());
    }

    private InlineKeyboardButton createInlineBtn(String text, String data) {
        InlineKeyboardButton b = new InlineKeyboardButton(text);
        b.setCallbackData(data);
        return b;
    }
    private void sendUserLeaderboard(long chatId) throws TelegramApiException {
        List<UserEntity> top = userService.getTopByPoints();
        StringBuilder sb = new StringBuilder("🏆 **Рейтинг по очкам:**\n\n");
        for (int i = 0; i < top.size(); i++) {
            UserEntity u = top.get(i);
            sb.append(i + 1).append(". @").append(u.getUsername())
                    .append(" — *").append(u.getPoints()).append(" pts*\n");
        }

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        markup.setKeyboard(List.of(List.of(createInlineBtn("🔄 Обновить", "admin:stats_users"))));

        execute(SendMessage.builder()
                .chatId(chatId)
                .text(sb.toString())
                .parseMode("Markdown")
                .replyMarkup(markup)
                .build());
    }
    private void sendTasksList(long chatId, int page) throws TelegramApiException {
        int pageSize = 10;
        Page<QuestTaskEntity> taskPage = adminService.getTasksPage(page, pageSize);
        List<QuestTaskEntity> tasks = taskPage.getContent();

        if (tasks.isEmpty()) {
            sendText(chatId, "📭 Список квестов пуст.");
            return;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("📋 **Список квестов (Страница ").append(page + 1).append(" из ").append(taskPage.getTotalPages()).append(")**\n\n");

        for (QuestTaskEntity task : tasks) {
            sb.append("🆔 `").append(task.getId()).append("` [").append(task.getDifficulty()).append("]\n")
                    .append("📝 ").append(task.getDescription()).append("\n")
                    .append("🗑 /del_task_").append(task.getId()).append("\n\n");
         }

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<InlineKeyboardButton> navRow = new ArrayList<>();
        if (taskPage.hasPrevious()) {
            navRow.add(createInlineBtn("⬅️ Назад", "admin:list_tasks:" + (page - 1)));
        }
        if (taskPage.hasNext()) {
            navRow.add(createInlineBtn("Вперед ➡️", "admin:list_tasks:" + (page + 1)));
        }
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        if (!navRow.isEmpty()) rows.add(navRow);
        rows.add(List.of(createInlineBtn("🏠 В меню", "admin:main_menu")));
        markup.setKeyboard(rows);
      execute(SendMessage.builder()
                .chatId(chatId)
                .text(sb.toString())
                .parseMode("Markdown")
                .replyMarkup(markup)
                .build());
    }

    private void answerCallback(String callbackId, String text) throws TelegramApiException {
        execute(AnswerCallbackQuery.builder()
                .callbackQueryId(callbackId)
                .text(text)
                .build());
    }
}

