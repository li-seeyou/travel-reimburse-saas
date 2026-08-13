package com.yuntu.audit.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.yuntu.common.entity.TenantEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 出差申请实体（audit-flow-service 本地副本）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("travel_apply")
public class TravelApply extends TenantEntity {

    private Long empId;
    private Long deptId;
    private LocalDate travelStart;
    private LocalDate travelEnd;
    private String travelAddr;
    private String travelReason;
    private BigDecimal estimateAmount;
    private Integer status;
}
