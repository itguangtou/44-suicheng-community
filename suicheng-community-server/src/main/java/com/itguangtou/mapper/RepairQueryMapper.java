package com.itguangtou.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface RepairQueryMapper {
    List<Long> communities(@Param("house") Long house, @Param("user") Long user);

    List<WorkersRow> workers(@Param("community") Long community);

    List<WorkersRow> workersPage(@Param("page") Page<WorkersRow> page,
                                 @Param("community") Long community,
                                 @Param("keyword") String keyword,
                                 @Param("skill") String skill,
                                 @Param("bound") Boolean bound,
                                 @Param("enabled") Boolean enabled);

    List<EventsRow> events(@Param("scope") Long scope, @Param("staff") boolean staff);

    List<EventsRow> eventsByIds(@Param("ids") List<Long> ids);

    List<TicketsRow> tickets(@Param("scope") Long scope, @Param("staff") boolean staff);

    SummaryRow ownerSummary(@Param("user") Long user);

    List<TicketsRow> ownerTicketsPage(@Param("user") Long user,
                                      @Param("status") String status,
                                      @Param("limit") int limit,
                                      @Param("offset") int offset);

    WorkerSummaryRow workerSummary(@Param("workerId") Long workerId);

    List<TicketsRow> workerTicketsPage(@Param("workerId") Long workerId,
                                       @Param("status") String status,
                                       @Param("limit") int limit,
                                       @Param("offset") int offset);

    TicketsRow workerTicketDetail(@Param("workerId") Long workerId, @Param("id") Long id);

    @lombok.Data
    class SummaryRow {
        private long total;
        private long processing;
        private long completed;
    }

    @lombok.Data
    class WorkerSummaryRow {
        private long assigned;
        private long serving;
        private long monthCompleted;
        private Double avgScore;
    }

    @lombok.Data
    class WorkersRow {
        private String id;
        private String name;
        private String phone;
        private String skill;
        private Long userId;
        private Boolean enabled;
        private Integer workload;
    }

    @lombok.Data
    class EventsRow {
        private Long repairId;
        private String note;
        private String createdAt;
    }

    @lombok.Data
    class TicketsRow {
        private String images;
        private String finishImages;
        private String status;
        private String area;
        private Long id;
        private String fullRoom;
        private String category;
        private String description;
        private String expected;
        private String name;
        private String phone;
        private String ownerName;
        private String ownerPhone;
        private String createdAt;
        private String finishedAt;
        private Integer score;
        private Boolean disputed;
        private Boolean visited;
    }
}
