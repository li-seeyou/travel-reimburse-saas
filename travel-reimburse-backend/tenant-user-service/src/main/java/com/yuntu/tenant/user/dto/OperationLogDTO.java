package com.yuntu.tenant.user.dto;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 运维操作日志 DTO
 */
@Data
public class OperationLogDTO {
    private String operator;
    private String action;
    private String target;
    private String result;
    private String ip;
    private LocalDateTime createTime;
}
