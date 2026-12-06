package com.parking.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 客户车辆信息实体（绑定客户账号与车牌）
 */
@Data
@TableName("user_vehicle")
public class UserVehicle {
    @TableId(type = IdType.AUTO)
    private Integer vehicleId;
    private Integer userId;   // 所属客户用户ID
    private String carNum;    // 车牌号
    private Integer carType;  // 1临时车 2月租车 3免费车
    private LocalDateTime createTime;
}
