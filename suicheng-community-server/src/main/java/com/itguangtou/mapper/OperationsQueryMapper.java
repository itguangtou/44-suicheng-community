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

    List<ReviewItem> reviewItems(@Param("ids") List<String> ids);

    int resubmit(com.itguangtou.pojo.entity.OrderReview row);
    int report(long community,long user,String media,String reason);
    int resolveReports(long community,long staff,String order,long through);

    List<ReviewsRow> ownerReviews(@Param("user") Long user,@Param("order") String order);

    ReviewsRow reviewScope(@Param("order") String order,@Param("community") Long community,
                           @Param("user") Long user,@Param("media") String media);

    StoreReviewSummaryRow storeReviewSummary(@Param("community") Long community,
                                             @Param("shop") Long shop,
                                             @Param("productId") Long productId);

    default List<ReviewsRow> storeReviews(Long community, Long shop) {
        return storeReviews(community, shop, null, "all", 50, 0);
    }

    List<ReviewsRow> storeReviews(@Param("community") Long community,
                                  @Param("shop") Long shop,
                                  @Param("productId") Long productId,
                                  @Param("filter") String filter,
                                  @Param("limit") int limit,
                                  @Param("offset") int offset);

    List<ReviewsRow> reviews(@Param("community") Long community, @Param("shopId") Long shopId);

    int reply(@Param("status") String status, @Param("text") String text,
            @Param("id") String id,
            @Param("community") Long community,
            @Param("shopId") Long shopId);

    @lombok.Data
    class LedgerRow {
        private String delivery;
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
        private String delivery;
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
    class ReviewItem {
        private String orderId;
        private String name;
        private String cover;
        private String category;
        private int qty;
    }

    @lombok.Data
    class StoreReviewSummaryRow {
        private String shop;
        private Double shopAvgStars;
        private long total;
        private Double avgStars;
        private long withImages;
        private long goodCount;
        private long midCount;
        private long badCount;
    }

    @lombok.Data
    class ReviewsRow {
        private String tradeId;
        private String reports;
        private Long reportThrough;
        private String visibility;
        private String replyVisibility;
        private Integer replyVersion;
        private String mediaId;
        private String photos;
        private String delivery;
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
