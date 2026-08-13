package com.yuntu.finance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yuntu.common.exception.BusinessException;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.finance.dto.FinanceConfigDTO;
import com.yuntu.finance.entity.FinanceConfig;
import com.yuntu.finance.mapper.FinanceConfigMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 租户财务关账配置服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FinanceConfigService {

    private static final String CONFIG_CACHE_KEY = "finance:closing:config:";
    private static final Duration CONFIG_CACHE_TTL = Duration.ofHours(1);

    private final FinanceConfigMapper financeConfigMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final NotificationService notificationService;

    /**
     * 获取租户关账配置，无则创建默认配置
     */
    public FinanceConfigDTO getConfig(Long tenantId) {
        Long safeTenantId = tenantId != null ? tenantId : LoginUserContext.getTenantId();

        String cacheKey = CONFIG_CACHE_KEY + safeTenantId;
        try {
            Object cached = redisTemplate.opsForValue().get(cacheKey);
            if (cached instanceof FinanceConfigDTO dto) {
                return dto;
            }
        } catch (Exception e) {
            log.warn("读取关账配置缓存失败: tenantId={}, {}", safeTenantId, e.getMessage());
        }

        FinanceConfig config = findByTenantId(safeTenantId);
        FinanceConfigDTO dto = toDTO(config);
        cacheConfig(safeTenantId, dto);
        return dto;
    }

    /**
     * 保存关账配置（仅企业管理员/平台管理员可操作）
     */
    public void saveConfig(FinanceConfigDTO dto) {
        Long tenantId = LoginUserContext.getTenantId();

        if (dto.getCloseDay() != null && (dto.getCloseDay() < 1 || dto.getCloseDay() > 31)) {
            throw new BusinessException("关账日必须在1-31之间");
        }
        if (dto.getAllowReopenDays() != null && dto.getAllowReopenDays() < 0) {
            throw new BusinessException("解账宽限期不能为负数");
        }

        FinanceConfig config = findByTenantId(tenantId);
        if (config == null) {
            config = new FinanceConfig();
            config.setTenantId(tenantId);
            config.setIsDeleted(0);
        }

        if (dto.getCloseDay() != null) config.setCloseDay(dto.getCloseDay());
        if (dto.getAllowReopen() != null) config.setAllowReopen(dto.getAllowReopen());
        if (dto.getAllowReopenDays() != null) config.setAllowReopenDays(dto.getAllowReopenDays());
        if (dto.getAllowPostSubmit() != null) config.setAllowPostSubmit(dto.getAllowPostSubmit());
        config.setUpdatedBy(LoginUserContext.getEmpId());
        config.setUpdatedAt(LocalDateTime.now());

        if (config.getId() == null) {
            financeConfigMapper.insert(config);
        } else {
            financeConfigMapper.updateById(config);
        }

        FinanceConfigDTO newDto = toDTO(config);
        cacheConfig(tenantId, newDto);
        log.info("租户[{}]关账配置已保存: closeDay={}, allowReopen={}, allowPostSubmit={}",
                tenantId, newDto.getCloseDay(), newDto.getAllowReopen(), newDto.getAllowPostSubmit());

        // 给当前租户全员发关账公告，写入 sys_notification，
        // 复用首页"系统通知"卡片，不新建公告中心。
        // try/catch 包住：通知发送失败不影响主流程（关账配置已经保存成功）。
        try {
            int sent = notificationService.sendMonthCloseNotice(
                    tenantId,
                    newDto.getCloseDay(),
                    newDto.getAllowReopen(),
                    newDto.getAllowPostSubmit());
            log.info("关账公告推送结果: tenantId={}, sent={}", tenantId, sent);
        } catch (Exception e) {
            log.error("推送关账公告失败（不影响配置保存）: tenantId={}, err={}", tenantId, e.getMessage());
        }
    }

    /**
     * 根据租户ID查询配置（不查缓存）
     */
    public FinanceConfig findByTenantId(Long tenantId) {
        LambdaQueryWrapper<FinanceConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FinanceConfig::getTenantId, tenantId);
        wrapper.eq(FinanceConfig::getIsDeleted, 0);
        return financeConfigMapper.selectOne(wrapper);
    }

    /**
     * 获取所有已配置的租户（供定时任务使用）
     */
    public java.util.List<FinanceConfig> findAllConfigs() {
        LambdaQueryWrapper<FinanceConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FinanceConfig::getIsDeleted, 0);
        return financeConfigMapper.selectList(wrapper);
    }

    private void cacheConfig(Long tenantId, FinanceConfigDTO dto) {
        try {
            redisTemplate.opsForValue().set(CONFIG_CACHE_KEY + tenantId, dto, CONFIG_CACHE_TTL);
        } catch (Exception e) {
            log.warn("写入关账配置缓存失败: tenantId={}, {}", tenantId, e.getMessage());
        }
    }

    private FinanceConfigDTO toDTO(FinanceConfig config) {
        FinanceConfigDTO dto = new FinanceConfigDTO();
        if (config != null) {
            dto.setCloseDay(config.getCloseDay() != null ? config.getCloseDay() : 28);
            dto.setAllowReopen(config.getAllowReopen() != null ? config.getAllowReopen() : 0);
            dto.setAllowReopenDays(config.getAllowReopenDays() != null ? config.getAllowReopenDays() : 5);
            dto.setAllowPostSubmit(config.getAllowPostSubmit() != null ? config.getAllowPostSubmit() : 0);
        } else {
            dto.setCloseDay(28);
            dto.setAllowReopen(0);
            dto.setAllowReopenDays(5);
            dto.setAllowPostSubmit(0);
        }
        return dto;
    }
}
