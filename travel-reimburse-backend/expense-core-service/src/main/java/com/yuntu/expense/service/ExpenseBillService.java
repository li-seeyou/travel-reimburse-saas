package com.yuntu.expense.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.common.enums.BillStatusEnum;
import com.yuntu.common.exception.BusinessException;
import com.yuntu.common.security.TenantSecurity;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.common.utils.Util;
import com.yuntu.expense.dto.ExpenseBillDTO;
import com.yuntu.expense.dto.ExpenseItemDTO;
import com.yuntu.expense.entity.AuditRecord;
import com.yuntu.expense.entity.ExpenseBill;
import com.yuntu.expense.entity.ExpenseItem;
import com.yuntu.expense.entity.InvoiceInfo;
import com.yuntu.expense.feign.FinancePaymentClient;
import com.yuntu.expense.mapper.AuditRecordMapper;
import com.yuntu.expense.mapper.EmployeeInfoMapper;
import com.yuntu.expense.mapper.ExpenseBillMapper;
import com.yuntu.expense.mapper.ExpenseItemMapper;
import com.yuntu.expense.mapper.InvoiceInfoMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExpenseBillService {

    private final ExpenseBillMapper expenseBillMapper;
    private final ExpenseItemMapper expenseItemMapper;
    private final AuditRecordMapper auditRecordMapper;
    private final InvoiceInfoMapper invoiceInfoMapper;
    private final FinancePaymentClient financePaymentClient;
    private final com.yuntu.expense.feign.MonthClosingClient monthClosingClient;
    private final EmployeeInfoMapper employeeInfoMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 关账拦截检查：调用财务服务的关账校验接口
     * <p>
     * 2026-08-17 业务侧确认：报销单相关的"新增/修改/提交/撤回/作废"都属于 SUBMIT 操作类型
     * （员工对单据的任何"写"操作都属于新增/修改），关账后统一被拦截；
     * 审批操作（audit 侧）和付款操作（finance 侧）的关账后行为由各自的 service 控制。
     *
     * @param closeMonth 归属关账月份（如 2026-08）
     */
    private void checkMonthClosed(String closeMonth) {
        if (closeMonth == null || closeMonth.isBlank()) {
            return;
        }
        try {
            Long tenantId = LoginUserContext.getTenantId();
            com.yuntu.common.result.Result<Void> result =
                    monthClosingClient.checkCanOperate(tenantId, closeMonth, "SUBMIT");
            if (result == null || result.getCode() != 200) {
                String msg = result != null ? result.getMessage() : "未知错误";
                throw new BusinessException(msg);
            }
        } catch (com.yuntu.common.exception.BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("调用关账校验接口失败: {}", e.getMessage());
        }
    }

    /**
     * 校验报销月份范围：当月 + 前 6 个月（含）
     * 防止前端传入过远历史月份（如去年同月）或未来月份
     */
    private void validateCloseMonthRange(String closeMonth) {
        if (closeMonth == null || closeMonth.isBlank()) {
            return;
        }
        YearMonth target;
        try {
            target = YearMonth.parse(closeMonth);
        } catch (DateTimeParseException e) {
            throw new BusinessException("报销月份格式错误，应为 YYYY-MM");
        }
        YearMonth now = YearMonth.now();
        if (target.isAfter(now)) {
            throw new BusinessException("不允许报销未来月份");
        }
        YearMonth minMonth = now.minusMonths(5);
        if (target.isBefore(minMonth)) {
            throw new BusinessException("仅可报销当月或前 6 个月内的费用，请联系财务补报销");
        }
    }

    public Page<ExpenseBill> getBillPage(Long tenantId, Integer status, String closeMonth, Integer page, Integer size) {
        LambdaQueryWrapper<ExpenseBill> wrapper = new LambdaQueryWrapper<>();
        // 强制使用上下文的 tenantId 和 empId，防止参数注入
        Long safeTenantId = TenantSecurity.resolveTenantId(tenantId);
        wrapper.eq(ExpenseBill::getTenantId, safeTenantId);
        // 所有用户都只看自己的报销单
        Long empId = LoginUserContext.getEmpId();
        wrapper.eq(ExpenseBill::getEmpId, empId);
        if (status != null) {
            // 前端展示把"一级审批中(1)"和"二级审批中(2)"合并为"审批中"
            // 入参 status=1 时实际查询 status IN (1, 2)，避免前端二次拆分数组传参
            if (status == 1) {
                wrapper.in(ExpenseBill::getStatus, BillStatusEnum.LEVEL1_APPROVAL.getCode(),
                        BillStatusEnum.LEVEL2_APPROVAL.getCode());
            } else {
                wrapper.eq(ExpenseBill::getStatus, status);
            }
        }
        if (closeMonth != null && !closeMonth.isBlank()) {
            wrapper.eq(ExpenseBill::getCloseMonth, closeMonth);
        }
        wrapper.orderByDesc(ExpenseBill::getCreateTime);

        Page<ExpenseBill> pageResult = new Page<>(page, size);
        return expenseBillMapper.selectPage(pageResult, wrapper);
    }

    /**
     * 财务报表预览专用：财务按租户查全量报销单（不过滤 empId）
     * 同时补 empName / deptName 字段，避免前端再请求员工/部门字典
     * 仅给财务角色使用，由 controller 端 RoleGuard.requireFinance() 守门
     *
     * @param tenantId  租户ID（可空，为空时取上下文）
     * @param status    单据状态过滤（可空）
     * @param closeMonth 月份（YYYY-MM），为空表示不限
     */
    public Page<ExpenseBillDTO> getBillPageForFinance(Long tenantId, Integer status, String closeMonth, Integer page, Integer size) {
        LambdaQueryWrapper<ExpenseBill> wrapper = new LambdaQueryWrapper<>();
        Long safeTenantId = TenantSecurity.resolveTenantId(tenantId);
        wrapper.eq(ExpenseBill::getTenantId, safeTenantId);
        if (status != null) {
            wrapper.eq(ExpenseBill::getStatus, status);
        }
        if (closeMonth != null && !closeMonth.isBlank()) {
            wrapper.eq(ExpenseBill::getCloseMonth, closeMonth);
        }
        wrapper.orderByDesc(ExpenseBill::getCreateTime);
        Page<ExpenseBill> pageResult = new Page<>(page, size);
        Page<ExpenseBill> raw = expenseBillMapper.selectPage(pageResult, wrapper);

        // 转 DTO 并批量补 empName / deptName
        Page<ExpenseBillDTO> dtoPage = new Page<>(raw.getCurrent(), raw.getSize(), raw.getTotal());
        List<ExpenseBillDTO> dtoList = new ArrayList<>();
        for (ExpenseBill bill : raw.getRecords()) {
            ExpenseBillDTO dto = new ExpenseBillDTO();
            org.springframework.beans.BeanUtils.copyProperties(bill, dto);
            if (bill.getEmpId() != null) {
                dto.setEmpName(employeeInfoMapper.getEmpNameById(bill.getEmpId()));
                dto.setDeptName(employeeInfoMapper.getDeptNameByEmpId(bill.getEmpId()));
            }
            dtoList.add(dto);
        }
        dtoPage.setRecords(dtoList);
        return dtoPage;
    }

    public ExpenseBillDTO getBillById(Long id) {
        ExpenseBill bill = expenseBillMapper.selectById(id);
        if (bill == null) {
            throw new BusinessException("报销单不存在");
        }
        // 租户+角色校验，防止跨租户/跨用户访问
        TenantSecurity.validateRecordAccess(bill.getTenantId(), bill.getEmpId());
        ExpenseBillDTO dto = new ExpenseBillDTO();
        BeanUtils.copyProperties(bill, dto);
        dto.setStatusName(getStatusName(bill.getStatus()));
        // 父类 BaseEntity.createTime Spring BeanUtils 不会复制，需手动赋值
        dto.setCreateTime(bill.getCreateTime());

        // 查询明细
        LambdaQueryWrapper<ExpenseItem> itemWrapper = new LambdaQueryWrapper<>();
        itemWrapper.eq(ExpenseItem::getBillId, id);
        List<ExpenseItem> items = expenseItemMapper.selectList(itemWrapper);
        List<ExpenseItemDTO> itemDTOs = items.stream().map(item -> {
            ExpenseItemDTO itemDTO = new ExpenseItemDTO();
            BeanUtils.copyProperties(item, itemDTO);
            itemDTO.setCostTypeName(getCostTypeName(item.getCostType()));
            if (item.getInvoiceId() != null) {
                InvoiceInfo invoice = invoiceInfoMapper.selectById(item.getInvoiceId());
                if (invoice != null) {
                    itemDTO.setInvoiceFileUrl(invoice.getFileUrl());
                }
            }
            return itemDTO;
        }).toList();
        dto.setItems(itemDTOs);

        return dto;
    }

    @Transactional
    public Long addBill(ExpenseBillDTO dto) {
        // 报销月份：优先用前端传入；为空时取当前月。范围限制：当月 + 前 6 个月
        String closeMonth = dto.getCloseMonth();
        if (closeMonth == null || closeMonth.isEmpty()) {
            closeMonth = LocalDate.now().toString().substring(0, 7);
        } else {
            validateCloseMonthRange(closeMonth);
        }
        checkMonthClosed(closeMonth);

        ExpenseBill bill = new ExpenseBill();
        BeanUtils.copyProperties(dto, bill);
        bill.setBillNo(Util.generateBillNo());
        bill.setStatus(BillStatusEnum.DRAFT.getCode());
        bill.setCloseMonth(closeMonth);
        bill.setTenantId(LoginUserContext.getTenantId());
        bill.setEmpId(LoginUserContext.getEmpId());
        bill.setDeptId(dto.getDeptId() != null ? dto.getDeptId() : 1L);
        expenseBillMapper.insert(bill);

        // 保存明细
        if (dto.getItems() != null && !dto.getItems().isEmpty()) {
            BigDecimal totalAmount = BigDecimal.ZERO;
            for (ExpenseItemDTO itemDTO : dto.getItems()) {
                ExpenseItem item = new ExpenseItem();
                BeanUtils.copyProperties(itemDTO, item);
                item.setBillId(bill.getId());
                item.setTenantId(bill.getTenantId());
                expenseItemMapper.insert(item);
                totalAmount = totalAmount.add(item.getAmount());
            }
            // 更新总金额
            bill.setTotalAmount(totalAmount);
            expenseBillMapper.updateById(bill);
        }

        // 关联发票到报销单
        linkInvoicesToBill(bill);

        return bill.getId();
    }

    @Transactional
    public void updateBill(ExpenseBillDTO dto) {
        ExpenseBill bill = expenseBillMapper.selectById(dto.getId());
        if (bill == null) {
            throw new BusinessException("报销单不存在");
        }
        if (!bill.getEmpId().equals(LoginUserContext.getEmpId())) {
            throw new BusinessException("只能修改自己的报销单");
        }
        if (bill.getStatus() != BillStatusEnum.DRAFT.getCode()
                && bill.getStatus() != BillStatusEnum.REJECTED.getCode()) {
            throw new BusinessException("只有待提交或已驳回状态可以修改");
        }
        // 关账检查：该报销单所属月份是否已关账
        checkMonthClosed(bill.getCloseMonth());
        BeanUtils.copyProperties(dto, bill);
        expenseBillMapper.updateById(bill);

        // 更新明细
        if (dto.getItems() != null) {
            // 删除旧的明细
            LambdaQueryWrapper<ExpenseItem> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(ExpenseItem::getBillId, dto.getId());
            expenseItemMapper.delete(wrapper);

            // 添加新的明细
            BigDecimal totalAmount = BigDecimal.ZERO;
            for (ExpenseItemDTO itemDTO : dto.getItems()) {
                ExpenseItem item = new ExpenseItem();
                BeanUtils.copyProperties(itemDTO, item);
                item.setBillId(bill.getId());
                item.setTenantId(bill.getTenantId());
                expenseItemMapper.insert(item);
                totalAmount = totalAmount.add(item.getAmount());
            }
            bill.setTotalAmount(totalAmount);
            expenseBillMapper.updateById(bill);
        }
    }

    public void deleteBill(Long id) {
        ExpenseBill bill = expenseBillMapper.selectById(id);
        if (bill == null) {
            throw new BusinessException("报销单不存在");
        }
        if (!bill.getEmpId().equals(LoginUserContext.getEmpId())) {
            throw new BusinessException("只能删除自己的报销单");
        }
        if (bill.getStatus() != BillStatusEnum.DRAFT.getCode()) {
            throw new BusinessException("只有待提交状态可以删除");
        }
        // 删除明细
        LambdaQueryWrapper<ExpenseItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ExpenseItem::getBillId, id);
        expenseItemMapper.delete(wrapper);
        expenseBillMapper.deleteById(id);
    }

    @Transactional
    public void submitBill(Long id) {
        ExpenseBill bill = expenseBillMapper.selectById(id);
        if (bill == null) {
            throw new BusinessException("报销单不存在");
        }
        // 仅提交人可以提交
        if (!bill.getEmpId().equals(LoginUserContext.getEmpId())) {
            throw new BusinessException(403, "非提交人无权提交此单据");
        }
        if (bill.getStatus() != BillStatusEnum.DRAFT.getCode()
                && bill.getStatus() != BillStatusEnum.REJECTED.getCode()) {
            throw new BusinessException("只有待提交或已驳回状态可以提交");
        }
        // 驳回单重新提交：清理该单历史审批记录（已结束的 REJECTED 记录），避免重复堆积
        if (bill.getStatus() == BillStatusEnum.REJECTED.getCode()) {
            LambdaQueryWrapper<AuditRecord> clearWrapper = new LambdaQueryWrapper<>();
            clearWrapper.eq(AuditRecord::getBillId, id);
            auditRecordMapper.delete(clearWrapper);
        }
        if (bill.getTotalAmount() == null || bill.getTotalAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("请先添加报销明细");
        }
        // 关账检查
        checkMonthClosed(bill.getCloseMonth());

        bill.setStatus(BillStatusEnum.LEVEL1_APPROVAL.getCode());
        expenseBillMapper.updateById(bill);

        // 创建审批记录（复用审批规则：小额免审 / 跳过部门审批 / 部门主管审批）
        // 与 addAndSubmitBill 保持一致，避免驳回单重新提交时绕过规则
        doCreateBillAuditRecord(bill);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long addAndSubmitBill(ExpenseBillDTO dto) {
        // 报销月份：优先用前端传入；为空时取当前月。范围限制：当月 + 前 6 个月
        String closeMonth = dto.getCloseMonth();
        if (closeMonth == null || closeMonth.isEmpty()) {
            closeMonth = LocalDate.now().toString().substring(0, 7);
        } else {
            validateCloseMonthRange(closeMonth);
        }
        checkMonthClosed(closeMonth);

        ExpenseBill bill = new ExpenseBill();
        BeanUtils.copyProperties(dto, bill);
        bill.setBillNo(Util.generateBillNo());
        bill.setStatus(BillStatusEnum.LEVEL1_APPROVAL.getCode());
        bill.setCloseMonth(closeMonth);
        bill.setTenantId(LoginUserContext.getTenantId());
        bill.setEmpId(LoginUserContext.getEmpId());
        bill.setDeptId(dto.getDeptId() != null ? dto.getDeptId() : 1L);
        expenseBillMapper.insert(bill);

        // 保存明细并计算总金额
        if (dto.getItems() != null && !dto.getItems().isEmpty()) {
            BigDecimal totalAmount = BigDecimal.ZERO;
            for (ExpenseItemDTO itemDTO : dto.getItems()) {
                ExpenseItem item = new ExpenseItem();
                BeanUtils.copyProperties(itemDTO, item);
                item.setBillId(bill.getId());
                item.setTenantId(bill.getTenantId());
                expenseItemMapper.insert(item);
                totalAmount = totalAmount.add(item.getAmount());
            }
            bill.setTotalAmount(totalAmount);
            expenseBillMapper.updateById(bill);
        } else {
            throw new BusinessException("请先添加报销明细");
        }

        // 关联发票到报销单
        linkInvoicesToBill(bill);

        // 创建审批记录（同一事务，任何异常都会回滚）
        doCreateBillAuditRecord(bill);

        return bill.getId();
    }

    private void doCreateBillAuditRecord(ExpenseBill bill) {
        Long managerId = null;
        String managerName = null;
        String deptName = null;
        try {
            String sql = "SELECT d.dept_name, m.id AS manager_id, m.emp_name AS manager_name " +
                    "FROM sys_department d " +
                    "LEFT JOIN sys_employee m ON m.tenant_id = d.tenant_id AND m.dept_id = d.id AND m.role_key = 'DEPT_MANAGER' AND m.status = 1 " +
                    "WHERE d.tenant_id = ? AND d.id = ? LIMIT 1";
            var rs = jdbcTemplate.queryForRowSet(sql, bill.getTenantId(), bill.getDeptId());
            if (rs.next()) {
                deptName = rs.getString("dept_name");
                managerId = rs.getObject("manager_id") != null ? rs.getLong("manager_id") : null;
                managerName = rs.getString("manager_name");
            }
        } catch (Exception e) {
            log.warn("查询部门主管或部门名称失败: deptId={}, error={}", bill.getDeptId(), e.getMessage());
        }

        // 查询关联出差申请的出差地点
        String travelAddr = null;
        if (bill.getTravelId() != null) {
            try {
                String addrSql = "SELECT travel_addr FROM travel_apply WHERE id = ? AND is_deleted = 0";
                var rs2 = jdbcTemplate.queryForRowSet(addrSql, bill.getTravelId());
                if (rs2.next()) {
                    travelAddr = rs2.getString("travel_addr");
                }
            } catch (Exception e) {
                log.warn("查询出差地点失败: travelId={}, error={}", bill.getTravelId(), e.getMessage());
            }
        }

        // 匹配企业管理员配置的审批规则
        AuditRuleDecision decision = matchAuditRule(bill.getTenantId(), bill.getTotalAmount());
        log.info("报销单[{}]金额={} 匹配规则: needDept={}, needFinance={}, freeThreshold={}",
                bill.getBillNo(), bill.getTotalAmount(),
                decision.needDept, decision.needFinance, decision.freeThreshold);

        // 1) 小额免审：单据直接进入待付款队列，跳过所有审批记录
        if (decision.freeThreshold != null
                && bill.getTotalAmount() != null
                && bill.getTotalAmount().compareTo(decision.freeThreshold) <= 0) {
            bill.setStatus(BillStatusEnum.PENDING_PAYMENT.getCode());
            expenseBillMapper.updateById(bill);
            log.info("报销单[{}]触发小额免审（金额 {} <= {}），直接进入待付款",
                    bill.getBillNo(), bill.getTotalAmount(), decision.freeThreshold);

            // 同步在财务付款台账 finance_payment 写入一条 PENDING 记录
            // 财务人员登录后可在付款页面看到这条免审单据并手动确认付款
            try {
                financePaymentClient.createPendingForFreeAudit(
                        bill.getId(),
                        bill.getTotalAmount().toPlainString(),
                        bill.getTenantId(),
                        bill.getEmpId());
                log.info("免审报销单[{}]已写入财务付款台账（PENDING）", bill.getBillNo());
            } catch (Exception e) {
                // 台账写入失败不影响主流程：员工端状态已置 PENDING_PAYMENT
                // 财务通过 expense_bill.status=PENDING_PAYMENT 仍可查询到这张单
                log.error("免审报销单[{}]写入财务台账失败，需财务手工补录", bill.getBillNo(), e);
            }
            return;
        }

        // 2) 不需要部门审批：单据直接进入财务审批状态
        if (!decision.needDept) {
            bill.setStatus(BillStatusEnum.LEVEL2_APPROVAL.getCode());
            expenseBillMapper.updateById(bill);
            // 仍要财务审批则预创建 level=2 记录
            if (decision.needFinance) {
                insertLevel2AuditRecord(bill, managerId, managerName, deptName, travelAddr);
            }
            log.info("报销单[{}]跳过部门审批，直接进入财务审批（needFinance={}）",
                    bill.getBillNo(), decision.needFinance);
            return;
        }

        // 3) 默认：创建部门主管审批记录
        LoginUserContext.LoginUser user = LoginUserContext.getUser();
        AuditRecord auditRecord = new AuditRecord();
        auditRecord.setBillId(bill.getId());
        auditRecord.setBizType(1);
        auditRecord.setTravelId(bill.getTravelId());
        auditRecord.setBillNo(bill.getBillNo());
        auditRecord.setEmpName(user != null ? user.getEmpName() : "");
        auditRecord.setDeptName(deptName);
        auditRecord.setTotalAmount(bill.getTotalAmount());
        auditRecord.setTravelAddr(travelAddr);
        auditRecord.setTenantId(bill.getTenantId());
        auditRecord.setDeptId(bill.getDeptId());
        auditRecord.setAuditLevel(1);
        auditRecord.setAuditEmpId(managerId);
        auditRecord.setAuditEmpName(managerName);
        auditRecordMapper.insert(auditRecord);
    }

    /**
     * 匹配审批规则结果
     */
    private static class AuditRuleDecision {
        boolean needDept = true;
        boolean needFinance = true;
        java.math.BigDecimal freeThreshold = null;
    }

    /**
     * 根据金额在 audit_rule 表中匹配一条启用的规则（biz_type=1 报销单）
     * 找不到时使用默认：必须部门 + 必须财务 + 不免审
     */
    private AuditRuleDecision matchAuditRule(Long tenantId, java.math.BigDecimal amount) {
        AuditRuleDecision d = new AuditRuleDecision();
        if (tenantId == null || amount == null) return d;
        try {
            String sql = "SELECT need_dept_audit, need_finance_audit, free_audit_threshold " +
                    "FROM audit_rule " +
                    "WHERE tenant_id = ? AND biz_type = 1 AND status = 1 AND is_deleted = 0 " +
                    "AND min_amount <= ? " +
                    "AND (max_amount IS NULL OR max_amount >= ?) " +
                    "ORDER BY min_amount ASC LIMIT 1";
            var rs = jdbcTemplate.queryForRowSet(sql, tenantId, amount, amount);
            if (rs.next()) {
                d.needDept = rs.getObject("need_dept_audit") != null && rs.getInt("need_dept_audit") == 1;
                d.needFinance = rs.getObject("need_finance_audit") != null && rs.getInt("need_finance_audit") == 1;
                d.freeThreshold = rs.getBigDecimal("free_audit_threshold");
            }
        } catch (Exception e) {
            log.warn("查询审批规则失败: tenantId={}, error={}", tenantId, e.getMessage());
        }
        return d;
    }

    /**
     * 预创建财务审批记录（level=2）。仅在跳过部门审批时调用。
     */
    private void insertLevel2AuditRecord(ExpenseBill bill, Long managerId, String managerName,
                                         String deptName, String travelAddr) {
        // 查找任一财务人员作为审批人
        Long financeEmpId = null;
        String financeEmpName = null;
        try {
            String sql = "SELECT id, emp_name FROM sys_employee " +
                    "WHERE tenant_id = ? AND role_key = 'FINANCE' AND status = 1 AND is_deleted = 0 " +
                    "ORDER BY id ASC LIMIT 1";
            var rs = jdbcTemplate.queryForRowSet(sql, bill.getTenantId());
            if (rs.next()) {
                financeEmpId = rs.getLong("id");
                financeEmpName = rs.getString("emp_name");
            }
        } catch (Exception e) {
            log.warn("查找财务人员失败: tenantId={}, error={}", bill.getTenantId(), e.getMessage());
        }
        LoginUserContext.LoginUser user = LoginUserContext.getUser();
        AuditRecord r = new AuditRecord();
        r.setBillId(bill.getId());
        r.setBizType(1);
        r.setTravelId(bill.getTravelId());
        r.setBillNo(bill.getBillNo());
        r.setEmpName(user != null ? user.getEmpName() : "");
        r.setDeptName(deptName);
        r.setTotalAmount(bill.getTotalAmount());
        r.setTravelAddr(travelAddr);
        r.setTenantId(bill.getTenantId());
        r.setDeptId(bill.getDeptId());
        r.setAuditLevel(2);
        r.setAuditEmpId(financeEmpId);
        r.setAuditEmpName(financeEmpName);
        auditRecordMapper.insert(r);
    }

    @Transactional
    public void withdrawBill(Long id) {
        ExpenseBill bill = expenseBillMapper.selectById(id);
        if (bill == null) {
            throw new BusinessException("报销单不存在");
        }
        // 仅提交人可以撤回
        if (!bill.getEmpId().equals(LoginUserContext.getEmpId())) {
            throw new BusinessException(403, "非提交人无权撤回此单据");
        }
        if (bill.getStatus() != BillStatusEnum.LEVEL1_APPROVAL.getCode()) {
            throw new BusinessException("只有审批中状态可以撤回");
        }
        // 关账检查
        checkMonthClosed(bill.getCloseMonth());
        bill.setStatus(BillStatusEnum.DRAFT.getCode());
        expenseBillMapper.updateById(bill);

        // 删除关联的待审批记录
        LambdaQueryWrapper<AuditRecord> auditWrapper = new LambdaQueryWrapper<>();
        auditWrapper.eq(AuditRecord::getBillId, id)
                     .isNull(AuditRecord::getAuditResult);
        auditRecordMapper.delete(auditWrapper);
    }

    @Transactional
    public void cancelBill(Long id) {
        ExpenseBill bill = expenseBillMapper.selectById(id);
        if (bill == null) {
            throw new BusinessException("报销单不存在");
        }
        // 仅提交人或财务可作废
        if (!bill.getEmpId().equals(LoginUserContext.getEmpId())
            && !"FINANCE".equals(LoginUserContext.getRoleKey())) {
            throw new BusinessException(403, "无权限作废此报销单");
        }
        // 关账检查
        checkMonthClosed(bill.getCloseMonth());
        bill.setStatus(BillStatusEnum.CANCELLED.getCode());
        expenseBillMapper.updateById(bill);

        // 删除关联的待审批记录
        LambdaQueryWrapper<AuditRecord> auditWrapper = new LambdaQueryWrapper<>();
        auditWrapper.eq(AuditRecord::getBillId, id)
                     .isNull(AuditRecord::getAuditResult);
        auditRecordMapper.delete(auditWrapper);
    }

    private String getStatusName(Integer status) {
        if (status == null) return "";
        for (BillStatusEnum e : BillStatusEnum.values()) {
            if (e.getCode() == status) {
                return e.getDesc();
            }
        }
        return "";
    }

    /**
     * 将本次报销关联的发票（invoiceId 在明细中）绑定到报销单
     */
    private void linkInvoicesToBill(ExpenseBill bill) {
        LambdaQueryWrapper<ExpenseItem> itemWrapper = new LambdaQueryWrapper<>();
        itemWrapper.eq(ExpenseItem::getBillId, bill.getId());
        List<ExpenseItem> items = expenseItemMapper.selectList(itemWrapper);
        for (ExpenseItem item : items) {
            if (item.getInvoiceId() != null) {
                InvoiceInfo invoice = invoiceInfoMapper.selectById(item.getInvoiceId());
                if (invoice != null && invoice.getBillId() == null) {
                    invoice.setBillId(bill.getId());
                    invoice.setEmpId(bill.getEmpId());
                    invoiceInfoMapper.updateById(invoice);
                }
            }
        }
    }

    private String getCostTypeName(Integer costType) {
        if (costType == null) return "";
        return switch (costType) {
            case 1 -> "交通费";
            case 2 -> "住宿费";
            case 3 -> "餐饮费";
            case 4 -> "出差补贴";
            case 5 -> "业务招待费";
            default -> "";
        };
    }
}
