package com.itguangtou.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface MarketingQueryMapper {
    int toggleCoupon(@Param("community") long community, @Param("id") long id);

    Long spent(@Param("community") Long community, @Param("period") String period);

    List<OwnersRow> owners(@Param("community") Long community);

    List<WalletRow> wallet(@Param("community") Long community, @Param("user") Long user);

    List<CouponsRow> coupons(@Param("community") Long community);

    List<BatchesRow> batches(@Param("community") Long community);

    List<Long> eligibleMembers(@Param("community") Long community, @Param("user") Long user);

    List<ReceivedRow> received(@Param("community") Long community, @Param("user") Long user);

    @lombok.Data
    class OwnersRow {
        private String userId;
        private String name;
        private String building;
        private String roomNo;
        private String fullRoom;
        private String phone;
        private Integer relation;
    }

    @lombok.Data
    class WalletRow {
        private String id;
        private String voucherId;
        private String name;
        private String category;
        private Long amount;
        private Long minSpend;
        private String state;
        private LocalDateTime expiresAt;
        private String description;
    }

    @lombok.Data
    class CouponsRow {
        private String id;
        private String name;
        private String category;
        private Long amount;
        private Long minSpend;
        private Integer total;
        private Integer validity;
        private Integer perUser;
        private String description;
        private String status;
        private String creator;
        private String reviewer;
        private String reviewNote;
        private String createdAt;
        private String reviewedAt;
        private Integer issued;
        private Integer redeemed;
    }

    @lombok.Data
    class BatchesRow {
        private String id;
        private String voucherId;
        private String name;
        private String label;
        private Integer qty;
        private Integer owners;
        private Integer perUser;
        private String operatorName;
        private String reviewer;
        private String createdAt;
        private String note;
    }

    @lombok.Data
    class ReceivedRow {
        private String id;
        private Integer quantity;
    }
}
