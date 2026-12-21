package com.itguangtou.config;

import com.itguangtou.service.TradeService;
import com.itguangtou.service.VisitService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration
@ConditionalOnProperty(name="community.deadlines.enabled",matchIfMissing=true,havingValue="true")
@EnableScheduling
@RequiredArgsConstructor
public class TradeSchedule {
    private final TradeService service;
    private final VisitService visits;
    @Scheduled(fixedDelay = 15000)
    public void checkDeadlines() { service.expire(); visits.expire(); }
}
