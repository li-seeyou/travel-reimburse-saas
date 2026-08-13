package com.yuntu.tenant.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.tenant.user.entity.Employee;
import com.yuntu.tenant.user.vo.EmployeeVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface EmployeeMapper extends BaseMapper<Employee> {

    Page<EmployeeVO> selectEmployeePageWithDept(Page<EmployeeVO> page, @Param("tenantId") Long tenantId, @Param("keyword") String keyword);

    List<Long> selectActiveEmpIdsByTenantId(@Param("tenantId") Long tenantId);
}
