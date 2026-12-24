package com.derbenev.monitor.notification;

import com.derbenev.monitor.model.Bot;
import com.derbenev.monitor.model.BotStatus;
import com.derbenev.monitor.service.BotService;
import com.derbenev.monitor.service.TradeProposalService;
import com.derbenev.monitor.service.TradeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Раз в день шлёт в тот же Telegram-чат сводку по всем ботам: статус и P&L каждого +
 * сколько предложений сделок ждут решения. Идея та же, что и у уведомлений о новых
 * предложениях (Фаза 8) - не нужно самому заходить на дашборд, чтобы понять "как дела",
 * сводка сама скажет, если что-то тревожное. Ничего не решает и не торгует сама.
 * Отключено по умолчанию (`app.notification.daily-digest.enabled=false`), использует тот
 * же токен бота и chat_id, что и `TelegramProposalNotifier` (`app.notification.telegram.*`).
 */
@Service
public class DailyPnlDigestService {

    private static final Logger log = LoggerFactory.getLogger(DailyPnlDigestService.class);

    private final BotService botService;
    private final TradeService tradeService;
    private final TradeProposalService tradeProposalService;
    private final TelegramClient telegramClient;
    private final boolean enabled;

    public DailyPnlDigestService(
            BotService botService,
            TradeService tradeService,
            TradeProposalService tradeProposalService,
            TelegramClient telegramClient,
            @Value("${app.notification.daily-digest.enabled:false}") boolean enabled) {
        this.botService = botService;
        this.tradeService = tradeService;
        this.tradeProposalService = tradeProposalService;
        this.telegramClient = telegramClient;
        this.enabled = enabled;
    }

    @Scheduled(cron = "${app.notification.daily-digest.cron:0 0 9 * * *}")
    public void sendDailyDigest() {
        if (!enabled) {
            return;
        }
        try {
            List<Bot> bots = botService.getAll();
            Map<Long, BigDecimal> pnlByBot = new LinkedHashMap<>();
            for (Bot bot : bots) {
                pnlByBot.put(bot.getId(), tradeService.totalPnl(bot.getId()));
            }
            int pendingCount = tradeProposalService.listPending().size();
            telegramClient.send(formatDigest(bots, pnlByBot, pendingCount));
        } catch (Exception e) {
            // Как и везде в notification/signal - сбой отправки не должен ронять
            // приложение, просто попробуем на следующем запуске по расписанию.
            log.warn("Не удалось отправить дневной дайджест P&L: {}", e.getMessage());
        }
    }

    static String formatDigest(List<Bot> bots, Map<Long, BigDecimal> pnlByBot, int pendingCount) {
        if (bots.isEmpty()) {
            return "📊 Дневная сводка Bot Ops Monitor\n\nБотов пока нет.";
        }

        StringBuilder sb = new StringBuilder("📊 Дневная сводка Bot Ops Monitor\n\n");
        BigDecimal totalPnl = BigDecimal.ZERO;
        for (Bot bot : bots) {
            BigDecimal pnl = pnlByBot.getOrDefault(bot.getId(), BigDecimal.ZERO);
            totalPnl = totalPnl.add(pnl);
            sb.append(String.format(Locale.ROOT, "%s %s: P&L %s (%s)\n",
                    statusEmoji(bot.getStatus()), bot.getName(), pnl, bot.getStatus()));
        }
        sb.append(String.format(Locale.ROOT, "\nИтого P&L: %s", totalPnl));

        if (pendingCount > 0) {
            sb.append(String.format(Locale.ROOT, "\n⏳ Ждут решения: %d предложени%s",
                    pendingCount, pendingCount == 1 ? "е" : "й"));
        }
        return sb.toString();
    }

    private static String statusEmoji(BotStatus status) {
        return switch (status) {
            case RUNNING -> "🟢";
            case STOPPED -> "⚪";
            case DOWN -> "🔴";
        };
    }
}
