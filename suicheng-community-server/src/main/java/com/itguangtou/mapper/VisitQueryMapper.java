package com.itguangtou.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface VisitQueryMapper {
    Long subsidyUsed(@Param("profile") Long profile,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    List<HomesRow> homes(@Param("community") Long community, @Param("actor") Long actor);

    List<Long> lockDiscount(@Param("voucher") Long voucher,
            @Param("actor") Long actor,
            @Param("community") Long community,
            @Param("price") int price);

    Integer duplicates(@Param("item") Long item,
            @Param("house") Long house,
            @Param("slot") LocalDateTime slot,
            @Param("profile") Long profile);

    List<VisitsRow> visits(@Param("community") Long community,
            @Param("user") Long user,
            @Param("visitId") String visitId);

    List<WorkerRow> workers(@Param("page") com.baomidou.mybatisplus.extension.plugins.pagination.Page<WorkerRow> page,
            @Param("community") long community, @Param("name") String name, @Param("gender") String gender,
            @Param("skill") String skill, @Param("qualification") String qualification);

    @lombok.Data
    class HomesRow {
        private String id;
        private String fullRoom;
    }

    @lombok.Data
    class VisitsRow {
        private String id;
        private String name;
        private String category;
        private String fullRoom;
        private String profileId;
        private String person;
        private LocalDateTime stateTime;
        private String scheduledAt;
        private String status;
        private String staff;
        private Integer price;
        private Integer benefit;
        private Boolean risky;
        private Boolean selfOk;
        private Boolean contactOk;
        private Integer stars;
        private String complaint;
        private String remark;
        private String coverUrl;
        private Integer durationMinutes;
        private String contactName;
        private String contactPhone;
        private Integer discount;
        private Long bookedBy;
        private String packId;
        private Integer positionNo,total,remaining;
        private Long packDue;
        private Boolean followed;
        private Boolean pairRequired;
        private Boolean simPaid;
        private String preferredGender;
        private LocalDateTime reviewedAt;
        private LocalDateTime finishedAt;
    }

    record WorkerRow(String id, String name, String gender, String skills, String qualification, int workload) {}
}
