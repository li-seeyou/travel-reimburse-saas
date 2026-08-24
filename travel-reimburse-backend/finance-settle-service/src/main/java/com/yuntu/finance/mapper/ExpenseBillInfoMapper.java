package com.yuntu.finance.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 报销单 Mapper（只读，用于报表查询）
 */
@Mapper
public interface ExpenseBillInfoMapper {

    @Select("<script>" +
            "SELECT dept_id, COUNT(*) as bill_count, SUM(total_amount) as total_amount " +
            "FROM expense_bill " +
            "WHERE is_deleted = 0 AND close_month = #{month} AND status = 6 " +
            "<if test='tenantId != null'> AND tenant_id = #{tenantId} </if>" +
            "GROUP BY dept_id" +
            "</script>")
    List<Map<String, Object>> getDeptExpenseSummary(Long tenantId, String month);

    @Select("<script>" +
            "SELECT emp_id, COUNT(*) as bill_count, SUM(total_amount) as total_amount " +
            "FROM expense_bill " +
            "WHERE is_deleted = 0 AND status = 6 " +
            "<if test='tenantId != null'> AND tenant_id = #{tenantId} </if>" +
            "<if test='month != null'> AND close_month = #{month} </if>" +
            "GROUP BY emp_id" +
            "</script>")
    List<Map<String, Object>> getEmpExpenseSummary(Long tenantId, String month);

    @Select("<script>" +
            "SELECT emp_id, COUNT(*) as bill_count, SUM(total_amount) as total_amount " +
            "FROM expense_bill " +
            "WHERE is_deleted = 0 " +
            "AND status NOT IN (5) " +  // 排除已作废，但保留草稿/审核中/待付款/已付款
            "<if test='tenantId != null'> AND tenant_id = #{tenantId} </if>" +
            "<if test='month != null'> AND close_month = #{month} </if>" +
            "GROUP BY emp_id" +
            "</script>")
    List<Map<String, Object>> getEmpExpenseSummaryAll(Long tenantId, String month);

    @Select("SELECT bill_no FROM expense_bill WHERE id = #{billId} AND is_deleted = 0 LIMIT 1")
    String getBillNoById(Long billId);
}
