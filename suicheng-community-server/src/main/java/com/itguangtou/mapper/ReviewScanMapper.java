package com.itguangtou.mapper;

import org.apache.ibatis.annotations.Mapper;
import java.util.List;

@Mapper
public interface ReviewScanMapper {
    record Job(String ticket, String mediaId, int slot, long userId) {}
    record Photo(String orderId, String photos, int slot) {}

    void enqueue(String mediaId, int slot, String ticket);
    List<Job> queued();
    int claim(String ticket);
    int submitted(String ticket, String trace);
    Photo photo(String ticket);
    String mediaForTrace(String trace);
    String lockChecking(String mediaId);
    int verdict(String mediaId, String trace, String verdict);
    List<String> results(String mediaId);
    int finish(String mediaId, String status);
    int expire();
    int purge();
}
