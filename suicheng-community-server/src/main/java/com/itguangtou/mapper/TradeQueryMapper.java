package com.itguangtou.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface TradeQueryMapper {
    List<LockProductRow> lockProduct(@Param("product") Long product, @Param("community") Long community, @Param("simulation") boolean simulation);

    List<Long> lockDiscount(@Param("voucher") Long voucher,
            @Param("user") Long user,
            @Param("time") LocalDateTime time,
            @Param("community") Long community,
            @Param("total") Long total);

    List<OrdersRow> orders(@Param("user") Long user, @Param("merchantShopId") Long merchantShopId, @Param("tradeId") String tradeId);

    List<com.itguangtou.pojo.entity.ShopOrder> lockOrder(@Param("order") String order,
            @Param("user") Long user,
            @Param("merchantShopId") Long merchantShopId);

    @lombok.Data
    class LockProductRow {
        private Long shopId;
        private String shop;
        private String name;
        private Long price;
        private Integer stock;
        private String cover;
        private String spec;
    }

    @lombok.Data
    class OrdersRow {
        private String pickupCode;
        private String id;
        private String tradeId;
        private String shopId;
        private String shop;
        private Long amount;
        private Long fee;
        private String state;
        private String deadline;
        private String createdAt;
        private LocalDateTime expiresAt;
        private String tradeState;
        private Long total;
        private String delivery;
        private String shopLocation;
        private String recipient;
        private String phone;
        private String address;
        private String remark;
        private Boolean reviewed;
    }
}
