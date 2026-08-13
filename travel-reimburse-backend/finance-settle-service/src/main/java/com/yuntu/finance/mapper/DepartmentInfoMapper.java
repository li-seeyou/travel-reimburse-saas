package com.yuntu.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 部门信息 Mapper（只读，用于报表关联查询）
 */
@Mapper
public interface DepartmentInfoMapper {

    @Select("SELECT dept_name FROM sys_department WHERE id = #{deptId} AND is_deleted = 0 LIMIT 1")
    String getDeptNameById(Long deptId);
}
