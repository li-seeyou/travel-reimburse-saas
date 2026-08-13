package com.yuntu.tenant.user.dto;

import lombok.Data;

import java.io.Serializable;

@Data
public class TenantDTO implements Serializable {
    private Long id;
    private Long tenantId;
    private String companyName;
    private String creditCode;
    private String contactName;
    private String contactPhone;
    private Integer closeDay;
    private Integer auditDay;
    private Integer limitQps;
    private Integer status;
}
