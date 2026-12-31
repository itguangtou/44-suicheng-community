package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_visit")
public class VisitOrder {
    private String contactName;
    private String contactPhone;
    private String roomSnapshot;
    private String coverSnapshot;
    private Long voucherId;
    private Integer discount;
    private LocalDateTime reviewedAt;
    @TableId(type = IdType.INPUT)
    private String id;
    private Long communityId;
    private Long profileId;
    private Long houseId;
    private Long bookedBy;
    private Long serviceId;
    private String category;
    private String name;
    private LocalDateTime scheduledAt;
    private Integer durationMinutes;
    private Integer price;
    private Integer benefit;
    private Boolean risky;
    private String remark;
    private String status;
    private Long providerShopId;
    private String providerName;
    private Long staffId;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private LocalDateTime confirmedAt;
    private Boolean selfOk;
    private Boolean contactOk;
    private Integer stars;
    private String complaint;
    private LocalDateTime createdAt;
}
