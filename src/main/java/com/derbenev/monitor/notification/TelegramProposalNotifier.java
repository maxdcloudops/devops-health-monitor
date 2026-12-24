package com.derbenev.monitor.notification;

import com.derbenev.monitor.model.TradeProposal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Шлёт сообщение в Telegram-чат владельца, когда появляется новое {@link TradeProposal}
 * (от источника сигналов или через API) - чтобы не нужно было самому заходить на дашборд
 * и проверять карточку "Ожидают подтверждения". Approve/reject всё равно делается только
 * там - этот класс только уведомляет, ничего не решает.
 * Отключён по умолчанию (`app.notification.telegram.enabled=false`) - нужен свой токен бота
 * (создаётся через @BotFather) и chat_id.
 */
@Component
public class TelegramProposalNotifier {

    private static final Logger log = LoggerFactory.getLogger(TelegramProposalNotifier.class);

    private final TelegramClient telegramClient;
    private final boolean enabled;

    public TelegramProposalNotifier(
            TelegramClient telegramClient,
            @Value("${app.notification.telegram.enabled:false}") boolean enabled) {
        this.telegramClient = telegramClient;
        this.enabled = enabled;
    }

    public void notifyNewProposal(TradeProposal proposal) {
        if (!enabled) {
            return;
        }
        try {
            telegramClient.send(formatMessage(proposal));
        } catch (Exception e) {
            // Сбой уведомления не должен мешать созданию предложения - оно уже сохранено,
            // просто про него никто не узнает мгновенно, увидит на дашборде позже.
            log.warn("Не удалось отправить уведомление в Telegram о предложении {}: {}",
                    proposal.getId(), e.getMessage());
        }
    }

    static String formatMessage(TradeProposal proposal) {
        String botName = proposal.getBot() != null ? proposal.getBot().getName() : "?";
        return String.format(Locale.ROOT,
                "🤖 Новое предложение сделки\nБот: %s\n%s %s x%s по цене %s\n\nОбоснование: %s",
                botName, proposal.getSide(), proposal.getSymbol(), proposal.getQuantity(),
                proposal.getPrice(), proposal.getReasoning());
    }
}
