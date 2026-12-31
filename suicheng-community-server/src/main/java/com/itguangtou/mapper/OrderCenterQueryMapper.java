package com.itguangtou.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OrderCenterQueryMapper {
    List<MallEntriesRow> mallEntries(@Param("user") Long user, @Param("community") Long community);

    List<FeeEntriesRow> feeEntries(@Param("community") Long community, @Param("user") Long user);

    List<VisitEntriesRow> visitEntries(@Param("community") Long community,
            @Param("user") Long user,
            @Param("module") String module);

    List<MallLinesRow> mallLines(@Param("ids") List<String> ids);

    List<FeeLinesRow> feeLines(@Param("ids") List<String> ids,
            @Param("community") Long community,
            @Param("user") Long user);

    List<VisitLinesRow> visitLines(@Param("ids") List<String> ids);

    @lombok.Data
    class MallEntriesRow {
        private String id;
        private LocalDateTime createdAt;
        private String delivery;
        private String state;
        private Boolean reviewed;
    }

    @lombok.Data
    class FeeEntriesRow {
        private String billId;
        private LocalDateTime sortTime;
        private String receiptNo;
    }

    @lombok.Data
    class VisitEntriesRow {
        private Long profileId;
        private String status;
        private LocalDateTime finishedAt;
        private LocalDateTime reviewedAt;
        private String id;
        private LocalDateTime createdAt;
        private int stars;
    }

    @lombok.Data
    class MallLinesRow {
        private String tradeState;
        private String id;
        private String tradeId;
        private String shop;
        private Long amount;
        private String name;
        private String cover;
        private Integer qty;
    }

    @lombok.Data
    class FeeLinesRow {
        private Long receiptAmount;
        private String anchorId;
        private String id;
        private String fullRoom;
        private String cycle;
        private String item;
        private Long amount;
    }

    @lombok.Data
    class VisitLinesRow {
        private String id;
        private Long profileId;
        private Integer benefit;
        private Long price;
        private Integer discount;
        private LocalDateTime scheduledAt;
        private String person;
        private String staff;
        private String name;
        private String cover;
    }
}
