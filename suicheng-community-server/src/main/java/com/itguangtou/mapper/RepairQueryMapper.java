package com.itguangtou.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface RepairQueryMapper {
    List<Long> communities(@Param("house") Long house, @Param("user") Long user);

    List<WorkersRow> workers(@Param("community") Long community);

    List<EventsRow> events(@Param("scope") Long scope, @Param("staff") boolean staff);

    List<TicketsRow> tickets(@Param("scope") Long scope, @Param("staff") boolean staff);

    @lombok.Data
    class WorkersRow {
        private String id;
        private String name;
        private String phone;
        private String skill;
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
        private String status;
        private String area;
        private Long id;
        private String fullRoom;
        private String category;
        private String description;
        private String expected;
        private String name;
        private String phone;
        private String createdAt;
        private String finishedAt;
        private Integer score;
        private Boolean disputed;
        private Boolean visited;
    }
}
