package com.yuntu.tenant.user.dto;

import lombok.Data;

/**
 * 网关配置 DTO
 */
@Data
public class GatewayConfigDTO {
    private Integer globalQps;
    private Integer userQps;
    private Integer circuitBreakerRate;
}
