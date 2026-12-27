package com.itguangtou.config;

import com.itguangtou.exception.BusinessException;
import com.itguangtou.service.OperationsService;
import com.itguangtou.service.SimulationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;

@Slf4j
@Profile("dev & !prod")
@Configuration
@ConditionalOnProperty(name="community.deadlines.enabled",matchIfMissing=true,havingValue="true")
@RequiredArgsConstructor
public class SimulationSchedule {
    private final SimulationService simulation;
    private final OperationsService operations;
    private final org.springframework.beans.factory.ObjectProvider<com.itguangtou.demo.DemoJobs> demo;

    // 到期自动出单，保留物业复核。每个商家独立事务，低分或未达门槛下次再试。
    @Scheduled(initialDelay=60000,fixedDelay=3600000)
    public void generate() {
        var jobs=demo.getIfAvailable();
        if(jobs==null)generateCurrent();
        else jobs.run(this::generateCurrent);
    }
    private void generateCurrent() {
        for(var due:simulation.due()) {
            try { operations.generate(due.community(),due.shop()); }
            catch (BusinessException ex) { log.debug("商家 {} 暂缓结算 {}",due.shop(),ex.getMessage()); }
        }
    }
}
