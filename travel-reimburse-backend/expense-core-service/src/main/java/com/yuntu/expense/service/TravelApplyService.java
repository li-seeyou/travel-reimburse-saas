package com.yuntu.expense.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.common.enums.TravelStatusEnum;
import com.yuntu.common.exception.BusinessException;
import com.yuntu.common.security.TenantSecurity;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.expense.dto.TravelApplyDTO;
import com.yuntu.expense.entity.AuditRecord;
import com.yuntu.expense.entity.TravelApply;
import com.yuntu.expense.mapper.AuditRecordMapper;
import com.yuntu.expense.mapper.TravelApplyMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class TravelApplyService {

    private final TravelApplyMapper travelApplyMapper;
    private final AuditRecordMapper auditRecordMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Page<TravelApply> getTravelPage(Long tenantId, Integer status, Integer page, Integer size) {
        LambdaQueryWrapper<TravelApply> wrapper = new LambdaQueryWrapper<>();
        // 强制使用上下文的 tenantId 和 empId，防止参数注入
        Long safeTenantId = TenantSecurity.resolveTenantId(tenantId);
        wrapper.eq(TravelApply::getTenantId, safeTenantId);
        // 所有用户都只看自己的出差申请
        Long empId = LoginUserContext.getEmpId();
        wrapper.eq(TravelApply::getEmpId, empId);
        if (status != null) {
            wrapper.eq(TravelApply::getStatus, status);
        }
        wrapper.orderByDesc(TravelApply::getCreateTime);

        Page<TravelApply> pageResult = new Page<>(page, size);
        return travelApplyMapper.selectPage(pageResult, wrapper);
    }

    public TravelApplyDTO getTravelById(Long id) {
        TravelApply travel = travelApplyMapper.selectById(id);
        if (travel == null) {
            throw new BusinessException("出差申请不存在");
        }
        // 租户+角色校验，防止跨租户/跨用户访问
        TenantSecurity.validateRecordAccess(travel.getTenantId(), travel.getEmpId());
        TravelApplyDTO dto = new TravelApplyDTO();
        BeanUtils.copyProperties(travel, dto);
        dto.setStatusName(getStatusName(travel.getStatus()));
        // 父类 BaseEntity.createTime 不会由 Spring BeanUtils 自动复制父类字段，需手动赋值
        dto.setCreateTime(travel.getCreateTime());
        dto.setTenantId(travel.getTenantId());
        // 补齐 empName / deptName / tenantName（来自 sys_employee / sys_department / sys_tenant 表）
        enrichTravelDTO(dto);
        return dto;
    }

    /**
     * 补齐出差申请 DTO 的申请人 / 部门名称。
     * TravelApply 实体未持久化冗余名称字段，BeanUtils.copyProperties 不会自动填 empName/deptName，
     * 这里查一次 sys_employee / sys_department 注入到 DTO。
     */
    private void enrichTravelDTO(TravelApplyDTO dto) {
        if (dto == null) return;
        try {
            if (dto.getEmpId() != null && (dto.getEmpName() == null || dto.getEmpName().isBlank())) {
                var rs = jdbcTemplate.queryForRowSet(
                        "SELECT emp_name FROM sys_employee WHERE id = ? AND is_deleted = 0",
                        dto.getEmpId());
                if (rs.next()) {
                    dto.setEmpName(rs.getString("emp_name"));
                }
            }
            if (dto.getDeptId() != null && (dto.getDeptName() == null || dto.getDeptName().isBlank())) {
                var rs = jdbcTemplate.queryForRowSet(
                        "SELECT dept_name FROM sys_department WHERE id = ? AND is_deleted = 0",
                        dto.getDeptId());
                if (rs.next()) {
                    dto.setDeptName(rs.getString("dept_name"));
                }
            }
            // 补 tenantName
            if (dto.getTenantId() != null && (dto.getTenantName() == null || dto.getTenantName().isBlank())) {
                var rs = jdbcTemplate.queryForRowSet(
                        "SELECT tenant_name FROM sys_tenant WHERE id = ? AND is_deleted = 0",
                        dto.getTenantId());
                if (rs.next()) {
                    dto.setTenantName(rs.getString("tenant_name"));
                }
            }
        } catch (Exception e) {
            log.warn("补齐出差申请展示字段失败: id={}, error={}", dto.getId(), e.getMessage());
        }
    }

    public Long addTravel(TravelApplyDTO dto) {
        TravelApply travel = new TravelApply();
        BeanUtils.copyProperties(dto, travel);
        travel.setStatus(TravelStatusEnum.DRAFT.getCode());
        travel.setTenantId(LoginUserContext.getTenantId());
        travel.setEmpId(LoginUserContext.getEmpId());
        travel.setDeptId(LoginUserContext.getDeptId() != null ? LoginUserContext.getDeptId() : 1L);
        travelApplyMapper.insert(travel);
        return travel.getId();
    }

    public void updateTravel(TravelApplyDTO dto) {
        TravelApply travel = travelApplyMapper.selectById(dto.getId());
        if (travel == null) {
            throw new BusinessException("出差申请不存在");
        }
        if (!travel.getEmpId().equals(LoginUserContext.getEmpId())) {
            throw new BusinessException("只能修改自己的出差申请");
        }
        if (travel.getStatus() != TravelStatusEnum.DRAFT.getCode()) {
            throw new BusinessException("只有草稿状态可以修改");
        }
        BeanUtils.copyProperties(dto, travel);
        travel.setStatus(TravelStatusEnum.DRAFT.getCode());
        travelApplyMapper.updateById(travel);
    }

    public void deleteTravel(Long id) {
        TravelApply travel = travelApplyMapper.selectById(id);
        if (travel == null) {
            throw new BusinessException("出差申请不存在");
        }
        if (!travel.getEmpId().equals(LoginUserContext.getEmpId())) {
            throw new BusinessException("只能删除自己的出差申请");
        }
        if (travel.getStatus() != TravelStatusEnum.DRAFT.getCode()) {
            throw new BusinessException("只有草稿状态可以删除");
        }
        travelApplyMapper.deleteById(id);
    }

    @Transactional
    public void withdrawTravel(Long id) {
        TravelApply travel = travelApplyMapper.selectById(id);
        if (travel == null) {
            throw new BusinessException("出差申请不存在");
        }
        // 仅提交人可以撤回
        if (!travel.getEmpId().equals(LoginUserContext.getEmpId())) {
            throw new BusinessException(403, "非提交人无权撤回此单据");
        }
        if (travel.getStatus() != TravelStatusEnum.APPROVAL.getCode()) {
            throw new BusinessException("只有审批中的申请可以撤回");
        }
        travel.setStatus(TravelStatusEnum.DRAFT.getCode());
        travelApplyMapper.updateById(travel);

        // 删除关联的待审批记录
        LambdaQueryWrapper<AuditRecord> auditWrapper = new LambdaQueryWrapper<>();
        auditWrapper.eq(AuditRecord::getTravelId, id)
                     .isNull(AuditRecord::getAuditResult);
        auditRecordMapper.delete(auditWrapper);
    }

    @Transactional
    public void submitTravel(Long id) {
        TravelApply travel = travelApplyMapper.selectById(id);
        if (travel == null) {
            throw new BusinessException("出差申请不存在");
        }
        // 仅提交人可以提交
        if (!travel.getEmpId().equals(LoginUserContext.getEmpId())) {
            throw new BusinessException(403, "非提交人无权提交此单据");
        }
        if (travel.getStatus() != TravelStatusEnum.DRAFT.getCode()) {
            throw new BusinessException("只有草稿状态可以提交");
        }
        travel.setStatus(TravelStatusEnum.APPROVAL.getCode());
        travelApplyMapper.updateById(travel);

        // 查询出差人所在部门的主管和部门名称
        Long managerId = null;
        String managerName = null;
        String deptName = null;
        try {
            String sql = "SELECT d.dept_name, m.id AS manager_id, m.emp_name AS manager_name " +
                    "FROM sys_department d " +
                    "LEFT JOIN sys_employee m ON m.tenant_id = d.tenant_id AND m.dept_id = d.id AND m.role_key = 'DEPT_MANAGER' AND m.status = 1 " +
                    "WHERE d.tenant_id = ? AND d.id = ? LIMIT 1";
            var rs = jdbcTemplate.queryForRowSet(sql, travel.getTenantId(), travel.getDeptId());
            if (rs.next()) {
                deptName = rs.getString("dept_name");
                managerId = rs.getObject("manager_id") != null ? rs.getLong("manager_id") : null;
                managerName = rs.getString("manager_name");
            }
        } catch (Exception e) {
            log.warn("查询部门主管或部门名称失败: deptId={}, error={}", travel.getDeptId(), e.getMessage());
        }

        // 创建审批记录
        LoginUserContext.LoginUser user = LoginUserContext.getUser();
        AuditRecord auditRecord = new AuditRecord();
        auditRecord.setTravelId(travel.getId());
        auditRecord.setBizType(2); // 出差申请
        auditRecord.setBillNo("TRV-" + travel.getId());
        auditRecord.setEmpName(user != null ? user.getEmpName() : "");
        auditRecord.setDeptName(deptName);
        auditRecord.setTotalAmount(travel.getEstimateAmount());
        auditRecord.setTravelAddr(travel.getTravelAddr());
        auditRecord.setTenantId(travel.getTenantId());
        auditRecord.setDeptId(travel.getDeptId());
        auditRecord.setAuditLevel(1); // 默认部门主管审批
        auditRecord.setAuditEmpId(managerId);
        auditRecord.setAuditEmpName(managerName);
        auditRecordMapper.insert(auditRecord);
    }

    private String getStatusName(Integer status) {
        if (status == null) return "";
        for (TravelStatusEnum e : TravelStatusEnum.values()) {
            if (e.getCode() == status) {
                return e.getDesc();
            }
        }
        return "";
    }
}
