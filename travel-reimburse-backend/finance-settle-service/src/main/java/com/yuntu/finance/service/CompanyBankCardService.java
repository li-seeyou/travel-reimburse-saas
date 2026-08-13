package com.yuntu.finance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.common.exception.BusinessException;
import com.yuntu.common.security.TenantSecurity;
import com.yuntu.finance.dto.CompanyBankCardDTO;
import com.yuntu.finance.entity.CompanyBankCard;
import com.yuntu.finance.mapper.CompanyBankCardMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * 企业账户管理
 */
@Service
@RequiredArgsConstructor
public class CompanyBankCardService {

    private final CompanyBankCardMapper mapper;

    /** 卡号脱敏：保留前4 + 后4 */
    public static String mask(String cardNo) {
        if (cardNo == null || cardNo.length() < 8) return "****";
        return cardNo.substring(0, 4) + "****" + cardNo.substring(cardNo.length() - 4);
    }

    public Page<CompanyBankCardDTO> list(Long tenantId, Integer status, Integer page, Integer size) {
        Long safeTid = TenantSecurity.resolveTenantId(tenantId);
        LambdaQueryWrapper<CompanyBankCard> w = new LambdaQueryWrapper<>();
        w.eq(CompanyBankCard::getTenantId, safeTid);
        if (status != null) w.eq(CompanyBankCard::getStatus, status);
        w.orderByDesc(CompanyBankCard::getCreateTime);
        Page<CompanyBankCard> p = mapper.selectPage(new Page<>(page, size), w);
        Page<CompanyBankCardDTO> dto = new Page<>(p.getCurrent(), p.getSize(), p.getTotal());
        dto.setRecords(p.getRecords().stream().map(this::toDto).toList());
        return dto;
    }

    public CompanyBankCardDTO detail(Long id) {
        CompanyBankCard c = mapper.selectById(id);
        if (c == null) throw new BusinessException("银行卡不存在");
        TenantSecurity.validateRecordAccess(c.getTenantId());
        return toDto(c);
    }

    public Long create(CompanyBankCardDTO dto) {
        Long tid = TenantSecurity.resolveTenantId(null);
        CompanyBankCard c = new CompanyBankCard();
        BeanUtils.copyProperties(dto, c);
        c.setId(null);
        c.setTenantId(tid);
        if (c.getStatus() == null) c.setStatus(1);
        if (c.getBalance() == null) c.setBalance(BigDecimal.ZERO);
        mapper.insert(c);
        return c.getId();
    }

    public void update(CompanyBankCardDTO dto) {
        if (dto.getId() == null) throw new BusinessException("id 不能为空");
        CompanyBankCard exist = mapper.selectById(dto.getId());
        if (exist == null) throw new BusinessException("银行卡不存在");
        TenantSecurity.validateRecordAccess(exist.getTenantId());
        CompanyBankCard c = new CompanyBankCard();
        BeanUtils.copyProperties(dto, c);
        // 不允许通过此接口修改余额，余额只能由流水自动加减
        c.setBalance(null);
        mapper.updateById(c);
    }

    public void delete(Long id) {
        CompanyBankCard exist = mapper.selectById(id);
        if (exist == null) throw new BusinessException("银行卡不存在");
        TenantSecurity.validateRecordAccess(exist.getTenantId());
        mapper.deleteById(id);
    }

    private CompanyBankCardDTO toDto(CompanyBankCard c) {
        CompanyBankCardDTO d = new CompanyBankCardDTO();
        BeanUtils.copyProperties(c, d);
        d.setCardNoMasked(mask(c.getCardNo()));
        return d;
    }
}
