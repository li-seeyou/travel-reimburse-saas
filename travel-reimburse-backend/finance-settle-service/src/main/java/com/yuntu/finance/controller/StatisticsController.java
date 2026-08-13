package com.yuntu.finance.controller;

import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.finance.dto.StatisticsDTO;
import com.yuntu.finance.service.StatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 财务统计分析控制器（仅财务可访问）
 * <p>
 * 4 个子页面 + 2 个钻取接口：
 * - /overview            付款概览
 * - /dept-ranking        部门费用排行
 * - /person-ranking      人员报销排行
 * - /expense-type        费用类型分布
 * - /dept-drilldown      部门→员工钻取
 * - /person-drilldown    员工→单据钻取
 */
@RestController
@RequestMapping("/statistics")
@RequiredArgsConstructor
public class StatisticsController {

    private final StatisticsService statisticsService;

    /** 1. 付款概览：KPI + 趋势 + 日分布 + 支付方式 */
    @GetMapping("/overview")
    public Result<StatisticsDTO> getOverview(@RequestParam(required = false) String month) {
        RoleGuard.requireFinance();
        Long tenantId = LoginUserContext.getTenantId();

        StatisticsDTO dto = new StatisticsDTO();
        dto.setMonth(effectiveMonth(month));
        dto.setKpiCards(statisticsService.getKpiCards(tenantId, dto.getMonth()));
        dto.setYearlyTrend(statisticsService.getYearlyTrend(tenantId));
        dto.setDailyDistribution(statisticsService.getDailyDistribution(tenantId, dto.getMonth()));
        dto.setPaymentMethodDistribution(statisticsService.getPaymentMethodDistribution(tenantId, dto.getMonth()));
        return Result.ok(dto);
    }

    /** 2. 部门费用排行 */
    @GetMapping("/dept-ranking")
    public Result<StatisticsDTO> getDeptRanking(@RequestParam(required = false) String month) {
        RoleGuard.requireFinance();
        Long tenantId = LoginUserContext.getTenantId();

        StatisticsDTO dto = new StatisticsDTO();
        dto.setMonth(effectiveMonth(month));
        dto.setDeptRanking(statisticsService.getDeptRanking(tenantId, dto.getMonth()));
        return Result.ok(dto);
    }

    /** 3. 人员报销排行 */
    @GetMapping("/person-ranking")
    public Result<StatisticsDTO> getPersonRanking(@RequestParam(required = false) String month) {
        RoleGuard.requireFinance();
        Long tenantId = LoginUserContext.getTenantId();

        StatisticsDTO dto = new StatisticsDTO();
        dto.setMonth(effectiveMonth(month));
        dto.setPersonRanking(statisticsService.getPersonRanking(tenantId, dto.getMonth()));
        return Result.ok(dto);
    }

    /** 4. 费用类型分布 */
    @GetMapping("/expense-type")
    public Result<StatisticsDTO> getExpenseType(@RequestParam(required = false) String month,
                                                 @RequestParam(required = false) Integer year) {
        RoleGuard.requireFinance();
        Long tenantId = LoginUserContext.getTenantId();

        int y = (year != null) ? year : java.time.LocalDate.now().getYear();
        StatisticsDTO dto = new StatisticsDTO();
        dto.setMonth(effectiveMonth(month));
        dto.setExpenseTypeDistribution(statisticsService.getExpenseTypeDistribution(tenantId, dto.getMonth()));
        dto.setExpenseTypeTop10(statisticsService.getExpenseTypeTop10(tenantId, y));
        return Result.ok(dto);
    }

    /** 钻取：部门→员工 */
    @GetMapping("/dept-drilldown")
    public Result<StatisticsDTO> getDeptDrilldown(@RequestParam Long deptId,
                                                 @RequestParam(required = false) String month) {
        RoleGuard.requireFinance();
        Long tenantId = LoginUserContext.getTenantId();

        StatisticsDTO dto = new StatisticsDTO();
        dto.setMonth(effectiveMonth(month));
        dto.setDeptDrilldown(statisticsService.getDeptDrilldown(tenantId, deptId, dto.getMonth()));
        return Result.ok(dto);
    }

    /** 钻取：员工→单据 */
    @GetMapping("/person-drilldown")
    public Result<StatisticsDTO> getPersonDrilldown(@RequestParam Long empId,
                                                    @RequestParam(required = false) String month) {
        RoleGuard.requireFinance();
        Long tenantId = LoginUserContext.getTenantId();

        StatisticsDTO dto = new StatisticsDTO();
        dto.setMonth(effectiveMonth(month));
        dto.setPersonDrilldown(statisticsService.getPersonDrilldown(tenantId, empId, dto.getMonth()));
        return Result.ok(dto);
    }

    private String effectiveMonth(String month) {
        if (month != null && !month.isBlank()) return month;
        return java.time.YearMonth.now().toString();
    }
}