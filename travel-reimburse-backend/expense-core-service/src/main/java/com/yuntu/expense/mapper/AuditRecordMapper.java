package com.yuntu.expense.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yuntu.expense.entity.AuditRecord;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AuditRecordMapper extends BaseMapper<AuditRecord> {
}
