package com.yuntu.expense.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.yuntu.common.entity.TenantEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 报销明细实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("expense_item")
public class ExpenseItem extends TenantEntity {

    private Long billId;
    private Integer costType;
    private BigDecimal amount;
    private LocalDate travelDate;
    private Long invoiceId;
    private String remark;
}
