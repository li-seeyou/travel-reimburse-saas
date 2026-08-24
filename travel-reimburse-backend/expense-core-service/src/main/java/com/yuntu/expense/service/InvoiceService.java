package com.yuntu.expense.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.common.exception.BusinessException;
import com.yuntu.common.security.TenantSecurity;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.expense.dto.InvoiceDTO;
import com.yuntu.expense.entity.InvoiceInfo;
import com.yuntu.expense.mapper.InvoiceInfoMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class InvoiceService {

    private final InvoiceInfoMapper invoiceInfoMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    /** 发票查重 Redis Key 前缀 */
    private static final String DEDUP_KEY_PREFIX = "invoice:dedup:";
    /** 查重缓存 TTL：30 天 */
    private static final Duration DEDUP_TTL = Duration.ofDays(30);

    public Page<InvoiceInfo> getInvoicePage(Long tenantId, Long billId, Integer page, Integer size) {
        LambdaQueryWrapper<InvoiceInfo> wrapper = new LambdaQueryWrapper<>();
        // 强制使用上下文的 tenantId 和 empId，防止参数注入
        Long safeTenantId = TenantSecurity.resolveTenantId(tenantId);
        wrapper.eq(InvoiceInfo::getTenantId, safeTenantId);
        if (billId != null) {
            wrapper.eq(InvoiceInfo::getBillId, billId);
        }
        // 所有用户都只看自己的发票
        Long empId = LoginUserContext.getEmpId();
        wrapper.eq(InvoiceInfo::getEmpId, empId);
        wrapper.orderByDesc(InvoiceInfo::getCreateTime);

        Page<InvoiceInfo> pageResult = new Page<>(page, size);
        return invoiceInfoMapper.selectPage(pageResult, wrapper);
    }

    /**
     * 财务报表预览专用：财务按租户查全量发票（不过滤 empId）
     * 仅给财务角色使用，由 controller 端 RoleGuard.requireFinance() 守门
     *
     * @param tenantId 租户ID（可空，为空时取上下文）
     * @param month    月份过滤（YYYY-MM），为空表示不限月份
     */
    public Page<InvoiceInfo> getInvoicePageForFinance(Long tenantId, String month, Integer page, Integer size) {
        LambdaQueryWrapper<InvoiceInfo> wrapper = new LambdaQueryWrapper<>();
        Long safeTenantId = TenantSecurity.resolveTenantId(tenantId);
        wrapper.eq(InvoiceInfo::getTenantId, safeTenantId);
        if (month != null && !month.isBlank()) {
            // 按开票日期（invoice_date）所属月份过滤；DATE_FORMAT 返回字符串比较
            wrapper.apply("DATE_FORMAT(invoice_date, '%Y-%m') = {0}", month);
        }
        wrapper.orderByDesc(InvoiceInfo::getCreateTime);
        Page<InvoiceInfo> pageResult = new Page<>(page, size);
        return invoiceInfoMapper.selectPage(pageResult, wrapper);
    }

    public InvoiceDTO getInvoiceById(Long id) {
        InvoiceInfo invoice = invoiceInfoMapper.selectById(id);
        if (invoice == null) {
            throw new BusinessException("发票不存在");
        }
        // 租户+角色校验，防止跨租户/跨用户访问
        TenantSecurity.validateRecordAccess(invoice.getTenantId(), invoice.getEmpId());
        InvoiceDTO dto = new InvoiceDTO();
        BeanUtils.copyProperties(invoice, dto);
        dto.setIsPaidName(invoice.getIsPaid() == 1 ? "已归档" : "未归档");
        return dto;
    }

    public void addInvoice(InvoiceDTO dto) {
        Long tenantId = LoginUserContext.getTenantId();
        String dedupKey = buildDedupKey(tenantId, dto.getInvoiceCode(), dto.getInvoiceNo());

        // 1. Redis 查重（快速路径，~1ms）
        if (existsInRedis(dedupKey)) {
            throw new BusinessException("发票已存在，不可重复上传");
        }

        // 2. DB 查重（兜底，防止 Redis 数据丢失）
        LambdaQueryWrapper<InvoiceInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(InvoiceInfo::getTenantId, tenantId);
        wrapper.eq(InvoiceInfo::getInvoiceCode, dto.getInvoiceCode());
        wrapper.eq(InvoiceInfo::getInvoiceNo, dto.getInvoiceNo());
        Long count = invoiceInfoMapper.selectCount(wrapper);
        if (count > 0) {
            // DB 有但 Redis 没有（Redis 过期或被清），回填 Redis
            setDedupKey(dedupKey);
            throw new BusinessException("发票已存在，不可重复上传");
        }

        // 3. 插入 DB
        InvoiceInfo invoice = new InvoiceInfo();
        BeanUtils.copyProperties(dto, invoice);
        invoice.setTenantId(tenantId);
        invoice.setEmpId(LoginUserContext.getEmpId() != null ? LoginUserContext.getEmpId() : 1L);
        invoice.setIsPaid(0);
        invoiceInfoMapper.insert(invoice);

        // 4. 写入 Redis 查重标记（TTL 30 天）
        setDedupKey(dedupKey);

        // 回填 ID 到 DTO
        dto.setId(invoice.getId());
    }

    public void deleteInvoice(Long id) {
        InvoiceInfo invoice = invoiceInfoMapper.selectById(id);
        if (invoice == null) {
            throw new BusinessException("发票不存在");
        }
        if (!invoice.getEmpId().equals(LoginUserContext.getEmpId())) {
            throw new BusinessException("只能删除自己的发票");
        }
        if (invoice.getIsPaid() == 1) {
            throw new BusinessException("已归档的发票不可删除");
        }
        invoiceInfoMapper.deleteById(id);

        // 同步删除 Redis 查重标记（允许重新上传）
        String dedupKey = buildDedupKey(invoice.getTenantId(), invoice.getInvoiceCode(), invoice.getInvoiceNo());
        deleteDedupKey(dedupKey);
    }

    public String getPreviewUrl(Long id) {
        InvoiceInfo invoice = invoiceInfoMapper.selectById(id);
        if (invoice == null) {
            throw new BusinessException("发票不存在");
        }
        return invoice.getFileUrl();
    }

    /**
     * 检查发票是否重复
     *
     * @return true=未重复（可上传），false=已重复
     */
    public boolean checkDuplicate(String invoiceCode, String invoiceNo, java.math.BigDecimal amount) {
        // TenantSecurity 强制使用上下文 tenantId，防止跨租户发票重复检测绕过
        Long safeTenantId = TenantSecurity.resolveTenantId(null);
        String dedupKey = buildDedupKey(safeTenantId, invoiceCode, invoiceNo);

        // 1. Redis 查重（快速路径）
        if (existsInRedis(dedupKey)) {
            return false;
        }

        // 2. DB 查重（兜底）
        LambdaQueryWrapper<InvoiceInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(InvoiceInfo::getTenantId, safeTenantId);
        wrapper.eq(InvoiceInfo::getInvoiceCode, invoiceCode);
        wrapper.eq(InvoiceInfo::getInvoiceNo, invoiceNo);
        // 若传入了金额，也纳入重复判断（防止同号不同金额的发票被重复利用）
        if (amount != null) {
            wrapper.eq(InvoiceInfo::getTotalPrice, amount);
        }
        Long count = invoiceInfoMapper.selectCount(wrapper);
        if (count > 0) {
            // DB 有但 Redis 没有，回填 Redis
            setDedupKey(dedupKey);
            return false;
        }
        return true;
    }

    // ==================== Redis 查重辅助方法 ====================

    private String buildDedupKey(Long tenantId, String invoiceCode, String invoiceNo) {
        return DEDUP_KEY_PREFIX + tenantId + ":" + invoiceCode + ":" + invoiceNo;
    }

    private boolean existsInRedis(String key) {
        try {
            Boolean exists = redisTemplate.hasKey(key);
            return Boolean.TRUE.equals(exists);
        } catch (Exception e) {
            log.warn("[发票查重] Redis 查询失败，降级到 DB key={} error={}", key, e.getMessage());
            return false; // Redis 异常时降级到 DB
        }
    }

    private void setDedupKey(String key) {
        try {
            redisTemplate.opsForValue().set(key, "1", DEDUP_TTL);
        } catch (Exception e) {
            log.warn("[发票查重] Redis 写入失败，不影响业务 key={} error={}", key, e.getMessage());
        }
    }

    private void deleteDedupKey(String key) {
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("[发票查重] Redis 删除失败 key={} error={}", key, e.getMessage());
        }
    }
}
