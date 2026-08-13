package com.yuntu.tenant.user.dto;

import lombok.Data;

/**
 * 缓存统计 DTO
 */
@Data
public class CacheStatsDTO {
    private Long totalKeys;
    private Long invoiceCache;
    private Long budgetCache;
    private Long loginCache;
}
