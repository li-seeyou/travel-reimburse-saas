package com.yuntu.tenant.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.common.exception.BusinessException;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.common.utils.RedisUtil;
import com.yuntu.tenant.user.dto.DepartmentDTO;
import com.yuntu.tenant.user.entity.Department;
import com.yuntu.tenant.user.entity.Employee;
import com.yuntu.tenant.user.mapper.DepartmentMapper;
import com.yuntu.tenant.user.mapper.EmployeeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DepartmentService {

    private final RedisUtil redisUtil;
    private final DepartmentMapper departmentMapper;
    private final EmployeeMapper employeeMapper;

    public Page<Department> getDepartmentPage(Long tenantId, String keyword, Integer page, Integer size) {
        LambdaQueryWrapper<Department> wrapper = new LambdaQueryWrapper<>();
        if (tenantId != null) {
            wrapper.eq(Department::getTenantId, tenantId);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(Department::getDeptName, keyword);
        }
        wrapper.orderByAsc(Department::getSort);

        Page<Department> pageResult = new Page<>(page, size);
        return departmentMapper.selectPage(pageResult, wrapper);
    }

    public List<DepartmentDTO> getDepartmentTree(Long tenantId) {
        if (tenantId == null) {
            tenantId = LoginUserContext.getTenantId();
        }
        if (tenantId == null) {
            tenantId = 1L;
        }

        String cacheKey = "cache:dept:tree:" + tenantId;
        Object cached = redisUtil.get(cacheKey);
        if (cached instanceof List) return (List<DepartmentDTO>) cached;

        LambdaQueryWrapper<Department> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Department::getTenantId, tenantId);
        wrapper.eq(Department::getStatus, 1);
        wrapper.orderByAsc(Department::getSort);

        List<Department> allDepts = departmentMapper.selectList(wrapper);
        List<DepartmentDTO> tree = buildTree(allDepts);
        redisUtil.set(cacheKey, tree, 10, java.util.concurrent.TimeUnit.MINUTES);
        return tree;
    }

    private List<DepartmentDTO> buildTree(List<Department> departments) {
        List<DepartmentDTO> result = new ArrayList<>();
        for (Department dept : departments) {
            if (dept.getParentId() == null || dept.getParentId() == 0) {
                DepartmentDTO dto = toDTO(dept, departments);
                result.add(dto);
            }
        }
        return result;
    }

    private List<DepartmentDTO> getChildren(Long parentId, List<Department> departments) {
        List<DepartmentDTO> children = new ArrayList<>();
        for (Department dept : departments) {
            if (parentId.equals(dept.getParentId())) {
                DepartmentDTO dto = toDTO(dept, departments);
                children.add(dto);
            }
        }
        return children;
    }

    private DepartmentDTO toDTO(Department dept, List<Department> departments) {
        DepartmentDTO dto = new DepartmentDTO();
        BeanUtils.copyProperties(dept, dto);
        dto.setDeptName(dept.getDeptName());
        dto.setChildren(getChildren(dept.getId(), departments));
        // 查询该部门的部门主管
        Employee manager = employeeMapper.selectOne(
                new LambdaQueryWrapper<Employee>()
                        .eq(Employee::getDeptId, dept.getId())
                        .eq(Employee::getRoleKey, "DEPT_MANAGER")
                        .eq(Employee::getStatus, 1)
                        .last("LIMIT 1"));
        dto.setDeptManagerName(manager != null ? manager.getEmpName() : null);
        return dto;
    }

    public void addDepartment(DepartmentDTO dto) {
        Department department = new Department();
        BeanUtils.copyProperties(dto, department);
        department.setDeptName(dto.getDeptName());
        department.setTenantId(LoginUserContext.getTenantId() != null ? LoginUserContext.getTenantId() : 1L);
        departmentMapper.insert(department);
        redisUtil.delete("cache:dept:tree:" + department.getTenantId());
    }

    public void updateDepartment(DepartmentDTO dto) {
        Department department = new Department();
        BeanUtils.copyProperties(dto, department);
        department.setDeptName(dto.getDeptName());
        departmentMapper.updateById(department);
        redisUtil.delete("cache:dept:tree:" + LoginUserContext.getTenantId());
    }

    public void deleteDepartment(Long id) {
        // 检查是否有子部门
        LambdaQueryWrapper<Department> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Department::getParentId, id);
        Long count = departmentMapper.selectCount(wrapper);
        if (count > 0) {
            throw new BusinessException("请先删除子部门");
        }
        departmentMapper.deleteById(id);
        redisUtil.delete("cache:dept:tree:" + LoginUserContext.getTenantId());
    }
}
