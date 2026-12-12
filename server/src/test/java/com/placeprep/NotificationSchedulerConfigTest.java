package com.placeprep;

import com.placeprep.config.NotificationSchedulerConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.support.CronTrigger;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.*;

class NotificationSchedulerConfigTest {

    @Test
    @DisplayName("Notification cron normalization converts 5-field UNIX cron to 6-field Spring cron")
    void testNormalizeCron() {
        assertEquals("0 0 18 * * *", NotificationSchedulerConfig.normalizeCron("0 18 * * *"));
        assertEquals("0 30 18 * * *", NotificationSchedulerConfig.normalizeCron("30 18 * * *"));
        assertEquals("0 0 18 * * *", NotificationSchedulerConfig.normalizeCron("0 0 18 * * *"));
        assertEquals("0 0 18 * * *", NotificationSchedulerConfig.normalizeCron(null));
        assertEquals("0 0 18 * * *", NotificationSchedulerConfig.normalizeCron("   "));
    }

    @Test
    @DisplayName("Notification scheduler resolves valid and fallback timezones")
    void testResolveZone() {
        assertEquals(ZoneId.of("Asia/Calcutta"), NotificationSchedulerConfig.resolveZone("Asia/Calcutta"));
        assertEquals(ZoneId.of("Asia/Kolkata"), NotificationSchedulerConfig.resolveZone("Asia/Kolkata"));
        assertEquals(ZoneId.of("America/New_York"), NotificationSchedulerConfig.resolveZone("America/New_York"));
        assertEquals(ZoneId.of("Asia/Calcutta"), NotificationSchedulerConfig.resolveZone("invalid/zone"));
        assertEquals(ZoneId.of("Asia/Calcutta"), NotificationSchedulerConfig.resolveZone(null));
    }

    @Test
    @DisplayName("CronTrigger with Asia/Calcutta zone evaluates next execution at 18:00 IST (not midnight or 1:00 AM)")
    void testCronTriggerExecutionTime() {
        ZoneId istZone = ZoneId.of("Asia/Calcutta");
        CronTrigger trigger = new CronTrigger("0 0 18 * * *", istZone);

        // Given a time of 10:00 AM IST on October 15, 2026
        ZonedDateTime morning = ZonedDateTime.of(2026, 10, 15, 10, 0, 0, 0, istZone);
        Instant nextExecution = trigger.nextExecution(new org.springframework.scheduling.TriggerContext() {
            @Override
            public Clock getClock() {
                return Clock.system(istZone);
            }

            @Override
            public Instant lastScheduledExecution() {
                return null;
            }

            @Override
            public Instant lastActualExecution() {
                return null;
            }

            @Override
            public Instant lastCompletion() {
                return null;
            }
        });

        assertNotNull(nextExecution);
        ZonedDateTime nextZoned = nextExecution.atZone(istZone);
        assertEquals(18, nextZoned.getHour(), "Scheduled trigger must execute at 18:00 (6:00 PM IST)");
        assertEquals(0, nextZoned.getMinute());
        assertNotEquals(1, nextZoned.getHour(), "Must not execute at 1:00 AM");
    }
}
