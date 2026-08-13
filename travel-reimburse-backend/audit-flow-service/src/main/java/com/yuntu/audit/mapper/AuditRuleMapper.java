package com.yuntu.audit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yuntu.audit.entity.AuditRule;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AuditRuleMapper extends BaseMapper<AuditRule> {
}
