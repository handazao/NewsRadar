package com.newsradar.app.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SampleScheduler {
    private static final Logger log = LoggerFactory.getLogger(SampleScheduler.class);

    @Scheduled(fixedDelayString = "${scheduler.sample.delay-ms:60000}")
    public void heartbeat() {
        log.info("Scheduler heartbeat OK");
    }
}
