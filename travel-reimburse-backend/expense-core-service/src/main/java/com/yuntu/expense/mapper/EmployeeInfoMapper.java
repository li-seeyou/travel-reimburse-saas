package com.yuntu.expense.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 员工信息 Mapper（只读，用于财务报表跨表关联查询）
 * <p>sys_employee / sys_department 是 tenant-user-service 的表，但共用一个 MySQL 数据库，可直接查询
 */
@Mapper
public interface EmployeeInfoMapper {

    @Select("SELECT e.emp_name FROM sys_employee e WHERE e.id = #{empId} AND e.is_deleted = 0 LIMIT 1")
    String getEmpNameById(Long empId);

    @Select("SELECT d.dept_name FROM sys_employee e " +
            "JOIN sys_department d ON d.id = e.dept_id AND d.is_deleted = 0 " +
            "WHERE e.id = #{empId} AND e.is_deleted = 0 LIMIT 1")
    String getDeptNameByEmpId(Long empId);
}
