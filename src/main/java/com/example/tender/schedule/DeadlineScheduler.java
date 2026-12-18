package com.example.tender.schedule;

import com.example.tender.config.AppProperties;
import com.example.tender.service.TenderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 定时把已过投标截止时间的项目自动置为“已截止”，避免出现“仍在招标中”的过期公告。 */
@Component
public class DeadlineScheduler {

    private static final Logger log = LoggerFactory.getLogger(DeadlineScheduler.class);

    private final TenderService tenderService;
    private final AppProperties appProperties;

    public DeadlineScheduler(TenderService tenderService, AppProperties appProperties) {
        this.tenderService = tenderService;
        this.appProperties = appProperties;
    }

    @Scheduled(initialDelay = 30_000, fixedDelayString = "${app.deadline-scan-interval-ms:60000}")
    public void closeExpiredTenders() {
        if (!appProperties.isDeadlineScanEnabled()) {
            return;
        }
        try {
            int count = tenderService.closeExpiredTenders();
            if (count > 0) {
                log.info("定时任务：{} 个项目的投标已自动截止", count);
            }
        } catch (Exception e) {
            log.error("截止时间扫描任务执行失败", e);
        }
    }
}
