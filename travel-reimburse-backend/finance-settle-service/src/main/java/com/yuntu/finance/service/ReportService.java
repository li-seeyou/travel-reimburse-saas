package com.yuntu.finance.service;

import com.alibaba.excel.EasyExcel;
import com.yuntu.common.security.TenantSecurity;
import com.yuntu.finance.dto.DeptReportExcelDTO;
import com.yuntu.finance.dto.EmployeeReportExcelDTO;
import com.yuntu.finance.dto.InvoiceReportExcelDTO;
import com.yuntu.finance.entity.DeptBudget;
import com.yuntu.finance.mapper.DepartmentInfoMapper;
import com.yuntu.finance.mapper.EmployeeInfoMapper;
import com.yuntu.finance.mapper.ExpenseBillInfoMapper;
import com.yuntu.finance.mapper.InvoiceInfoMapper;
import com.yuntu.finance.mapper.DeptBudgetMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final DeptBudgetMapper deptBudgetMapper;
    private final ExpenseBillInfoMapper expenseBillInfoMapper;
    private final InvoiceInfoMapper invoiceInfoMapper;
    private final DepartmentInfoMapper departmentInfoMapper;
    private final EmployeeInfoMapper employeeInfoMapper;

    public byte[] exportDeptReport(Long tenantId, String month) {
        Long ctxTenantId = resolveTenantId(tenantId);
        if (month == null || month.isBlank()) {
            month = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        }

        List<DeptReportExcelDTO> rows = new ArrayList<>();

        LambdaQueryWrapper<DeptBudget> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DeptBudget::getTenantId, ctxTenantId);
        if (month != null) {
            wrapper.eq(DeptBudget::getBudgetMonth, month);
        }
        List<DeptBudget> budgets = deptBudgetMapper.selectList(wrapper);

        List<Map<String, Object>> expenseSummary = expenseBillInfoMapper.getDeptExpenseSummary(ctxTenantId, month);
        Map<Long, Map<String, Object>> expenseMap = expenseSummary.stream()
                .collect(Collectors.toMap(
                        m -> ((Number) m.get("dept_id")).longValue(),
                        m -> m
                ));

        for (DeptBudget budget : budgets) {
            DeptReportExcelDTO row = new DeptReportExcelDTO();
            row.setDeptName(departmentInfoMapper.getDeptNameById(budget.getDeptId()));
            row.setBudgetTotal(budget.getTotalAmount());

            Map<String, Object> expData = expenseMap.get(budget.getDeptId());
            // 已使用 = 当月已付款报销单金额（由 expenseBillInfoMapper 统计）
            BigDecimal usedAmount = BigDecimal.ZERO;
            int billCount = 0;
            if (expData != null) {
                usedAmount = expData.get("total_amount") != null
                        ? new BigDecimal(expData.get("total_amount").toString()) : BigDecimal.ZERO;
                billCount = ((Number) expData.get("bill_count")).intValue();
            }
            row.setUsedAmount(usedAmount);
            row.setSurplusAmount(budget.getTotalAmount().subtract(usedAmount));
            row.setBillCount(billCount);

            BigDecimal usageRate = budget.getTotalAmount().compareTo(BigDecimal.ZERO) > 0
                    ? usedAmount.divide(budget.getTotalAmount(), 4, RoundingMode.HALF_UP)
                            .multiply(new BigDecimal("100")).setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            row.setUsageRate(usageRate);
            rows.add(row);
        }

        if (rows.isEmpty()) {
            DeptReportExcelDTO empty = new DeptReportExcelDTO();
            empty.setDeptName("暂无数据");
            rows.add(empty);
        }

        return writeExcel(rows, "部门费用报表_" + month);
    }

    public byte[] exportInvoiceReport(Long tenantId, String month) {
        Long ctxTenantId = resolveTenantId(tenantId);
        if (month == null || month.isBlank()) {
            month = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        }

        List<Map<String, Object>> rawList = invoiceInfoMapper.getInvoiceList(ctxTenantId, month);
        List<InvoiceReportExcelDTO> rows = new ArrayList<>();

        for (Map<String, Object> raw : rawList) {
            InvoiceReportExcelDTO row = new InvoiceReportExcelDTO();
            row.setInvoiceCode(raw.get("invoice_code") != null ? raw.get("invoice_code").toString() : "");
            row.setInvoiceNo(raw.get("invoice_no") != null ? raw.get("invoice_no").toString() : "");
            row.setInvoiceDate(raw.get("invoice_date_str") != null ? raw.get("invoice_date_str").toString() : "");
            Object price = raw.get("total_price");
            row.setTotalPrice(price != null ? new BigDecimal(price.toString()) : BigDecimal.ZERO);

            Object empId = raw.get("emp_id");
            if (empId != null) {
                row.setEmpName(employeeInfoMapper.getEmpNameById(((Number) empId).longValue()));
                row.setDeptName(employeeInfoMapper.getDeptNameByEmpId(((Number) empId).longValue()));
            }

            Object billId = raw.get("bill_id");
            if (billId != null) {
                row.setBillNo(expenseBillInfoMapper.getBillNoById(((Number) billId).longValue()));
            }
            rows.add(row);
        }

        if (rows.isEmpty()) {
            InvoiceReportExcelDTO empty = new InvoiceReportExcelDTO();
            empty.setInvoiceCode("暂无数据");
            rows.add(empty);
        }

        return writeExcel(rows, "发票台账_" + month);
    }

    public byte[] exportEmployeeReport(Long tenantId, String month) {
        Long ctxTenantId = resolveTenantId(tenantId);
        // 财务报表：导出员工名下的全部报销单（已作废状态除外），与预览一致
        List<Map<String, Object>> rawList = expenseBillInfoMapper.getEmpExpenseSummaryAll(ctxTenantId, month);
        List<EmployeeReportExcelDTO> rows = new ArrayList<>();

        for (Map<String, Object> raw : rawList) {
            EmployeeReportExcelDTO row = new EmployeeReportExcelDTO();
            Object empId = raw.get("emp_id");
            if (empId == null) continue;

            long empIdLong = ((Number) empId).longValue();
            row.setEmpName(employeeInfoMapper.getEmpNameById(empIdLong));
            row.setDeptName(employeeInfoMapper.getDeptNameByEmpId(empIdLong));

            int billCount = ((Number) raw.get("bill_count")).intValue();
            row.setBillCount(billCount);

            BigDecimal total = raw.get("total_amount") != null
                    ? new BigDecimal(raw.get("total_amount").toString()) : BigDecimal.ZERO;
            row.setTotalAmount(total);
            row.setAvgAmount(billCount > 0
                    ? total.divide(new BigDecimal(billCount), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO);

            rows.add(row);
        }

        if (rows.isEmpty()) {
            EmployeeReportExcelDTO empty = new EmployeeReportExcelDTO();
            empty.setEmpName("暂无数据");
            rows.add(empty);
        }

        return writeExcel(rows, "员工报销台账_" + (month != null ? month : "全部"));
    }

    private Long resolveTenantId(Long tenantId) {
        return TenantSecurity.resolveTenantId(tenantId);
    }

    private <T> byte[] writeExcel(List<T> data, String sheetName) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        EasyExcel.write(out)
                .sheet(sheetName)
                .head(data.get(0).getClass())
                .doWrite(data);
        return out.toByteArray();
    }
}
