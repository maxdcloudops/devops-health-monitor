package com.derbenev.monitor.notification;

import com.derbenev.monitor.model.Bot;
import com.derbenev.monitor.model.BotStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DailyPnlDigestServiceTest {

    @Test
    void formatDigestListsEachBotWithPnlAndStatus() {
        Bot running = new Bot();
        running.setId(1L);
        running.setName("Альфа");
        running.setStatus(BotStatus.RUNNING);

        Bot down = new Bot();
        down.setId(2L);
        down.setName("Бета");
        down.setStatus(BotStatus.DOWN);

        Map<Long, BigDecimal> pnlByBot = new LinkedHashMap<>();
        pnlByBot.put(1L, BigDecimal.valueOf(120.5));
        pnlByBot.put(2L, BigDecimal.valueOf(-30));

        String digest = DailyPnlDigestService.formatDigest(List.of(running, down), pnlByBot, 0);

        assertTrue(digest.contains("Альфа"));
        assertTrue(digest.contains("Бета"));
        assertTrue(digest.contains("120.5"));
        assertTrue(digest.contains("-30"));
        assertTrue(digest.contains("RUNNING"));
        assertTrue(digest.contains("DOWN"));
        assertTrue(digest.contains("90.5"));
        assertFalse(digest.contains("Ждут решения"));
    }

    @Test
    void formatDigestMentionsPendingProposalsWhenAny() {
        Bot bot = new Bot();
        bot.setId(1L);
        bot.setName("Альфа");
        bot.setStatus(BotStatus.RUNNING);

        String digest = DailyPnlDigestService.formatDigest(
                List.of(bot), Map.of(1L, BigDecimal.ZERO), 2);

        assertTrue(digest.contains("Ждут решения: 2"));
    }

    @Test
    void formatDigestHandlesNoBotsYet() {
        String digest = DailyPnlDigestService.formatDigest(List.of(), Map.of(), 0);

        assertTrue(digest.contains("Ботов пока нет"));
    }
}
