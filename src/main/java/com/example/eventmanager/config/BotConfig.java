package com.example.eventmanager.config;

import com.example.eventmanager.telegram.EventManagerBot;
import com.example.eventmanager.telegram.TelegramFileFetcher;
import com.example.eventmanager.service.AdminService;
import com.example.eventmanager.service.QuestService;
import com.example.eventmanager.service.UserService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

@Configuration
@EnableConfigurationProperties(AppProperties.class)
public class BotConfig {
    private static final Logger log = LoggerFactory.getLogger(BotConfig.class);

    private final AppProperties props;

    public BotConfig(AppProperties props) {
        this.props = props;
    }

    @Bean
    public TelegramBotsApi telegramBotsApi() throws TelegramApiException {
        return new TelegramBotsApi(DefaultBotSession.class);
    }

    @Bean
    public TelegramFileFetcher telegramFileFetcher(AppProperties props) {
        return new TelegramFileFetcher(props.getTelegram().getToken());
    }

    @Bean
    public EventManagerBot eventManagerBot(
            AppProperties props,
            UserService userService,
            QuestService questService,
            AdminService adminService,
            TelegramFileFetcher fileFetcher
    ) {
        return new EventManagerBot(
                props.getTelegram().getToken(),
                props.getTelegram().getUsername(),
                userService,
                questService,
                adminService,
                fileFetcher
        );
    }

    @PostConstruct
    public void registerBot() {
    }

    @Bean
    public BotRegistrar botRegistrar(TelegramBotsApi api, EventManagerBot bot) {
        return new BotRegistrar(api, bot);
    }

    public static class BotRegistrar {
        public BotRegistrar(TelegramBotsApi api, EventManagerBot bot) {
            try {
                api.registerBot(bot);
                log.info("Telegram bot registered.");
            } catch (TelegramApiException e) {
                throw new IllegalStateException("Failed to register telegram bot", e);
            }
        }
    }
}

