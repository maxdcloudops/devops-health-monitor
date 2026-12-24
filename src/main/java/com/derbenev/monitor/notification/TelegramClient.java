package com.derbenev.monitor.notification;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Низкоуровневая отправка текстового сообщения в Telegram-чат владельца через публичный
 * Bot API. Общий токен бота и chat_id на все виды уведомлений (новое предложение сделки,
 * дневной дайджест) - у каждого вида свой собственный `enabled`-флаг, этот класс сам не
 * решает, нужно ли слать.
 */
@Component
public class TelegramClient {

    private static final String API_URL_TEMPLATE = "https://api.telegram.org/bot%s/sendMessage";

    private final HttpClient httpClient;
    private final String botToken;
    private final String chatId;

    public TelegramClient(
            @Value("${app.notification.telegram.bot-token:}") String botToken,
            @Value("${app.notification.telegram.chat-id:}") String chatId) {
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        this.botToken = botToken;
        this.chatId = chatId;
    }

    public void send(String text) throws IOException, InterruptedException {
        String body = "chat_id=" + URLEncoder.encode(chatId, StandardCharsets.UTF_8)
                + "&text=" + URLEncoder.encode(text, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(URI.create(String.format(API_URL_TEMPLATE, botToken)))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new RuntimeException("Telegram API вернул HTTP " + response.statusCode() + ": " + response.body());
        }
    }
}
