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
    private final org.springframework.beans.factory.ObjectProvider<com.itguangtou.demo.DemoJobs> demo;
    @Scheduled(fixedDelay = 15000)
    public void checkDeadlines() {
        var jobs=demo.getIfAvailable();
        if(jobs==null)expire();
        else jobs.run(this::expire);
    }
    private void expire() { service.expire(); visits.expire(); }
}
