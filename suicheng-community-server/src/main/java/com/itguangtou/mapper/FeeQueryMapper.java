package com.itguangtou.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface FeeQueryMapper {
    List<HomesRow> homes(@Param("community") Long community, @Param("user") Long user);

    List<BillsRow> bills(@Param("community") Long community, @Param("user") Long user, @Param("archive") boolean archive);

    List<BatchRow> batches(@Param("community") long community);

    @lombok.Data
    class BatchRow {
        private String batchNo;
        private String cycle;
        private String item;
        private String issuedBy;
        private String createdAt;
        private int total;
        private int paid;
        private int unpaid;
        private long outstanding;
    }

    List<FollowHistoryRow> followHistory(@Param("community") Long community);

    List<LockBillRow> lockBill(@Param("id") Long id, @Param("user") Long user);

    @lombok.Data
    class HomesRow {
        private String id;
        private String fullRoom;
        private String building;
    }

    @lombok.Data
    class BillsRow {
        private Long receiptAmount;
        private String id;
        private String fullRoom;
        private String ownerName;
        private String cycle;
        private String item;
        private Long amount;
        private String receiptNo;
        private String paidAt;
        private String method;
        private Boolean reminded;
        private String houseId;
        private String pricing;
        private String batchNo;
        private String voidBy;
        private String voidAt;
        private String voidReason;
    }

    @lombok.Data
    class FollowHistoryRow {
        private String id;
        private String cycle;
        private String staffId;
        private String revokedAt;
        private String revokedBy;
        private String revokeReason;
        private String fullRoom;
        private String item;
        private String note;
        private String createdAt;
    }

    @lombok.Data
    class LockBillRow {
        private Long communityId;
        private String receiptNo;
        private Long houseId;
        private Long amount;
    }
}
