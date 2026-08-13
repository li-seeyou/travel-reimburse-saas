package com.yuntu.audit.controller;

import com.yuntu.audit.dto.AuditRecordDTO;
import com.yuntu.audit.dto.AuditDTO;
import com.yuntu.audit.entity.AuditRecord;
import com.yuntu.audit.service.AuditRecordService;
import com.yuntu.common.result.PageResult;
import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditRecordService auditRecordService;

    @GetMapping("/pending")
    public PageResult<AuditRecord> getPendingAuditList(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Long auditEmpId,
            @RequestParam(required = false) Integer bizType,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        RoleGuard.requireAuditRole();
        Page<AuditRecord> pageResult = auditRecordService.getPendingAuditPage(tenantId, auditEmpId, bizType, page, size);
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @GetMapping("/audited")
    public PageResult<AuditRecord> getAuditedList(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Long auditEmpId,
            @RequestParam(required = false) Integer bizType,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        RoleGuard.requireAuditRole();
        Page<AuditRecord> pageResult = auditRecordService.getAuditedPage(tenantId, auditEmpId, bizType, page, size);
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @GetMapping("/records/{billId}")
    public Result<List<AuditRecordDTO>> getAuditRecords(@PathVariable Long billId) {
        RoleGuard.requireAuditRole();
        return Result.ok(auditRecordService.getRecordsByBillId(billId));
    }

    /**
     * 出差申请维度的审批流水（用于企业管理员"出差详情"页底部时间线）
     *
     * <p>对齐 getRecordsByBillId，但查询字段为 travel_id。ENTERPRISE_ADMIN
     * 可访问自己企业的全部出差审批流水。
     */
    @GetMapping("/records/travel/{travelId}")
    public Result<List<AuditRecordDTO>> getAuditRecordsByTravelId(@PathVariable Long travelId) {
        RoleGuard.requireAuditRole();
        return Result.ok(auditRecordService.getRecordsByTravelId(travelId));
    }

    /**
     * 报销单维度的"操作流水"（审批记录 + 付款记录合并），供企业管理员时间线使用
     *
     * <p>相比 /audit/records/{billId} 多合并了 finance_payment 表里 SUCCESS/FAILED 的付款节点，
     * 让"同意 → 同意 → 已付款 ¥xxx"这种真实业务路径在时间线上一次呈现。
     */
    @GetMapping("/records/bill/{billId}/with-payment")
    public Result<List<com.yuntu.audit.dto.OperationTimelineDTO>> getBillRecordsWithPayment(@PathVariable Long billId) {
        RoleGuard.requireEnterpriseAdmin();
        return Result.ok(auditRecordService.getBillRecordsWithPayment(billId));
    }

    /**
     * 出差申请维度的"操作流水"，仅含审批节点
     */
    @GetMapping("/records/travel/{travelId}/timeline")
    public Result<List<com.yuntu.audit.dto.OperationTimelineDTO>> getTravelTimeline(@PathVariable Long travelId) {
        RoleGuard.requireEnterpriseAdmin();
        return Result.ok(auditRecordService.getTravelTimeline(travelId));
    }

    @PostMapping
    public Result<Void> auditBill(@RequestBody AuditDTO dto) {
        RoleGuard.requireAuditRole();
        auditRecordService.auditBill(dto.getBillId(), dto.getResult(), dto.getComment());
        return Result.ok();
    }

    @PostMapping("/transfer")
    public Result<Void> transferAudit(@RequestBody AuditDTO dto) {
        RoleGuard.requireAuditRole();
        auditRecordService.transferAudit(dto.getBillId(), dto.getAuditEmpId());
        return Result.ok();
    }
}
