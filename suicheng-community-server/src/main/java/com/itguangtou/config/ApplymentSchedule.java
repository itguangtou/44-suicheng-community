package com.itguangtou.config;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.mapper.ShopApplymentMapper;
import com.itguangtou.pojo.entity.ShopApplyment;
import com.itguangtou.service.ShopCollectionService;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("dev & !prod")
@RequiredArgsConstructor
@Slf4j
public class ApplymentSchedule {
    private final ShopApplymentMapper applications;
    private final ShopCollectionService service;

    private final org.springframework.beans.factory.ObjectProvider<com.itguangtou.demo.DemoJobs> demo;

    @Scheduled(fixedDelay = 5000)
    public void refresh() {
        var jobs = demo.getIfAvailable();
        if (jobs==null) refreshCurrent();
        else jobs.run(this::refreshCurrent);
    }

    private void refreshCurrent() {
        for (var row : applications.selectList(Wrappers.<ShopApplyment>lambdaQuery()
                .select(ShopApplyment::getShopId).le(ShopApplyment::getDueAt,LocalDateTime.now())
                .orderByAsc(ShopApplyment::getDueAt).last("LIMIT 50"))) {
            try {
                service.refreshDue(row.getShopId());
            } catch (RuntimeException e) {
                log.warn("门店 {} 收款进度同步失败",row.getShopId(),e);
            }
        }
    }
}
