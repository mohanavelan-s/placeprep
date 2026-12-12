package com.placeprep.config;

import com.placeprep.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.support.CronTrigger;

import java.time.ZoneId;

@Configuration
public class NotificationSchedulerConfig implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(NotificationSchedulerConfig.class);

    private final NotificationService notificationService;

    @Value("${placeprep.notification.scheduler-enabled:true}")
    private boolean schedulerEnabled;

    @Value("${placeprep.notification.cron:0 0 18 * * *}")
    private String rawCron;

    @Value("${placeprep.app.default-timezone:Asia/Calcutta}")
    private String defaultTimezone;

    public NotificationSchedulerConfig(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar taskRegistrar) {
        if (!schedulerEnabled) {
            log.info("[notifications] Notification scheduler is disabled (placeprep.notification.scheduler-enabled=false).");
            return;
        }

        String normalized = normalizeCron(rawCron);
        ZoneId zone = resolveZone(defaultTimezone);
        log.info("[notifications] Scheduling daily notification sweep with cron '{}' in timezone '{}' (raw: '{}')", normalized, zone, rawCron);
        try {
            CronTrigger trigger = new CronTrigger(normalized, zone);
            taskRegistrar.addCronTask(new CronTask(notificationService::runDailySweep, trigger));
        } catch (Exception e) {
            log.error("[notifications] Failed to schedule with cron '{}' and timezone '{}': {}. Falling back to default '0 0 18 * * *' in Asia/Calcutta", normalized, zone, e.getMessage());
            CronTrigger fallbackTrigger = new CronTrigger("0 0 18 * * *", ZoneId.of("Asia/Calcutta"));
            taskRegistrar.addCronTask(new CronTask(notificationService::runDailySweep, fallbackTrigger));
        }
    }

    public static ZoneId resolveZone(String timezoneStr) {
        if (timezoneStr == null || timezoneStr.isBlank()) {
            return ZoneId.of("Asia/Calcutta");
        }
        try {
            return ZoneId.of(timezoneStr.trim());
        } catch (Exception ex) {
            return ZoneId.of("Asia/Calcutta");
        }
    }

    public static String normalizeCron(String cron) {
        if (cron == null || cron.trim().isEmpty()) {
            return "0 0 18 * * *";
        }
        String trimmed = cron.trim();
        String[] parts = trimmed.split("\\s+");
        if (parts.length == 5) {
            // Standard 5-field UNIX cron (min hour dom mon dow) -> convert to 6-field Spring cron (sec min hour dom mon dow)
            return "0 " + trimmed;
        }
        if (parts.length == 6) {
            return trimmed;
        }
        return "0 0 18 * * *";
    }
}
