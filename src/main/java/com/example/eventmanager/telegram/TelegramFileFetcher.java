package com.example.eventmanager.telegram;

import org.telegram.telegrambots.meta.api.methods.GetFile;
import org.telegram.telegrambots.meta.api.objects.File;
import org.telegram.telegrambots.meta.bots.AbsSender;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.net.URL;

public class TelegramFileFetcher {
    private final String token;

    public TelegramFileFetcher(String token) {
        this.token = token;
    }

    public URL getFileUrl(AbsSender sender, String fileId) throws TelegramApiException {
        File file = sender.execute(new GetFile(fileId));
        try {
            return new URL(file.getFileUrl(token));
        } catch (Exception e) {
            throw new TelegramApiException("Failed to build file url", e);
        }
    }
}

