package com.yuntu.audit.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.audit.dto.AuditRuleDTO;
import com.yuntu.audit.entity.AuditRule;
import com.yuntu.audit.mapper.AuditRuleMapper;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.common.utils.LoginUserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditRuleService {

    private final AuditRuleMapper auditRuleMapper;

    public Page<AuditRule> getRulePage(Long tenantId, String keyword, Integer page, Integer size) {
        LambdaQueryWrapper<AuditRule> wrapper = new LambdaQueryWrapper<>();
        if (tenantId != null) {
            wrapper.eq(AuditRule::getTenantId, tenantId);
        } else {
            Long ctxTenantId = LoginUserContext.getTenantId();
            if (ctxTenantId != null) {
                wrapper.eq(AuditRule::getTenantId, ctxTenantId);
            }
        }
        wrapper.orderByDesc(AuditRule::getCreateTime);

        Page<AuditRule> pageResult = new Page<>(page, size);
        return auditRuleMapper.selectPage(pageResult, wrapper);
    }

    /**
     * 根据业务类型与金额匹配一条启用的审批规则
     * 匹配规则：tenantId + bizType + status=1 + minAmount<=amount + (maxAmount IS NULL OR maxAmount>=amount)
     * 取第一条（管理员保证金额区间不重叠）
     */
    public AuditRule matchRule(Long tenantId, Integer bizType, java.math.BigDecimal amount) {
        if (tenantId == null || bizType == null) return null;
        LambdaQueryWrapper<AuditRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AuditRule::getTenantId, tenantId);
        wrapper.eq(AuditRule::getBizType, bizType);
        wrapper.eq(AuditRule::getStatus, 1);
        if (amount != null) {
            wrapper.le(AuditRule::getMinAmount, amount);
            wrapper.and(w -> w.isNull(AuditRule::getMaxAmount).or().ge(AuditRule::getMaxAmount, amount));
        }
        wrapper.orderByAsc(AuditRule::getMinAmount);
        wrapper.last("LIMIT 1");
        return auditRuleMapper.selectOne(wrapper);
    }

    /**
     * 拿不到规则时使用的默认规则：必须部门主管 + 必须财务
     */
    public AuditRule defaultRule() {
        AuditRule r = new AuditRule();
        r.setNeedDeptAudit(1);
        r.setNeedFinanceAudit(1);
        r.setFreeAuditThreshold(java.math.BigDecimal.ZERO);
        return r;
    }

    public void saveRule(AuditRuleDTO dto) {
        // 仅企业管理员可配置审批规则
        RoleGuard.requireEnterpriseAdmin();
        log.info("保存审批规则: {}", dto);
        AuditRule rule = new AuditRule();
        BeanUtils.copyProperties(dto, rule);
        rule.setNeedDeptAudit(dto.getNeedDeptAudit() ? 1 : 0);
        rule.setNeedFinanceAudit(dto.getNeedFinanceAudit() ? 1 : 0);
        // 业务类型固定为报销单（差旅不参与规则匹配）
        rule.setBizType(1);
        if (dto.getId() != null) {
            auditRuleMapper.updateById(rule);
            log.info("更新审批规则成功: id={}", dto.getId());
        } else {
            rule.setTenantId(LoginUserContext.getTenantId() != null ? LoginUserContext.getTenantId() : 1L);
            auditRuleMapper.insert(rule);
            log.info("新增审批规则成功: id={}", rule.getId());
        }
    }

    public void deleteRule(Long id) {
        // 仅企业管理员可删除审批规则
        RoleGuard.requireEnterpriseAdmin();
        log.info("删除审批规则: id={}", id);
        auditRuleMapper.deleteById(id);
        log.info("删除审批规则成功: id={}", id);
    }
}
