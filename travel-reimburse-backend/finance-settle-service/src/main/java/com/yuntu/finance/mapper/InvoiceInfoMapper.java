package com.yuntu.finance.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 发票信息 Mapper（只读，用于报表查询）
 */
@Mapper
public interface InvoiceInfoMapper {

    @Select("<script>" +
            "SELECT i.invoice_code, i.invoice_no, i.invoice_date, i.total_price, " +
            "       i.emp_id, i.bill_id, " +
            "       DATE_FORMAT(i.invoice_date, '%Y-%m-%d') as invoice_date_str " +
            "FROM invoice_info i " +
            "WHERE i.is_deleted = 0 " +
            "<if test='tenantId != null'> AND i.tenant_id = #{tenantId} </if>" +
            "<if test='month != null'> AND DATE_FORMAT(i.invoice_date, '%Y-%m') = #{month} </if>" +
            "ORDER BY i.invoice_date DESC" +
            "</script>")
    List<Map<String, Object>> getInvoiceList(Long tenantId, String month);
}
