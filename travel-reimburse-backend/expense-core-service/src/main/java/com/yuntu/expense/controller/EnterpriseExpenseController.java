package com.yuntu.expense.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.common.enums.BillStatusEnum;
import com.yuntu.common.enums.TravelStatusEnum;
import com.yuntu.common.result.PageResult;
import com.yuntu.common.result.Result;
import com.yuntu.common.security.RoleGuard;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.expense.dto.EnterpriseBillListVO;
import com.yuntu.expense.dto.EnterpriseTravelListVO;
import com.yuntu.expense.dto.ExpenseBillDTO;
import com.yuntu.expense.dto.TravelApplyDTO;
import com.yuntu.expense.entity.ExpenseBill;
import com.yuntu.expense.entity.TravelApply;
import com.yuntu.expense.mapper.ExpenseBillMapper;
import com.yuntu.expense.mapper.TravelApplyMapper;
import com.yuntu.expense.service.ExpenseBillService;
import com.yuntu.expense.service.TravelApplyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 企业管理员视角的差旅/报销单据只读查询
 *
 * <p>仅允许 ENTERPRISE_ADMIN 角色访问：
 * <ul>
 *   <li>企业维度列表（按 empName / deptId / 状态 / 时间区间筛选）</li>
 *   <li>单据详情（复用 TravelApplyService / ExpenseBillService 的只读方法，
 *       TenantSecurity.validateRecordAccess 对 ENTERPRISE_ADMIN 仅校验租户归属）</li>
 * </ul>
 *
 * <p>注意：写操作仍由原 Controller 负责，ENTERPRISE_ADMIN 也不应调用这些新接口的写路径，
 * 故所有写操作继续由各自原 Controller 把关。
 */
@Slf4j
@RestController
@RequestMapping("/enterprise/expense")
@RequiredArgsConstructor
public class EnterpriseExpenseController {

    private final TravelApplyMapper travelApplyMapper;
    private final ExpenseBillMapper expenseBillMapper;
    private final TravelApplyService travelApplyService;
    private final ExpenseBillService expenseBillService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 企业维度：出差申请列表（全员）
     */
    @GetMapping("/travel/page")
    public PageResult<EnterpriseTravelListVO> getEnterpriseTravelPage(
            @RequestParam(required = false) Long empId,
            @RequestParam(required = false) Long deptId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        RoleGuard.requireEnterpriseAdmin();

        LambdaQueryWrapper<TravelApply> wrapper = new LambdaQueryWrapper<>();
        // 强制只查本企业（防御性二次校验，即使 RoleGuard 已通过）
        Long tenantId = LoginUserContext.getTenantId();
        wrapper.eq(TravelApply::getTenantId, tenantId);
        if (empId != null) {
            wrapper.eq(TravelApply::getEmpId, empId);
        }
        if (deptId != null) {
            wrapper.eq(TravelApply::getDeptId, deptId);
        }
        if (status != null) {
            wrapper.eq(TravelApply::getStatus, status);
        }
        if (keyword != null && !keyword.isBlank()) {
            // 关键字匹配出差地点 / 事由（这里采用 like on travel_addr / travel_reason）
            wrapper.and(w -> w.like(TravelApply::getTravelAddr, keyword)
                    .or().like(TravelApply::getTravelReason, keyword));
        }
        wrapper.orderByDesc(TravelApply::getCreateTime);

        Page<TravelApply> pageResult = new Page<>(page, size);
        Page<TravelApply> result = travelApplyMapper.selectPage(pageResult, wrapper);
        List<TravelApply> records = result.getRecords();
        if (records == null || records.isEmpty()) {
            return PageResult.ok(Collections.emptyList(), 0L, page, size);
        }

        List<EnterpriseTravelListVO> voList = toTravelVOList(records, tenantId);
        return PageResult.ok(voList, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /**
     * 企业维度：出差申请详情（只读）
     *
     * <p>复用 TravelApplyService.getTravelById，该方法内部用 TenantSecurity.validateRecordAccess
     * 已对 ENTERPRISE_ADMIN 仅校验租户归属，不限制 empId。
     */
    @GetMapping("/travel/{id}")
    public Result<TravelApplyDTO> getEnterpriseTravelById(@PathVariable Long id) {
        RoleGuard.requireEnterpriseAdmin();
        return Result.ok(travelApplyService.getTravelById(id));
    }

    /**
     * 企业维度：报销单列表（全员）
     */
    @GetMapping("/bill/page")
    public PageResult<EnterpriseBillListVO> getEnterpriseBillPage(
            @RequestParam(required = false) Long empId,
            @RequestParam(required = false) Long deptId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String closeMonth,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        RoleGuard.requireEnterpriseAdmin();

        LambdaQueryWrapper<ExpenseBill> wrapper = new LambdaQueryWrapper<>();
        Long tenantId = LoginUserContext.getTenantId();
        wrapper.eq(ExpenseBill::getTenantId, tenantId);
        if (empId != null) {
            wrapper.eq(ExpenseBill::getEmpId, empId);
        }
        if (deptId != null) {
            wrapper.eq(ExpenseBill::getDeptId, deptId);
        }
        if (status != null) {
            wrapper.eq(ExpenseBill::getStatus, status);
        }
        if (closeMonth != null && !closeMonth.isBlank()) {
            wrapper.eq(ExpenseBill::getCloseMonth, closeMonth);
        }
        if (minAmount != null) {
            wrapper.ge(ExpenseBill::getTotalAmount, minAmount);
        }
        if (maxAmount != null) {
            wrapper.le(ExpenseBill::getTotalAmount, maxAmount);
        }
        if (keyword != null && !keyword.isBlank()) {
            wrapper.like(ExpenseBill::getBillNo, keyword);
        }
        wrapper.orderByDesc(ExpenseBill::getCreateTime);

        Page<ExpenseBill> pageResult = new Page<>(page, size);
        Page<ExpenseBill> result = expenseBillMapper.selectPage(pageResult, wrapper);
        List<ExpenseBill> records = result.getRecords();
        if (records == null || records.isEmpty()) {
            return PageResult.ok(Collections.emptyList(), 0L, page, size);
        }

        List<EnterpriseBillListVO> voList = toBillVOList(records, tenantId);
        return PageResult.ok(voList, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /**
     * 企业维度：报销单详情（只读）
     *
     * <p>复用 ExpenseBillService.getBillById — 该方法对 ENTERPRISE_ADMIN 仅校验租户。
     * 这里在拿到 DTO 后再补 empName / deptName / travelAddr（来自关联的 travel_apply 表），
     * 不修改公共方法语义。
     */
    @GetMapping("/bill/{id}")
    public Result<ExpenseBillDTO> getEnterpriseBillById(@PathVariable Long id) {
        RoleGuard.requireEnterpriseAdmin();
        ExpenseBillDTO dto = expenseBillService.getBillById(id);
        enrichBillDTO(dto);
        return Result.ok(dto);
    }

    // ===================== 转换 + 名称补齐 =====================

    private List<EnterpriseTravelListVO> toTravelVOList(List<TravelApply> records, Long tenantId) {
        // 收集本页所有用到的 empId / deptId，批量查名称，避免 N+1
        List<Long> empIds = records.stream().map(TravelApply::getEmpId).filter(Objects::nonNull).distinct().collect(Collectors.toList());
        List<Long> deptIds = records.stream().map(TravelApply::getDeptId).filter(Objects::nonNull).distinct().collect(Collectors.toList());

        Map<Long, String> empNameMap = batchLoadEmpName(empIds);
        Map<Long, String> deptNameMap = batchLoadDeptName(deptIds);
        String tenantName = loadTenantName(tenantId);

        return records.stream().map(t -> {
            EnterpriseTravelListVO vo = new EnterpriseTravelListVO();
            vo.setId(t.getId());
            vo.setTenantId(t.getTenantId());
            vo.setTenantName(tenantName);
            vo.setEmpId(t.getEmpId());
            vo.setEmpName(empNameMap.getOrDefault(t.getEmpId(), ""));
            vo.setDeptId(t.getDeptId());
            vo.setDeptName(deptNameMap.getOrDefault(t.getDeptId(), ""));
            vo.setTravelStart(t.getTravelStart());
            vo.setTravelEnd(t.getTravelEnd());
            vo.setTravelAddr(t.getTravelAddr());
            vo.setTravelReason(t.getTravelReason());
            vo.setEstimateAmount(t.getEstimateAmount());
            vo.setStatus(t.getStatus());
            vo.setStatusName(getTravelStatusName(t.getStatus()));
            vo.setTravelDays(calcTravelDays(t.getTravelStart(), t.getTravelEnd()));
            vo.setCreateTime(t.getCreateTime());
            return vo;
        }).collect(Collectors.toList());
    }

    private List<EnterpriseBillListVO> toBillVOList(List<ExpenseBill> records, Long tenantId) {
        List<Long> empIds = records.stream().map(ExpenseBill::getEmpId).filter(Objects::nonNull).distinct().collect(Collectors.toList());
        List<Long> deptIds = records.stream().map(ExpenseBill::getDeptId).filter(Objects::nonNull).distinct().collect(Collectors.toList());
        List<Long> travelIds = records.stream().map(ExpenseBill::getTravelId).filter(Objects::nonNull).distinct().collect(Collectors.toList());

        Map<Long, String> empNameMap = batchLoadEmpName(empIds);
        Map<Long, String> deptNameMap = batchLoadDeptName(deptIds);
        Map<Long, String> travelAddrMap = batchLoadTravelAddr(travelIds, tenantId);
        String tenantName = loadTenantName(tenantId);

        return records.stream().map(b -> {
            EnterpriseBillListVO vo = new EnterpriseBillListVO();
            vo.setId(b.getId());
            vo.setBillNo(b.getBillNo());
            vo.setTravelId(b.getTravelId());
            vo.setTenantId(b.getTenantId());
            vo.setTenantName(tenantName);
            vo.setEmpId(b.getEmpId());
            vo.setEmpName(empNameMap.getOrDefault(b.getEmpId(), ""));
            vo.setDeptId(b.getDeptId());
            vo.setDeptName(deptNameMap.getOrDefault(b.getDeptId(), ""));
            vo.setTotalAmount(b.getTotalAmount());
            vo.setTravelId(b.getTravelId());
            vo.setTravelAddr(travelAddrMap.getOrDefault(b.getTravelId(), ""));
            vo.setStatus(b.getStatus());
            vo.setStatusName(getBillStatusName(b.getStatus()));
            vo.setCloseMonth(b.getCloseMonth());
            vo.setRemark(b.getRemark());
            vo.setSubmitTime(b.getCreateTime());
            vo.setCreateTime(b.getCreateTime());
            return vo;
        }).collect(Collectors.toList());
    }

    /**
     * 批量加载员工姓名（IN 一次 IN 查询，避免 N+1）
     */
    private Map<Long, String> batchLoadEmpName(List<Long> empIds) {
        if (empIds == null || empIds.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            String inClause = String.join(",", Collections.nCopies(empIds.size(), "?"));
            String sql = "SELECT id, emp_name FROM sys_employee WHERE id IN (" + inClause + ") AND is_deleted = 0";
            List<Long> ids = empIds;
            return jdbcTemplate.query(sql, ids.toArray(), (rs, rowNum) -> {
                Map<Long, String> row = new java.util.HashMap<>();
                row.put(rs.getLong("id"), rs.getString("emp_name"));
                return row;
            }).stream().flatMap(m -> m.entrySet().stream()).collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        } catch (Exception e) {
            log.warn("批量加载员工姓名失败: empIds={}, error={}", empIds, e.getMessage());
            return Collections.emptyMap();
        }
    }

    private Map<Long, String> batchLoadDeptName(List<Long> deptIds) {
        if (deptIds == null || deptIds.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            String inClause = String.join(",", Collections.nCopies(deptIds.size(), "?"));
            String sql = "SELECT id, dept_name FROM sys_department WHERE id IN (" + inClause + ") AND is_deleted = 0";
            List<Long> ids = deptIds;
            return jdbcTemplate.query(sql, ids.toArray(), (rs, rowNum) -> {
                Map<Long, String> row = new java.util.HashMap<>();
                row.put(rs.getLong("id"), rs.getString("dept_name"));
                return row;
            }).stream().flatMap(m -> m.entrySet().stream()).collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        } catch (Exception e) {
            log.warn("批量加载部门名称失败: deptIds={}, error={}", deptIds, e.getMessage());
            return Collections.emptyMap();
        }
    }

    private String loadTenantName(Long tenantId) {
        if (tenantId == null) return null;
        try {
            String sql = "SELECT tenant_name FROM sys_tenant WHERE id = ? AND is_deleted = 0";
            List<String> list = jdbcTemplate.queryForList(sql, String.class, tenantId);
            return list.isEmpty() ? null : list.get(0);
        } catch (Exception e) {
            log.warn("加载租户名称失败: tenantId={}, error={}", tenantId, e.getMessage());
            return null;
        }
    }

    /**
     * 批量加载出差申请地点（travel_apply.travel_addr）。
     * 仅查本租户下的，避免跨租户拉数据。
     */
    private Map<Long, String> batchLoadTravelAddr(List<Long> travelIds, Long tenantId) {
        if (travelIds == null || travelIds.isEmpty() || tenantId == null) {
            return Collections.emptyMap();
        }
        try {
            String inClause = String.join(",", Collections.nCopies(travelIds.size(), "?"));
            String sql = "SELECT id, travel_addr FROM travel_apply " +
                    "WHERE tenant_id = ? AND id IN (" + inClause + ") AND is_deleted = 0";
            Object[] params = Stream.concat(Stream.of(tenantId), travelIds.stream()).toArray();
            return jdbcTemplate.query(sql, params, (rs, rowNum) -> {
                Map<Long, String> row = new java.util.HashMap<>();
                row.put(rs.getLong("id"), rs.getString("travel_addr"));
                return row;
            }).stream().flatMap(m -> m.entrySet().stream()).collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        } catch (Exception e) {
            log.warn("批量加载出差地点失败: travelIds={}, error={}", travelIds, e.getMessage());
            return Collections.emptyMap();
        }
    }

    /**
     * 补齐报销单详情 DTO 的展示字段：
     * <ul>
     *   <li>empName — sys_employee.emp_name</li>
     *   <li>deptName — sys_department.dept_name</li>
     *   <li>关联出差的 travelAddr — travel_apply.travel_addr</li>
     * </ul>
     * 不修改公共的 ExpenseBillService.getBillById 行为，保持其他调用方（员工/部门主管）的语义不变。
     */
    private void enrichBillDTO(ExpenseBillDTO dto) {
        if (dto == null) return;

        // 申请人姓名
        if (dto.getEmpId() != null && (dto.getEmpName() == null || dto.getEmpName().isBlank())) {
            Map<Long, String> m = batchLoadEmpName(Collections.singletonList(dto.getEmpId()));
            dto.setEmpName(m.getOrDefault(dto.getEmpId(), null));
        }
        // 部门名称
        if (dto.getDeptId() != null && (dto.getDeptName() == null || dto.getDeptName().isBlank())) {
            Map<Long, String> m = batchLoadDeptName(Collections.singletonList(dto.getDeptId()));
            dto.setDeptName(m.getOrDefault(dto.getDeptId(), null));
        }
        // 关联出差的出差地点 —— DTO 本身没 travelAddr 字段，前端从关联出差跳转后再展示；
        // 这里仅做日志记录便于排查，后续如前端要在 DTO 中展示可在此处额外注入（如 item.comment 等）。
        // 如后续要在 DTO 上增加 travelAddr，可在 ExpenseBillDTO 中加字段，再在此处赋值。
    }

    private Integer calcTravelDays(java.time.LocalDate start, java.time.LocalDate end) {
        if (start == null || end == null) return null;
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        return days < 0 ? 0 : (int) days;
    }

    private String getTravelStatusName(Integer status) {
        if (status == null) return "";
        for (TravelStatusEnum e : TravelStatusEnum.values()) {
            if (e.getCode() == status) {
                return e.getDesc();
            }
        }
        return "";
    }

    private String getBillStatusName(Integer status) {
        if (status == null) return "";
        for (BillStatusEnum e : BillStatusEnum.values()) {
            if (e.getCode() == status) {
                return e.getDesc();
            }
        }
        return "";
    }
}
