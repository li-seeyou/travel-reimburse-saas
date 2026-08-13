package com.yuntu.finance.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.common.result.PageResult;
import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.finance.entity.FinancePayment;
import com.yuntu.finance.mapper.FinancePaymentMapper;
import com.yuntu.finance.service.FinancePaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 企业管理员视角的付款台账查询
 *
 * <p>仅允许 ENTERPRISE_ADMIN 访问，复用 FinancePaymentService.enrichPayment
 * 填充单号 / 收款人姓名 / 财务姓名 / 银行卡脱敏等展示字段。
 */
@Slf4j
@RestController
@RequestMapping("/enterprise/payment")
@RequiredArgsConstructor
public class EnterprisePaymentController {

    private final FinancePaymentMapper financePaymentMapper;
    private final FinancePaymentService financePaymentService;

    /**
     * 企业维度付款台账（全员）
     */
    @GetMapping("/page")
    public PageResult<FinancePayment> getEnterprisePaymentPage(
            @RequestParam(required = false) Integer payStatus,
            @RequestParam(required = false) Long financeEmpId,
            @RequestParam(required = false) Long deptId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        RoleGuard.requireEnterpriseAdmin();

        Long tenantId = LoginUserContext.getTenantId();
        LambdaQueryWrapper<FinancePayment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FinancePayment::getTenantId, tenantId);
        if (payStatus != null) {
            wrapper.eq(FinancePayment::getPayStatus, payStatus);
        }
        if (financeEmpId != null) {
            wrapper.eq(FinancePayment::getFinanceEmpId, financeEmpId);
        }
        if (keyword != null && !keyword.isBlank()) {
            wrapper.like(FinancePayment::getPaymentNo, keyword);
        }
        if (deptId != null) {
            // deptId 维度需要 join expense_bill；这里采用子查询兜底，简洁起见用 EXISTS
            wrapper.apply("AND EXISTS (SELECT 1 FROM expense_bill eb " +
                    "WHERE eb.id = finance_payment.bill_id " +
                    "AND eb.dept_id = " + deptId + " AND eb.is_deleted = 0)");
        }
        if (startDate != null && !startDate.isBlank()) {
            wrapper.ge(FinancePayment::getPayTime, LocalDate.parse(startDate).atStartOfDay());
        }
        if (endDate != null && !endDate.isBlank()) {
            wrapper.le(FinancePayment::getPayTime, LocalDate.parse(endDate).atTime(23, 59, 59));
        }
        wrapper.orderByDesc(FinancePayment::getCreateTime);

        Page<FinancePayment> pageResult = new Page<>(page, size);
        Page<FinancePayment> result = financePaymentMapper.selectPage(pageResult, wrapper);
        for (FinancePayment p : result.getRecords()) {
            financePaymentService.enrichPaymentPublic(p);
        }
        return PageResult.ok(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
    }
}