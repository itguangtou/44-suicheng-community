package com.itguangtou.service;

import com.itguangtou.config.WechatProperties;
import com.itguangtou.mapper.ReviewScanMapper;
import com.itguangtou.mapper.UserMapper;
import com.itguangtou.utils.WechatMiniAppUtils;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.concurrent.*;

@Service
@Profile("prod")
@EnableScheduling
@Slf4j
@RequiredArgsConstructor
public class ReviewScanService {
    private final ReviewScanMapper scans;
    private final ReviewSafety safety;
    private final UserMapper users;
    private final WechatProperties config;
    private final WechatMiniAppUtils wechat;

    // 网络请求不占用订单定时任务线程。繁忙时未领取的任务留在数据库等待下轮。
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(0, 4, 30, TimeUnit.SECONDS,
            new SynchronousQueue<>(), new ThreadPoolExecutor.DiscardPolicy());

    @PreDestroy
    void stop() { workers.shutdown(); }

    @Scheduled(fixedDelay=2000)
    public void dispatch() {
        for (var job:scans.queued()) workers.execute(() -> submit(job));
    }

    @Scheduled(fixedDelay=60000)
    public void timeout() {
        scans.expire();
        scans.purge();
    }

    void submit(ReviewScanMapper.Job job) {
        if (scans.claim(job.ticket())!=1) return;
        try {
            if (config.reviewPushReady()) {
                var trace = wechat.submitReviewPhoto(users.selectById(job.userId()).getOpenid(),job.ticket());
                if (trace!=null && !trace.isBlank() && scans.submitted(job.ticket(),trace)==1) return;
            }
        } catch (RuntimeException failure) {
            log.warn("微信图片检测提交失败，转人工复核");
        }
        scans.finish(job.mediaId(),"pending");
    }

    public byte[] photo(String ticket) {
        if (!ticket.matches("[0-9a-f]{32}")) return null;
        var row=scans.photo(ticket);
        return row==null ? null : safety.photo(row.orderId(),row.photos(),row.slot());
    }

    // 同一评价串行归并。迟到、重复回调不能覆盖已完成或已转人工的决定。
    @Transactional
    public boolean receive(String trace, String suggestion) {
        String media=scans.mediaForTrace(trace);
        if (media==null) return false;
        String photos=scans.lockChecking(media);
        if (photos==null) return true;
        String verdict=switch (suggestion) {
            case "pass","risky" -> suggestion;
            default -> "review";
        };
        if (scans.verdict(media,trace,verdict)==0) return true;
        var status=combine(scans.results(media),photos.split(",").length);
        if (status!=null) scans.finish(media,status);
        return true;
    }

    static String combine(List<String> results,int count) {
        if (results.contains("risky")) return "rejected";
        if (results.size()!=count || count<1) return "pending";
        if (results.stream().anyMatch(v->!"pass".equals(v) && !"review".equals(v))) return null;
        return results.contains("review") ? "pending" : "approved";
    }
}
