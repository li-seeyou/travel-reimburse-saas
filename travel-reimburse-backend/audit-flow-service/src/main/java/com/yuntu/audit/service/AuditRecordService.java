package com.yuntu.audit.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.audit.config.AuditDelayQueueConfig;
import com.yuntu.audit.dto.AuditRecordDTO;
import com.yuntu.audit.entity.AuditRecord;
import com.yuntu.audit.entity.AuditRule;
import com.yuntu.audit.entity.ExpenseBill;
import com.yuntu.audit.entity.TravelApply;
import com.yuntu.audit.mapper.AuditRecordMapper;
import com.yuntu.audit.mapper.ExpenseBillMapper;
import com.yuntu.audit.mapper.SysNotificationMapper;
import com.yuntu.audit.mapper.TravelApplyMapper;
import com.yuntu.audit.mq.AuditTimeoutMessage;
import com.yuntu.common.entity.SysNotification;
import com.yuntu.common.enums.BillStatusEnum;
import com.yuntu.common.enums.TravelStatusEnum;
import com.yuntu.common.exception.BusinessException;
import com.yuntu.common.result.Result;
import com.yuntu.common.security.TenantSecurity;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.common.utils.RedisUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditRecordService {

    private final AuditRecordMapper auditRecordMapper;
    private final TravelApplyMapper travelApplyMapper;
    private final ExpenseBillMapper expenseBillMapper;
    private final SysNotificationMapper sysNotificationMapper;
    private final AuditRuleService auditRuleService;
    private final com.yuntu.audit.feign.MonthClosingClient monthClosingClient;
    private final RedisUtil redisUtil;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private RabbitTemplate rabbitTemplate;

    /**
     * 关账拦截检查：调用财务服务的关账校验接口
     * <p>
     * 2026-08-17 业务侧确认：audit 侧统一传 APPROVE ，
     * 关账后允许继续审批/驳回，保证存量单不被关账逻辑卡死。
     */
    private void checkMonthClosed(String closeMonth) {
        if (closeMonth == null || closeMonth.isBlank()) {
            return;
        }
        try {
            Long tenantId = LoginUserContext.getTenantId();
            Result<Void> result = monthClosingClient.checkCanOperate(tenantId, closeMonth, "APPROVE");
            if (result == null || result.getCode() != 200) {
                String msg = result != null ? result.getMessage() : "未知错误";
                throw new BusinessException(msg);
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("调用关账校验接口失败: {}", e.getMessage());
        }
    }

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public Page<AuditRecord> getPendingAuditPage(Long tenantId, Long auditEmpId, Integer bizType, Integer page, Integer size) {
        LambdaQueryWrapper<AuditRecord> wrapper = new LambdaQueryWrapper<>();
        // TenantSecurity 防止 tenantId 参数注入
        Long safeTenantId = TenantSecurity.resolveTenantId(tenantId);
        wrapper.eq(AuditRecord::getTenantId, safeTenantId);
        if (bizType != null) {
            wrapper.eq(AuditRecord::getBizType, bizType);
        }
        // 按角色过滤审批级别和部门
        String roleKey = LoginUserContext.getRoleKey();
        log.info(">>> getPendingAuditPage DEBUG: roleKey={}, empId={}, safeTenantId={}, auditEmpId={}",
                roleKey, LoginUserContext.getEmpId(), safeTenantId, auditEmpId);
        if ("ENTERPRISE_ADMIN".equals(roleKey) || "PLATFORM_ADMIN".equals(roleKey)) {
            // 管理员：看全部，可选按指定审批人过滤
            if (auditEmpId != null) {
                wrapper.eq(AuditRecord::getAuditEmpId, auditEmpId);
            }
        } else if ("FINANCE".equals(roleKey)) {
            // 财务：只看二级审批（财务审批）
            wrapper.eq(AuditRecord::getAuditLevel, 2);
        } else if ("DEPT_MANAGER".equals(roleKey)) {
            // 部门主管：只看一级审批 + 本部门
            wrapper.eq(AuditRecord::getAuditLevel, 1);
            Long managerDeptId = LoginUserContext.getDeptId();
            if (managerDeptId != null) {
                wrapper.eq(AuditRecord::getDeptId, managerDeptId);
            }
        } else {
            // 普通员工：只看自己被指定的待审批记录
            wrapper.eq(AuditRecord::getAuditEmpId, LoginUserContext.getEmpId());
        }
        wrapper.isNull(AuditRecord::getAuditResult);
        wrapper.orderByDesc(AuditRecord::getCreateTime);

        Page<AuditRecord> pageResult = new Page<>(page, size);
        Page<AuditRecord> result = auditRecordMapper.selectPage(pageResult, wrapper);
        log.info(">>> getPendingAuditPage RESULT: total={}, records={}",
                result.getTotal(), result.getRecords().size());
        return result;
    }

    public Page<AuditRecord> getAuditedPage(Long tenantId, Long auditEmpId, Integer bizType, Integer page, Integer size) {
        LambdaQueryWrapper<AuditRecord> wrapper = new LambdaQueryWrapper<>();
        // TenantSecurity 防止 tenantId 参数注入
        Long safeTenantId = TenantSecurity.resolveTenantId(tenantId);
        wrapper.eq(AuditRecord::getTenantId, safeTenantId);
        if (bizType != null) {
            wrapper.eq(AuditRecord::getBizType, bizType);
        }
        String auditedRoleKey = LoginUserContext.getRoleKey();
        if (auditEmpId != null) {
            wrapper.eq(AuditRecord::getAuditEmpId, auditEmpId);
        } else if ("ENTERPRISE_ADMIN".equals(auditedRoleKey) || "PLATFORM_ADMIN".equals(auditedRoleKey)) {
            // 管理员：看全部
        } else if ("FINANCE".equals(auditedRoleKey)) {
            wrapper.eq(AuditRecord::getAuditLevel, 2);
        } else if ("DEPT_MANAGER".equals(auditedRoleKey)) {
            wrapper.eq(AuditRecord::getAuditLevel, 1);
            Long managerDeptId = LoginUserContext.getDeptId();
            if (managerDeptId != null) {
                wrapper.eq(AuditRecord::getDeptId, managerDeptId);
            }
        } else {
            wrapper.eq(AuditRecord::getAuditEmpId, LoginUserContext.getEmpId());
        }
        wrapper.isNotNull(AuditRecord::getAuditResult);
        wrapper.orderByDesc(AuditRecord::getCreateTime);

        Page<AuditRecord> pageResult = new Page<>(page, size);
        return auditRecordMapper.selectPage(pageResult, wrapper);
    }

    public List<AuditRecordDTO> getRecordsByBillId(Long billId) {
        // 先查出审批记录
        LambdaQueryWrapper<AuditRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AuditRecord::getBillId, billId);
        wrapper.orderByAsc(AuditRecord::getCreateTime);
        List<AuditRecord> records = auditRecordMapper.selectList(wrapper);
        if (records.isEmpty()) {
            return List.of();
        }
        // 租户隔离：按第一条记录的 tenantId 校验（报销单和出差单共用此表）
        AuditRecord first = records.get(0);
        TenantSecurity.validateRecordAccess(first.getTenantId());

        return records.stream().map(r -> {
            AuditRecordDTO dto = new AuditRecordDTO();
            BeanUtils.copyProperties(r, dto);
            dto.setAuditLevelName(getLevelName(r.getAuditLevel()));
            dto.setAuditResultName(r.getAuditResult() != null ? getResultName(r.getAuditResult()) : "");
            return dto;
        }).toList();
    }

    /**
     * 按 travelId 查询出差申请的审批流水（用于企业管理员出差详情时间线）
     *
     * <p>行为与 getRecordsByBillId 一致，仅查询字段不同。
     */
    public List<AuditRecordDTO> getRecordsByTravelId(Long travelId) {
        LambdaQueryWrapper<AuditRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AuditRecord::getTravelId, travelId);
        wrapper.orderByAsc(AuditRecord::getCreateTime);
        List<AuditRecord> records = auditRecordMapper.selectList(wrapper);
        if (records.isEmpty()) {
            return List.of();
        }
        AuditRecord first = records.get(0);
        TenantSecurity.validateRecordAccess(first.getTenantId());

        return records.stream().map(r -> {
            AuditRecordDTO dto = new AuditRecordDTO();
            BeanUtils.copyProperties(r, dto);
            dto.setAuditLevelName(getLevelName(r.getAuditLevel()));
            dto.setAuditResultName(r.getAuditResult() != null ? getResultName(r.getAuditResult()) : "");
            return dto;
        }).toList();
    }

    // ==================== 企业管理员：单据操作时间线（含付款合并）====================

    /**
     * 报销单维度的操作时间线：合并 audit_record 审批节点 + finance_payment 付款节点
     *
     * <p>节点类型与 act 取值：
     * <ul>
     *   <li>SUBMIT — 提交（audit_record.create_time 即提交时间）</li>
     *   <li>AGREE — 同意（audit_result=1）</li>
     *   <li>REJECT — 驳回（audit_result=2）</li>
     *   <li>PAY — 付款（来自 finance_payment，且 pay_status=1 视为成功）</li>
     * </ul>
     *
     * <p>按发生时间升序返回（最早的在前面）。未发生过的节点不出现。
     */
    public List<com.yuntu.audit.dto.OperationTimelineDTO> getBillRecordsWithPayment(Long billId) {
        // 1. 查询审批记录
        LambdaQueryWrapper<AuditRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AuditRecord::getBillId, billId);
        wrapper.orderByAsc(AuditRecord::getCreateTime);
        List<AuditRecord> auditRecords = auditRecordMapper.selectList(wrapper);
        if (auditRecords.isEmpty()) {
            return List.of();
        }
        AuditRecord first = auditRecords.get(0);
        TenantSecurity.validateRecordAccess(first.getTenantId());
        Long tenantId = first.getTenantId();

        List<com.yuntu.audit.dto.OperationTimelineDTO> nodes = new java.util.ArrayList<>();

        // 2. 把审批节点映射为时间线 DTO
        for (AuditRecord r : auditRecords) {
            com.yuntu.audit.dto.OperationTimelineDTO node = new com.yuntu.audit.dto.OperationTimelineDTO();
            node.setNodeId("A" + r.getId());
            node.setSource("A");

            String roleName = getLevelName(r.getAuditLevel());

            if (r.getAuditResult() == null) {
                // 待审批 / 已提交：节点 = SUBMIT（提交时间就是 audit_record 的创建时间）
                node.setAct("SUBMIT");
                node.setActName("已提交");
                node.setOperatorName(r.getEmpName() != null ? r.getEmpName() : "申请人");
                node.setOperatorRole("EMPLOYEE");
                node.setOperatorRoleName("申请人");
                node.setOccurTime(r.getCreateTime());
            } else if (r.getAuditResult() == 1) {
                node.setAct("AGREE");
                node.setActName("已同意");
                node.setOperatorName(r.getAuditEmpName() != null ? r.getAuditEmpName() : roleName);
                node.setOperatorRole(auditLevelToRoleKey(r.getAuditLevel()));
                node.setOperatorRoleName(roleName);
                node.setOccurTime(r.getAuditTime() != null ? r.getAuditTime() : r.getCreateTime());
            } else if (r.getAuditResult() == 2) {
                node.setAct("REJECT");
                node.setActName("已驳回");
                node.setOperatorName(r.getAuditEmpName() != null ? r.getAuditEmpName() : roleName);
                node.setOperatorRole(auditLevelToRoleKey(r.getAuditLevel()));
                node.setOperatorRoleName(roleName);
                node.setOccurTime(r.getAuditTime() != null ? r.getAuditTime() : r.getCreateTime());
            }
            node.setComment(r.getAuditOpinion());
            nodes.add(node);
        }

        // 3. 查询付款节点（finance_payment）
        try {
            var rs = jdbcTemplate.queryForRowSet(
                    "SELECT fp.id, fp.payment_no, fp.pay_amount, fp.pay_status, fp.pay_time, " +
                            "       fp.finance_emp_id, fp.card_id, fp.fail_reason, fp.callback_time, " +
                            "       fe.emp_name AS finance_name, " +
                            "       c.bank_name, c.card_no, c.account_name " +
                            "FROM finance_payment fp " +
                            "LEFT JOIN sys_employee fe ON fe.id = fp.finance_emp_id AND fe.is_deleted = 0 " +
                            "LEFT JOIN finance_company_bank_card c ON c.id = fp.card_id " +
                            "WHERE fp.bill_id = ? AND fp.tenant_id = ? AND fp.is_deleted = 0 " +
                            "ORDER BY fp.pay_time ASC, fp.id ASC",
                    billId, tenantId);
            while (rs.next()) {
                com.yuntu.audit.dto.OperationTimelineDTO node = new com.yuntu.audit.dto.OperationTimelineDTO();
                long fpId = rs.getLong("id");
                node.setNodeId("P" + fpId);
                node.setSource("P");
                node.setAct("PAY");
                int payStatus = rs.getInt("pay_status");
                java.math.BigDecimal payAmount = rs.getBigDecimal("pay_amount");
                boolean success = payStatus == 1;
                node.setActName(success ? "已付款" : (payStatus == 2 ? "付款失败" : (payStatus == 3 ? "付款处理中" : "待付款")));
                node.setAmount(payAmount);

                String financeName = rs.getString("finance_name");
                node.setOperatorName(financeName != null ? financeName : "财务");
                node.setOperatorRole("FINANCE");
                node.setOperatorRoleName("财务");

                java.sql.Timestamp payTimeTs = rs.getTimestamp("pay_time");
                java.sql.Timestamp callbackTs = rs.getTimestamp("callback_time");
                if (payTimeTs != null) {
                    node.setOccurTime(payTimeTs.toLocalDateTime());
                } else if (callbackTs != null) {
                    node.setOccurTime(callbackTs.toLocalDateTime());
                } else {
                    node.setOccurTime(LocalDateTime.now());
                }

                String bankName = rs.getString("bank_name");
                String cardNo = rs.getString("card_no");
                if (bankName != null && cardNo != null) {
                    String suffix = cardNo.length() >= 4 ? cardNo.substring(cardNo.length() - 4) : cardNo;
                    node.setChannel(bankName + " 尾号" + suffix);
                }
                node.setPayStatus(payStatusToName(payStatus));

                String comment = rs.getString("fail_reason");
                String paymentNo = rs.getString("payment_no");
                StringBuilder sb = new StringBuilder();
                if (paymentNo != null) sb.append("付款单号 ").append(paymentNo);
                if (comment != null && !comment.isBlank()) {
                    if (sb.length() > 0) sb.append(" · ");
                    sb.append("失败原因：").append(comment);
                }
                node.setComment(sb.length() > 0 ? sb.toString() : null);

                nodes.add(node);
            }
        } catch (Exception e) {
            log.warn("查询付款节点失败: billId={}, error={}", billId, e.getMessage());
        }

        // 4. 按发生时间升序
        nodes.sort((a, b) -> {
            LocalDateTime ta = a.getOccurTime();
            LocalDateTime tb = b.getOccurTime();
            if (ta == null && tb == null) return 0;
            if (ta == null) return 1;
            if (tb == null) return -1;
            return ta.compareTo(tb);
        });
        return nodes;
    }

    /**
     * 出差申请维度的操作时间线（仅审批节点，不含付款）
     */
    public List<com.yuntu.audit.dto.OperationTimelineDTO> getTravelTimeline(Long travelId) {
        LambdaQueryWrapper<AuditRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AuditRecord::getTravelId, travelId);
        wrapper.orderByAsc(AuditRecord::getCreateTime);
        List<AuditRecord> auditRecords = auditRecordMapper.selectList(wrapper);
        if (auditRecords.isEmpty()) {
            return List.of();
        }
        TenantSecurity.validateRecordAccess(auditRecords.get(0).getTenantId());

        List<com.yuntu.audit.dto.OperationTimelineDTO> nodes = new java.util.ArrayList<>();
        for (AuditRecord r : auditRecords) {
            com.yuntu.audit.dto.OperationTimelineDTO node = new com.yuntu.audit.dto.OperationTimelineDTO();
            node.setNodeId("A" + r.getId());
            node.setSource("A");
            String roleName = getLevelName(r.getAuditLevel());

            if (r.getAuditResult() == null) {
                node.setAct("SUBMIT");
                node.setActName("已提交");
                node.setOperatorName(r.getEmpName() != null ? r.getEmpName() : "申请人");
                node.setOperatorRole("EMPLOYEE");
                node.setOperatorRoleName("申请人");
                node.setOccurTime(r.getCreateTime());
            } else if (r.getAuditResult() == 1) {
                node.setAct("AGREE");
                node.setActName("已同意");
                node.setOperatorName(r.getAuditEmpName() != null ? r.getAuditEmpName() : roleName);
                node.setOperatorRole(auditLevelToRoleKey(r.getAuditLevel()));
                node.setOperatorRoleName(roleName);
                node.setOccurTime(r.getAuditTime() != null ? r.getAuditTime() : r.getCreateTime());
            } else if (r.getAuditResult() == 2) {
                node.setAct("REJECT");
                node.setActName("已驳回");
                node.setOperatorName(r.getAuditEmpName() != null ? r.getAuditEmpName() : roleName);
                node.setOperatorRole(auditLevelToRoleKey(r.getAuditLevel()));
                node.setOperatorRoleName(roleName);
                node.setOccurTime(r.getAuditTime() != null ? r.getAuditTime() : r.getCreateTime());
            }
            node.setComment(r.getAuditOpinion());
            nodes.add(node);
        }
        nodes.sort((a, b) -> {
            LocalDateTime ta = a.getOccurTime();
            LocalDateTime tb = b.getOccurTime();
            if (ta == null && tb == null) return 0;
            if (ta == null) return 1;
            if (tb == null) return -1;
            return ta.compareTo(tb);
        });
        return nodes;
    }

    private static String auditLevelToRoleKey(Integer level) {
        if (level == null) return "EMPLOYEE";
        return switch (level) {
            case 1 -> "DEPT_MANAGER";
            case 2 -> "FINANCE";
            case 3 -> "ENTERPRISE_ADMIN";
            default -> "EMPLOYEE";
        };
    }

    private static String payStatusToName(int status) {
        return switch (status) {
            case 0 -> "PENDING";
            case 1 -> "SUCCESS";
            case 2 -> "FAILED";
            case 3 -> "PROCESSING";
            default -> "UNKNOWN";
        };
    }

    @Transactional
    public void auditBill(Long auditRecordId, Integer result, String opinion) {
        // 查找待审批记录
        AuditRecord auditRecord = auditRecordMapper.selectById(auditRecordId);
        if (auditRecord == null) {
            throw new BusinessException("审批记录不存在");
        }
        if (auditRecord.getAuditResult() != null) {
            throw new BusinessException("该记录已审批，不可重复操作");
        }
        // 审批人身份校验：auditEmpId 为 null 时（第一阶段暂未设），允许财务/管理员强批
        Long currentEmpId = LoginUserContext.getEmpId();
        String roleKey = LoginUserContext.getRoleKey();
        boolean isAdminOrFinance = "FINANCE".equals(roleKey) || "ENTERPRISE_ADMIN".equals(roleKey) || "PLATFORM_ADMIN".equals(roleKey);
        if (auditRecord.getAuditEmpId() != null
                && !isAdminOrFinance
                && !auditRecord.getAuditEmpId().equals(currentEmpId)) {
            throw new BusinessException(403, "非指定审批人，无权操作");
        }

        // 关账检查：报销单审批操作前校验目标月份是否已关账
        if (auditRecord.getBizType() != null && auditRecord.getBizType() == 1 && auditRecord.getBillId() != null) {
            ExpenseBill bill = expenseBillMapper.selectById(auditRecord.getBillId());
            if (bill != null) {
                checkMonthClosed(bill.getCloseMonth());
            }
        }

        // 更新审批记录
        auditRecord.setAuditResult(result);
        auditRecord.setAuditOpinion(opinion);
        auditRecord.setAuditTime(LocalDateTime.now());
        auditRecord.setAuditEmpId(LoginUserContext.getEmpId() != null ? LoginUserContext.getEmpId() : 1L);
        auditRecord.setAuditEmpName(LoginUserContext.getUser() != null ? LoginUserContext.getUser().getEmpName() : "审批人");
        auditRecordMapper.updateById(auditRecord);

        // 根据审批结果和业务类型更新业务单据状态
        Integer bizType = auditRecord.getBizType();
        if (bizType == null) {
            return; // 兼容旧数据，不更新业务状态
        }

        Integer targetStatus;
        boolean createNextLevel = false;
        Long nextFinanceEmpId = null;
        if (result == 1) {
            Integer currentLevel = auditRecord.getAuditLevel();
            if (currentLevel != null && currentLevel == 1) {
                // 一级审批通过 → 是否创建二级审批记录，取决于管理员配置的规则
                // 报销单：按金额匹配规则，可能只需要部门审批而无需财务
                // 出差申请：固定走部门主管（level=1），通过后即终态，不需要再创建 level=2
                boolean needFinanceNext = true;
                if (bizType == 1) {
                    AuditRule rule = auditRuleService.matchRule(auditRecord.getTenantId(), bizType, auditRecord.getTotalAmount());
                    needFinanceNext = rule == null || rule.getNeedFinanceAudit() == null || rule.getNeedFinanceAudit() == 1;
                } else {
                    // 出差申请固定不需要再走 level=2
                    needFinanceNext = false;
                }
                if (needFinanceNext) {
                    targetStatus = TravelStatusEnum.APPROVAL.getCode(); // 保持审批中
                    createNextLevel = true;
                } else {
                    targetStatus = TravelStatusEnum.APPROVED.getCode();
                }
            } else {
                targetStatus = TravelStatusEnum.APPROVED.getCode();
            }
        } else {
            targetStatus = TravelStatusEnum.REJECTED.getCode();
        }

        if (bizType == 1 && auditRecord.getBillId() != null) {
            ExpenseBill bill = expenseBillMapper.selectById(auditRecord.getBillId());
            if (bill != null) {
                // 报销单用 BillStatusEnum（0-6），映射 TravelStatusEnum 值
                if (targetStatus == TravelStatusEnum.APPROVED.getCode()) {
                    bill.setStatus(BillStatusEnum.PENDING_PAYMENT.getCode());
                } else if (targetStatus == TravelStatusEnum.REJECTED.getCode()) {
                    bill.setStatus(BillStatusEnum.REJECTED.getCode());
                } else {
                    bill.setStatus(BillStatusEnum.LEVEL2_APPROVAL.getCode());
                }
                expenseBillMapper.updateById(bill);
                // 最终审批通过后：更新预算 + 创建付款记录
                if (result == 1 && !createNextLevel) {
                    updateDeptBudget(bill.getTenantId(), bill.getDeptId(), bill.getCloseMonth(), bill.getTotalAmount());
                    createFinancePayment(bill);
                }
            }
        } else if (bizType == 2 && auditRecord.getTravelId() != null) {
            TravelApply travel = travelApplyMapper.selectById(auditRecord.getTravelId());
            if (travel != null) {
                travel.setStatus(targetStatus);
                travelApplyMapper.updateById(travel);
            }
        }

        // 一级审批通过 → 创建二级审批记录（财务）
        // 先校验报销单当前状态仍是 LEVEL2_APPROVAL，避免重复创建孤儿审批记录
        if (createNextLevel && bizType != null && bizType == 1 && auditRecord.getBillId() != null) {
            ExpenseBill currentBill = expenseBillMapper.selectById(auditRecord.getBillId());
            if (currentBill == null
                    || BillStatusEnum.LEVEL2_APPROVAL.getCode() != currentBill.getStatus()) {
                log.warn("跳过创建二级审批记录：报销单状态非 LEVEL2_APPROVAL，billId={}, status={}",
                        auditRecord.getBillId(), currentBill == null ? null : currentBill.getStatus());
                return;
            }
        }
        if (createNextLevel) {
            Long financeEmpId = null;
            String financeEmpName = null;
            try {
                String sql = "SELECT id, emp_name FROM sys_employee " +
                        "WHERE tenant_id = ? AND role_key = 'FINANCE' AND status = 1 AND is_deleted = 0 LIMIT 1";
                var rs = jdbcTemplate.queryForRowSet(sql, auditRecord.getTenantId());
                if (rs.next()) {
                    financeEmpId = rs.getLong("id");
                    financeEmpName = rs.getString("emp_name");
                }
            } catch (Exception e) {
                log.warn("查找财务人员失败: {}", e.getMessage());
            }
            nextFinanceEmpId = financeEmpId;
            AuditRecord nextRecord = new AuditRecord();
            BeanUtils.copyProperties(auditRecord, nextRecord);
            nextRecord.setId(null);
            nextRecord.setAuditLevel(2);
            nextRecord.setAuditResult(null);
            nextRecord.setAuditOpinion(null);
            nextRecord.setAuditTime(null);
            nextRecord.setAuditEmpId(financeEmpId);
            nextRecord.setAuditEmpName(financeEmpName);
            nextRecord.setCreateTime(null);
            nextRecord.setUpdateTime(null);
            auditRecordMapper.insert(nextRecord);
            // 计算 bizNo 给 24h 超时提醒使用
            String bizNo = auditRecord.getBizType() != null && auditRecord.getBizType() == 1
                    ? expenseBillNo(auditRecord.getBillId())
                    : travelApplyNo(auditRecord.getTravelId());
            log.info("创建二级审批记录: billId={}, financeEmpId={}", auditRecord.getBillId(), financeEmpId);

            // 通知财务有新的二级审批任务
            // 2026-08-17 业务侧反馈：财务首页"财务待办"卡片已经实时展示待审批单据数量 + 待审批列表，
            // 再发"您有新的XX待财务审批"系统通知属于重复提醒，徒增通知噪音。
            // 因此这里跳过 sendNotification，仅依赖前端待办卡片驱动财务处理。
            // 24h 审批超时延迟提醒仍需保留（sendAuditTimeoutMessage 走 RabbitMQ 延迟队列，
            // 处理的是"长时间无人审批"的兜底场景，不是实时通知）。

            // P1-1：发送 24h 审批超时提醒延迟消息
            // 消息进入 audit.timeout.delay.queue 等待 24h，超时后转死信到 handle.queue
            // AuditTimeoutConsumer 校验 audit_result IS NULL 才发提醒（已审批则静默丢弃）
            sendAuditTimeoutMessage(nextRecord, bizNo);
        }

        // 通知申请人审批结果
        // isFinal=true 表示不会再有下一级审批（无论是一级终审还是二级终审），此时才发通知
        sendAuditResultNotification(auditRecord, result, opinion, !createNextLevel);

        // 审批改变了待办/统计口径，立即失效相关人员的首页缓存，
        // 否则各角色 dashboard 有最长 2 分钟的 Redis 缓存，会出现"审批完待办还挂着"的现象
        evictDashboardCache(auditRecord, nextFinanceEmpId);
    }

    private void evictDashboardCache(AuditRecord auditRecord, Long nextFinanceEmpId) {
        try {
            Long tenantId = auditRecord.getTenantId();
            Long approverId = auditRecord.getAuditEmpId();
            Long applicantId = queryApplicantId(auditRecord);
            Set<String> keys = new HashSet<>();
            if (applicantId != null) {
                keys.add("dashboard:employee:" + tenantId + ":" + applicantId);
            }
            if (approverId != null) {
                // 审批人可能是部门主管或财务，两个角色的 key 一并失效
                keys.add("dashboard:deptMgr:" + tenantId + ":" + approverId);
                keys.add("dashboard:finance:" + tenantId + ":" + approverId);
            }
            if (nextFinanceEmpId != null && !nextFinanceEmpId.equals(approverId)) {
                keys.add("dashboard:finance:" + tenantId + ":" + nextFinanceEmpId);
            }
            keys.add("dashboard:entAdmin:" + tenantId);
            keys.add("dashboard:platAdmin");
            redisUtil.delete(keys);
            log.info("审批后失效首页缓存: {}", keys);
        } catch (Exception e) {
            log.warn("失效首页缓存失败(不影响审批结果): {}", e.getMessage());
        }
    }

    private void sendAuditResultNotification(AuditRecord auditRecord, Integer result, String opinion, boolean isFinal) {
        try {
            Long applicantId = queryApplicantId(auditRecord);
            auditRecord.setEmpId(applicantId);
            if (applicantId == null) return;

            // 业务侧 2026-08-17 反馈：员工不想每级都收到通知，只在最终通过（status 变为 PENDING_PAYMENT）
            // 或驳回（终态）时才推送。中间的中间状态（如一级通过、进入二级审批）一律静默。
            // isFinal 语义：当前这次审批之后，是否还有下一级。createNextLevel=true → 还有下一级 → 不推员工。
            if (result == 1 && !isFinal) {
                log.info("报销单/出差 审批结果通知：非终态跳过员工推送，bizType={}, bizId={}, level={}",
                        auditRecord.getBizType(), auditRecord.getBillId(), auditRecord.getAuditLevel());
                return;
            }

            String bizTypeName = auditRecord.getBizType() != null && auditRecord.getBizType() == 1 ? "报销单" : "出差申请";
            String bizNo = auditRecord.getBizType() != null && auditRecord.getBizType() == 1
                    ? expenseBillNo(auditRecord.getBillId())
                    : travelApplyNo(auditRecord.getTravelId());
            String auditorName = auditRecord.getAuditEmpName() != null ? auditRecord.getAuditEmpName() : "审批人";
            String auditTimeStr = auditRecord.getAuditTime() != null ? auditRecord.getAuditTime().format(TIME_FORMATTER) : LocalDateTime.now().format(TIME_FORMATTER);
            BigDecimal amount = auditRecord.getTotalAmount() != null ? auditRecord.getTotalAmount() : BigDecimal.ZERO;
            String opinionText = opinion == null || opinion.isEmpty() ? "（无）" : opinion;

            if (result == 1) {
                String title;
                String content;
                if (auditRecord.getBizType() != null && auditRecord.getBizType() == 2) {
                    // 出差申请
                    title = String.format("您的出差申请【%s】已审批通过", bizNo);
                    content = String.format("您好，您提交的出差申请【%s】已审批通过，审批人：%s，审批时间：%s，审批意见：%s。",
                            bizNo, auditorName, auditTimeStr, opinionText);
                } else {
                    // 报销单（此时为二级终审通过）
                    title = String.format("您的报销单【%s】已审批通过", bizNo);
                    content = String.format("您好，您提交的报销单【%s】（金额：%.2f 元）已审批通过，审批人：%s，审批时间：%s，审批意见：%s，请等待财务付款。",
                            bizNo, amount, auditorName, auditTimeStr, opinionText);
                }
                sendNotification(auditRecord.getTenantId(), applicantId,
                        SysNotification.TYPE_NOTIFY, title, content,
                        auditRecord.getBizType(), auditRecord.getBillId());
            } else {
                String title = String.format("您的%s【%s】已被驳回", bizTypeName, bizNo);
                String content = String.format("您好，您提交的%s【%s】（金额：%.2f 元）已被驳回，审批人：%s，审批时间：%s，驳回原因：%s，请根据驳回原因调整后重新提交。",
                        bizTypeName, bizNo, amount, auditorName, auditTimeStr, opinionText);
                sendNotification(auditRecord.getTenantId(), applicantId,
                        SysNotification.TYPE_REMIND, title, content,
                        auditRecord.getBizType(), auditRecord.getBillId());
            }
        } catch (Exception e) {
            log.warn("发送审批结果通知失败: {}", e.getMessage());
        }
    }

    private void sendNotification(Long tenantId, Long targetEmpId, String type, String title,
                                  String content, Integer bizType, Long bizId) {
        if (tenantId == null || targetEmpId == null) return;
        SysNotification notification = new SysNotification();
        notification.setTenantId(tenantId);
        notification.setTargetEmpId(targetEmpId);
        notification.setType(type);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setBizType(bizType != null && bizType == 1
                ? SysNotification.BIZ_TYPE_EXPENSE
                : SysNotification.BIZ_TYPE_TRAVEL);
        notification.setBizId(bizId);
        notification.setIsRead(0);
        try {
            sysNotificationMapper.insert(notification);
            log.info("通知已发送: type={}, targetEmpId={}, title={}", type, targetEmpId, title);
        } catch (Exception e) {
            log.error("发送通知失败: targetEmpId={}, error={}", targetEmpId, e.getMessage());
        }
    }

    /**
     * P1-1：发送审批超时提醒延迟消息（TTL 24h + DLX）
     *
     * <p>消息流向：
     * <pre>
     *   audit.timeout.delay.exchange → audit.timeout.delay.queue (TTL 24h)
     *      → 死信转发 → audit.timeout.handle.exchange
     *      → audit.timeout.handle.queue → AuditTimeoutConsumer
     * </pre>
     *
     * <p>幂等保证：消费者校验 audit_record.audit_result，已审批则静默丢弃。
     * <p>发送失败不影响主流程（事务已提交），仅 log warn。
     */
    private void sendAuditTimeoutMessage(AuditRecord nextRecord, String billNo) {
        try {
            AuditTimeoutMessage message = AuditTimeoutMessage.builder()
                    .auditRecordId(nextRecord.getId())
                    .tenantId(nextRecord.getTenantId())
                    .auditEmpId(nextRecord.getAuditEmpId())
                    .billNo(billNo)
                    .bizType(nextRecord.getBizType())
                    .submitTime(LocalDateTime.now())
                    .build();
            rabbitTemplate.convertAndSend(
                    AuditDelayQueueConfig.AUDIT_TIMEOUT_DELAY_EXCHANGE,
                    AuditDelayQueueConfig.AUDIT_TIMEOUT_DELAY_ROUTING_KEY,
                    message);
            log.info("[审批超时] 已发送延迟消息 | auditRecordId={} | billNo={}",
                    nextRecord.getId(), billNo);
        } catch (Exception e) {
            log.warn("[审批超时] 发送延迟消息失败 | auditRecordId={} | error={}",
                    nextRecord.getId(), e.getMessage());
        }
    }

    private String expenseBillNo(Long billId) {
        if (billId == null) return "未知";
        try {
            String sql = "SELECT bill_no FROM expense_bill WHERE id = ?";
            var rs = jdbcTemplate.queryForRowSet(sql, billId);
            if (rs.next()) {
                String no = rs.getString("bill_no");
                return no != null ? no : "BX" + billId;
            }
        } catch (Exception e) {
            log.warn("查询报销单编号失败: billId={}", billId);
        }
        return "BX" + billId;
    }

    private String travelApplyNo(Long travelId) {
        if (travelId == null) return "未知";
        try {
            String sql = "SELECT apply_no FROM travel_apply WHERE id = ?";
            var rs = jdbcTemplate.queryForRowSet(sql, travelId);
            if (rs.next()) {
                String no = rs.getString("apply_no");
                return no != null ? no : "TR" + travelId;
            }
        } catch (Exception e) {
            log.warn("查询出差申请编号失败: travelId={}", travelId);
        }
        return "TR" + travelId;
    }

    /**
     * 查询申请人ID（根据 bizType 从不同业务表中查 emp_id）
     */
    private Long queryApplicantId(AuditRecord auditRecord) {
        if (auditRecord.getBizType() == null) return null;
        try {
            String sql;
            if (auditRecord.getBizType() == 1 && auditRecord.getBillId() != null) {
                sql = "SELECT emp_id FROM expense_bill WHERE id = ?";
                var rs = jdbcTemplate.queryForRowSet(sql, auditRecord.getBillId());
                if (rs.next()) {
                    long empId = rs.getLong("emp_id");
                    return rs.wasNull() ? null : empId;
                }
            } else if (auditRecord.getBizType() == 2 && auditRecord.getTravelId() != null) {
                sql = "SELECT emp_id FROM travel_apply WHERE id = ?";
                var rs = jdbcTemplate.queryForRowSet(sql, auditRecord.getTravelId());
                if (rs.next()) {
                    long empId = rs.getLong("emp_id");
                    return rs.wasNull() ? null : empId;
                }
            }
        } catch (Exception e) {
            log.warn("查询申请人ID失败: {}", e.getMessage());
        }
        return null;
    }

    private void updateDeptBudget(Long tenantId, Long deptId, String closeMonth, BigDecimal amount) {
        if (deptId == null || closeMonth == null || amount == null) return;
        try {
            int rows = jdbcTemplate.update(
                    "UPDATE dept_budget SET used_amount = used_amount + ?, " +
                    "surplus_amount = total_amount - (used_amount + ?), update_time = NOW() " +
                    "WHERE tenant_id = ? AND dept_id = ? AND budget_month = ? AND is_deleted = 0",
                    amount, amount, tenantId, deptId, closeMonth);
            log.info("更新部门预算: deptId={}, month={}, amount={}, rows={}", deptId, closeMonth, amount, rows);
        } catch (Exception e) {
            log.warn("更新部门预算失败: deptId={}, month={}, error={}", deptId, closeMonth, e.getMessage());
        }
    }

    private void createFinancePayment(ExpenseBill bill) {
        if (bill.getTotalAmount() == null) return;
        try {
            String payNo = "PAY" + System.currentTimeMillis();
            jdbcTemplate.update(
                    "INSERT INTO finance_payment (tenant_id, bill_id, payment_no, pay_amount, pay_status, finance_emp_id, create_time, is_deleted) " +
                    "VALUES (?, ?, ?, ?, 0, ?, NOW(), 0)",
                    bill.getTenantId(), bill.getId(), payNo, bill.getTotalAmount(),
                    LoginUserContext.getEmpId() != null ? LoginUserContext.getEmpId() : 1L);
            log.info("创建付款记录: billId={}, amount={}, payNo={}", bill.getId(), bill.getTotalAmount(), payNo);
        } catch (Exception e) {
            log.warn("创建付款记录失败: billId={}, error={}", bill.getId(), e.getMessage());
        }
    }

    public void transferAudit(Long billId, Long toUserId) {
        // 第一阶段暂不实现转交功能
    }

    private String getLevelName(Integer level) {
        if (level == null) return "";
        return switch (level) {
            case 1 -> "部门主管";
            case 2 -> "财务";
            case 3 -> "总经理";
            default -> "";
        };
    }

    private String getResultName(Integer result) {
        if (result == null) return "";
        return switch (result) {
            case 1 -> "同意";
            case 2 -> "驳回";
            default -> "";
        };
    }
}
