package com.itguangtou.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OperationsQueryMapper {
    List<LedgerRow> ledger(@Param("community") Long community, @Param("shopId") Long shopId);

    List<LockDisputeRow> lockDispute(@Param("community") Long community, @Param("order") String order);

    List<LockContractRow> lockContract(@Param("community") Long community, @Param("shop") Long shop);

    List<LockUnsettledRow> lockUnsettled(@Param("shop") Long shop, @Param("cutoff") LocalDateTime cutoff);

    List<SettlementsRow> settlements(@Param("community") Long community, @Param("shopId") Long shopId);

    int approve(@Param("staff") Long staff,
            @Param("id") String id,
            @Param("community") Long community);

    List<String> lockCompletedOrders(@Param("order") String order, @Param("user") Long user);

    List<StoreReviewsRow> storeReviews(@Param("community") Long community, @Param("shop") Long shop);

    List<ReviewsRow> reviews(@Param("community") Long community, @Param("shopId") Long shopId);

    int reply(@Param("text") String text,
            @Param("id") String id,
            @Param("community") Long community,
            @Param("shopId") Long shopId);

    @lombok.Data
    class LedgerRow {
        private String id;
        private String shopId;
        private String shop;
        private String state;
        private Long amount;
        private Long fee;
        private String createdAt;
        private String completedAt;
        private String stateTime;
        private String tradeId;
        private String reason;
    }

    @lombok.Data
    class LockDisputeRow {
        private String priorState;
        private long remainingSeconds;
    }

    @lombok.Data
    class LockContractRow {
        private Integer rateBps;
        private Long thresholdFen;
        private Boolean feeIncluded;
    }

    @lombok.Data
    class LockUnsettledRow {
        private Long amount;
        private Long fee;
        private String id;
    }

    @lombok.Data
    class SettlementsRow {
        private String id;
        private String shop;
        private String state;
        private Long amount;
        private Long commission;
        private String createdAt;
    }

    @lombok.Data
    class StoreReviewsRow {
        private Integer stars;
        private String content;
        private String tags;
        private String reply;
        private String createdAt;
    }

    @lombok.Data
    class ReviewsRow {
        private String orderId;
        private Integer stars;
        private String content;
        private Boolean anonymous;
        private String tags;
        private String reply;
        private String handling;
        private String shop;
        private String createdAt;
    }
}
