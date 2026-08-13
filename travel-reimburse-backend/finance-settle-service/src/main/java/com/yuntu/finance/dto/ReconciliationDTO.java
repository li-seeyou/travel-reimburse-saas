package com.yuntu.finance.dto;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 对账管理 - 聚合页面数据
 */
@Data
public class ReconciliationDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 企业银行卡列表 + 每张卡的收入/支出汇总 */
    private List<CardSummary> cards;

    /** 员工收支汇总 */
    private List<EmployeeSummary> employees;

    /** 全局统计 */
    private BigDecimal totalIncome;       // 企业卡总收入（其他收入）
    private BigDecimal totalExpense;      // 企业卡总支出（付款）
    private BigDecimal totalBalance;      // 所有启用的企业卡余额合计
    private Integer cardCount;            // 已启用卡数量
    private Integer employeeCount;        // 有过收支的员工数

    @Data
    public static class CardSummary implements Serializable {
        private Long cardId;
        private String cardNo;
        private String cardNoMasked;
        private String cardName;
        private String bankName;
        private String accountHolder;
        private BigDecimal balance;       // 当前余额
        private BigDecimal monthIncome;
        private BigDecimal monthExpense;
        private BigDecimal totalIncome;
        private BigDecimal totalExpense;
        private Integer txnCount;         // 流水条数
        private Integer status;
    }

    @Data
    public static class EmployeeSummary implements Serializable {
        private Long empId;
        private String empName;
        private String empCardNoMasked;   // 脱敏
        private BigDecimal totalIncome;   // 累计报销到账金额
        private Integer paymentCount;     // 付款笔数
        private String lastPaymentTime;
    }
}
