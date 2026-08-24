package com.yuntu.expense.controller;

import com.yuntu.common.result.PageResult;
import com.yuntu.common.result.Result;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.expense.dto.InvoiceDTO;
import com.yuntu.expense.entity.InvoiceInfo;
import com.yuntu.expense.service.InvoiceService;
import com.yuntu.expense.service.FileStorageService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.common.security.RoleGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 发票管理控制器
 */
@Slf4j
@RestController
@RequestMapping("/invoice")
@RequiredArgsConstructor
public class InvoiceController {

    private final InvoiceService invoiceService;
    private final FileStorageService fileStorageService;

    @Value("${spring.file.upload-dir:/tmp/travel-reimburse/uploads}")
    private String uploadDir;

    @GetMapping("/list")
    public PageResult<InvoiceInfo> getInvoiceList(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Long billId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        RoleGuard.requireBusinessOrAdmin();
        Long effectiveTenantId = (tenantId != null && tenantId > 0) ? tenantId : LoginUserContext.getTenantId();
        log.info("查询发票列表: contextTenantId={}, contextEmpId={}, billId={}",
                LoginUserContext.getTenantId(), LoginUserContext.getEmpId(), billId);
        Page<InvoiceInfo> pageResult = invoiceService.getInvoicePage(effectiveTenantId, billId, page, size);
        log.info("查询结果: total={}, records={}", pageResult.getTotal(), pageResult.getRecords().size());
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(),
                pageResult.getCurrent(), pageResult.getSize());
    }

    /**
     * 财务报表预览专用：财务角色查全租户发票（按月可选）
     * 仅财务可访问。区别于 /list（业务侧只查自己）
     */
    @GetMapping("/finance-view/list")
    public PageResult<InvoiceInfo> getInvoiceListForFinance(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String month,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "100") Integer size) {
        RoleGuard.requireFinance();
        log.info("财务报表-查询发票列表: tenantId={}, month={}", tenantId, month);
        Page<InvoiceInfo> pageResult = invoiceService.getInvoicePageForFinance(tenantId, month, page, size);
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(),
                pageResult.getCurrent(), pageResult.getSize());
    }

    @GetMapping("/{id}")
    public Result<InvoiceDTO> getInvoiceById(@PathVariable Long id) {
        RoleGuard.requireBusinessOrAdmin();
        return Result.ok(invoiceService.getInvoiceById(id));
    }

    /**
     * 上传发票
     * 支持图片(JPG/PNG/GIF/WebP)和PDF，最大10MB
     */
    @Transactional
    @PostMapping("/upload")
    public Result<Map<String, Object>> uploadInvoice(@RequestParam("file") MultipartFile file,
                                                    @RequestParam("invoiceCode") String invoiceCode,
                                                    @RequestParam("invoiceNo") String invoiceNo,
                                                    @RequestParam("totalPrice") String totalPriceStr,
                                                    @RequestParam(required = false) String invoiceDate) {
        RoleGuard.requireBusinessOrAdmin();
        log.info("上传发票: invoiceCode={}, invoiceNo={}, totalPrice={}, invoiceDate={}", invoiceCode, invoiceNo, totalPriceStr, invoiceDate);
        Long tenantId = LoginUserContext.getTenantId();

        // 解析金额
        java.math.BigDecimal totalPrice;
        try {
            totalPrice = new java.math.BigDecimal(totalPriceStr);
        } catch (NumberFormatException e) {
            log.warn("金额格式错误: {}", totalPriceStr);
            return Result.fail(400, "金额格式错误");
        }

        // 上传到本地存储
        String relativePath = fileStorageService.uploadInvoiceFile(file, tenantId);

        // 保存发票记录
        InvoiceDTO dto = new InvoiceDTO();
        dto.setInvoiceCode(invoiceCode);
        dto.setInvoiceNo(invoiceNo);
        dto.setTotalPrice(totalPrice);
        dto.setFileUrl(relativePath);
        if (invoiceDate != null && !invoiceDate.isBlank()) {
            try { dto.setInvoiceDate(java.time.LocalDate.parse(invoiceDate)); } catch (Exception ignored) {}
        }
        invoiceService.addInvoice(dto);

        Map<String, Object> result = new HashMap<>();
        result.put("invoiceId", dto.getId());
        result.put("fileUrl", relativePath);
        result.put("message", "上传成功");

        log.info("发票上传成功: id={}, fileUrl={}", dto.getId(), relativePath);
        return Result.ok(result);
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteInvoice(@PathVariable Long id) {
        RoleGuard.requireBusinessOrAdmin();
        // 获取文件路径以便删除本地文件
        InvoiceDTO invoice = invoiceService.getInvoiceById(id);
        if (invoice != null && invoice.getFileUrl() != null) {
            try {
                fileStorageService.deleteFile(invoice.getFileUrl());
            } catch (Exception e) {
                // 文件删除失败不影响数据库删除
            }
        }
        invoiceService.deleteInvoice(id);
        return Result.ok();
    }

    /**
     * 预览发票图片/PDF（直接读取本地文件）
     */
    @GetMapping("/preview/{*path}")
    public ResponseEntity<Resource> previewInvoice(@PathVariable String path) {
        try {
            // 路径可能包含斜杠，需要处理
            String cleanPath = path.startsWith("/") ? path.substring(1) : path;
            File file = new File(uploadDir, cleanPath).getCanonicalFile();

            // 安全检查：禁止目录遍历
            String canonicalUploadDir = new File(uploadDir).getCanonicalPath();
            if (!file.getCanonicalPath().startsWith(canonicalUploadDir)) {
                return ResponseEntity.notFound().build();
            }

            if (!file.exists() || !file.isFile()) {
                return ResponseEntity.notFound().build();
            }

            Resource resource = new FileSystemResource(file);
            String filename = file.getName().toLowerCase();

            MediaType mediaType;
            if (filename.endsWith(".pdf")) {
                mediaType = MediaType.APPLICATION_PDF;
            } else if (filename.endsWith(".png")) {
                mediaType = MediaType.IMAGE_PNG;
            } else if (filename.endsWith(".gif")) {
                mediaType = MediaType.IMAGE_GIF;
            } else if (filename.endsWith(".webp")) {
                mediaType = MediaType.parseMediaType("image/webp");
            } else {
                mediaType = MediaType.IMAGE_JPEG;
            }

            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .body(resource);

        } catch (Exception e) {
            log.error("预览发票失败: path={}, error={}", path, e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * 发票查重
     */
    @PostMapping("/check")
    public Result<Map<String, Object>> checkDuplicate(@RequestParam String invoiceCode,
                                                      @RequestParam String invoiceNo,
                                                      @RequestParam String amountStr) {
        RoleGuard.requireBusinessOrAdmin();
        // 解析金额
        java.math.BigDecimal amount;
        try {
            amount = new java.math.BigDecimal(amountStr);
        } catch (NumberFormatException e) {
            return Result.fail(400, "金额格式错误");
        }
        boolean canUse = invoiceService.checkDuplicate(invoiceCode, invoiceNo, amount);
        Map<String, Object> result = new HashMap<>();
        result.put("canUse", canUse);
        result.put("message", canUse ? "发票可用" : "发票已存在，不可重复上传");
        return Result.ok(result);
    }
}
