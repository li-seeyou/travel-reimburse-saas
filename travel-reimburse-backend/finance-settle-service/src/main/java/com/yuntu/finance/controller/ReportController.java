package com.yuntu.finance.controller;

import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.finance.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 报表导出控制器（仅财务人员可访问）
 */
@RestController
@RequestMapping("/report")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/dept")
    public ResponseEntity<byte[]> exportDeptReport(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String month) {
        RoleGuard.requireFinance();
        byte[] data = reportService.exportDeptReport(tenantId, month);
        String filename = "部门费用报表_" + (month != null ? month : LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"))) + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + filename)
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(data);
    }

    @GetMapping("/invoice")
    public ResponseEntity<byte[]> exportInvoiceReport(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String month) {
        RoleGuard.requireFinance();
        byte[] data = reportService.exportInvoiceReport(tenantId, month);
        String filename = "发票台账_" + (month != null ? month : LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"))) + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + filename)
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(data);
    }

    @GetMapping("/employee")
    public ResponseEntity<byte[]> exportEmployeeReport(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String month) {
        RoleGuard.requireFinance();
        byte[] data = reportService.exportEmployeeReport(tenantId, month);
        String filename = "员工报销台账_" + (month != null ? month : "全部") + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + filename)
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(data);
    }
}
