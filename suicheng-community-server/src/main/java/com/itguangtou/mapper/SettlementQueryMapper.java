package com.itguangtou.mapper;

import lombok.Data;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SettlementQueryMapper {
    @Data class Store {
        private Long id;
        private String shop, category, bank, tail, submitted, reviewed;
        private Integer rateBps;
        private Long thresholdFen, products, orders, overdue, net30;
        private Boolean feeIncluded, paused;
        private String status;
        private Double score;
    }
    @Data class Item {
        private Long shopId, amount, fee, commission;
        private String id, statement, state, created;
        private Integer rateBps;
        private LocalDateTime completed;
    }

    List<Store> stores(@Param("community") long community, @Param("shopId") Long shopId,
                       @Param("before") LocalDateTime before);
    List<Item> items(@Param("community") long community, @Param("shopId") Long shopId,
                     @Param("summary") boolean summary);
    long overdue(@Param("shop") long shop, @Param("before") LocalDateTime before);
}
