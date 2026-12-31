package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_repair")
public class Repair {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long communityId;
    private Long userId;
    private Long houseId;
    private String area;
    private String category;
    private String description;
    private String expected;
    private String images;
    private String finishImages;
    private String status;
    private Long workerId;
    private LocalDateTime createdAt;
    private LocalDateTime finishedAt;
    private Integer score;
    private Integer disputed;
    private Integer visited;
}
