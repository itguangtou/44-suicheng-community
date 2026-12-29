package com.itguangtou.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface OverviewQueryMapper {
    List<FeeTrendRow> feeTrend(@Param("community") Long community,
            @Param("start") String start,
            @Param("end") String end);

    List<RepairCategoriesRow> repairCategories(@Param("community") Long community,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    Long arbitrations(@Param("community") Long community);

    List<ShopRanksRow> shopRanks(@Param("today") LocalDate today,
            @Param("community") Long community,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    List<SettlementSummaryRow> settlementSummary(@Param("community") Long community);

    Long pendingAlerts(@Param("community") Long community);

    List<MonthlyFeesRow> monthlyFees(@Param("community") Long community,
            @Param("start") String start,
            @Param("end") String end);

    List<MonthlySalesRow> monthlySales(@Param("community") Long community,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    List<MonthlyCouponsRow> monthlyCoupons(@Param("community") Long community,
            @Param("start") String start,
            @Param("end") String end);

    List<MonthlyRepairsRow> monthlyRepairs(@Param("community") Long community,
            @Param("start") LocalDate start,
            @Param("end") LocalDate end);

    @lombok.Data
    class FeeTrendRow {
        private Long total;
        private Long due;
        private String cycle;
        private Integer billCount;
        private Integer unpaidCount;
    }

    @lombok.Data
    class RepairCategoriesRow {
        private String category;
        private Integer quantity;
    }

    @lombok.Data
    class ShopRanksRow {
        private Long shopId;
        private String shop;
        private Long net;
        private Long refunded;
        private Long today;
    }

    @lombok.Data
    class SettlementSummaryRow {
        private Integer quantity;
        private Long total;
    }

    @lombok.Data
    class MonthlyFeesRow {
        private String cycle;
        private Long total;
        private Long paid;
    }

    @lombok.Data
    class MonthlySalesRow {
        private Integer saleYear;
        private Integer saleMonth;
        private Long total;
        private Long refunded;
    }

    @lombok.Data
    class MonthlyCouponsRow {
        private String period;
        private Long issued;
        private Long used;
    }

    @lombok.Data
    class MonthlyRepairsRow {
        private Integer finishYear;
        private Integer finishMonth;
        private Long quantity;
    }
}
