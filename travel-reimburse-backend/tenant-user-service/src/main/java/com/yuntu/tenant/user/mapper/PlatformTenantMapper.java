package com.yuntu.tenant.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yuntu.tenant.user.entity.PlatformTenant;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PlatformTenantMapper extends BaseMapper<PlatformTenant> {
}
