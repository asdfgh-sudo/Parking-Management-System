package com.parking.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 车位预约实体
 */
@Data
@TableName("space_reservation")
public class SpaceReservation {
    @TableId(type = IdType.AUTO)
    private Integer reservationId;
    private String reservationNo;    // 预约单号
    private Integer userId;          // 预约客户用户ID
    private String carNum;           // 预约车牌号
    private Integer spaceId;         // 预约车位ID
    private LocalDateTime startTime; // 预约开始时间
    private LocalDateTime endTime;   // 预约结束时间
    private Integer status;          // 0待入场 1已入场 2已取消 3已过期
    private LocalDateTime createTime;
}
