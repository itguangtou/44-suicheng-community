package com.itguangtou.demo;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("demo & dev & !prod")
@RequiredArgsConstructor
@Slf4j
public class DemoJobs {
    private final DemoDirectory directory;
    public void run(Runnable job) {
        for(String catalog:directory.active()){
            DemoContext.enter(catalog);
            try{job.run();}catch(RuntimeException e){log.error("演示批次定时任务失败",e);}
            finally{DemoContext.leave();}
        }
    }
}
