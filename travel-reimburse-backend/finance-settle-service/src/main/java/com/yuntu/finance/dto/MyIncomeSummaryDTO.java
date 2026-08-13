package com.yuntu.finance.dto;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 员工自助收入汇总 DTO
 * <p>
 * 供 EMPLOYEE 角色查看「我的收入」页面顶部统计卡片。
 */
@Data
public class MyIncomeSummaryDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 当前员工 ID */
    private Long empId;

    /** 当前员工姓名 */
    private String empName;

    /** 累计收入（所有到账金额合计） */
    private BigDecimal totalIncome;

    /** 本月收入 */
    private BigDecimal monthIncome;

    /** 累计到账笔数 */
    private Integer totalCount;

    /** 最近一次到账时间 */
    private LocalDateTime lastIncomeTime;
}
