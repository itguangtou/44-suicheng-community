package com.itguangtou.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CatalogQueryMapper {
    List<ProductsRow> products(@Param("community") Long community,
            @Param("shopId") Long shopId,
            @Param("published") boolean published, @Param("simulation") boolean simulation);

    int reviewProduct(@Param("status") String status,
            @Param("reason") String reason,
            @Param("staff") Long staff,
            @Param("id") Long id,
            @Param("community") Long community);

    @lombok.Data
    class ProductsRow {
        private String id;
        private String shopId;
        private String shop;
        private String name;
        private String category;
        private String description;
        private Long price;
        private String spec;
        private String unit;
        private Integer stock;
        private Integer sales;
        private String cover;
        private String extraImages;
        private String status;
        private String reason;
    }
}
