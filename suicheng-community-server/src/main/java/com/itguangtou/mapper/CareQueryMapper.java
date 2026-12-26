package com.itguangtou.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface CareQueryMapper {
    List<Long> memberIds(@Param("house") Long house,
            @Param("community") Long community,
            @Param("user") Long user, @Param("familyOnly") boolean familyOnly);

    List<ProfilesRow> profiles(@Param("community") Long community, @Param("actor") Long actor);

    List<Long> allowedProfiles(@Param("profile") Long profile,
            @Param("actor") Long actor,
            @Param("scope") String scope);

    List<AlertsRow> alerts(@Param("community") Long community);

    int resolveAlert(@Param("resolution") String resolution,
            @Param("id") Long id,
            @Param("community") Long community);

    @lombok.Data
    class ProfilesRow {
        private Long userId;
        private String id;
        private String houseId;
        private String name;
        private LocalDate birth;
        private String ability;
        private String fullRoom;
        private String emergencyName;
        private String emergencyPhone;
        private Integer monthLimit;
        private Integer visitLimit;
        private LocalDate benefitUntil;
        private Boolean collectHealth;
        private Boolean shareHealth;
    }

    @lombok.Data
    class AlertsRow {
        private String id;
        private String name;
        private String fullRoom;
        private String kind;
        private String note;
        private String resolution;
        private String createdAt;
    }
}
