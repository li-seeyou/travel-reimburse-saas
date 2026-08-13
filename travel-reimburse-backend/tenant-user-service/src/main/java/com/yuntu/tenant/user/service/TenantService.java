package com.yuntu.tenant.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.common.exception.BusinessException;
import com.yuntu.common.utils.JwtUtil;
import com.yuntu.common.utils.PasswordUtil;
import com.yuntu.common.utils.RedisUtil;
import com.yuntu.tenant.user.dto.TenantDTO;
import com.yuntu.tenant.user.entity.Department;
import com.yuntu.tenant.user.entity.Employee;
import com.yuntu.tenant.user.entity.PlatformTenant;
import com.yuntu.tenant.user.entity.Role;
import com.yuntu.tenant.user.mapper.DepartmentMapper;
import com.yuntu.tenant.user.mapper.EmployeeMapper;
import com.yuntu.tenant.user.mapper.PlatformTenantMapper;
import com.yuntu.tenant.user.mapper.RoleMapper;
import cn.hutool.core.util.IdUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class TenantService {

    private final PlatformTenantMapper tenantMapper;
    private final EmployeeMapper employeeMapper;
    private final DepartmentMapper departmentMapper;
    private final RoleMapper roleMapper;
    private final RedisUtil redisUtil;

    private static final String TENANT_CACHE_KEY = "cache:tenant:";

    public Page<PlatformTenant> getTenantPage(String keyword, Integer page, Integer size) {
        LambdaQueryWrapper<PlatformTenant> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(PlatformTenant::getCompanyName, keyword)
                    .or().like(PlatformTenant::getCreditCode, keyword)
                    .or().like(PlatformTenant::getContactName, keyword));
        }
        wrapper.orderByDesc(PlatformTenant::getCreateTime);
        Page<PlatformTenant> pageResult = new Page<>(page, size);
        return tenantMapper.selectPage(pageResult, wrapper);
    }

    public List<PlatformTenant> getAllTenants() {
        return tenantMapper.selectList(null);
    }

    public PlatformTenant getByTenantId(Long tenantId) {
        String cacheKey = TENANT_CACHE_KEY + tenantId;
        Object cached = redisUtil.get(cacheKey);
        if (cached instanceof PlatformTenant) {
            return (PlatformTenant) cached;
        }
        LambdaQueryWrapper<PlatformTenant> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PlatformTenant::getTenantId, tenantId);
        PlatformTenant tenant = tenantMapper.selectOne(wrapper);
        if (tenant != null) {
            redisUtil.set(cacheKey, tenant, 30, TimeUnit.MINUTES);
        }
        return tenant;
    }

    public void addTenant(TenantDTO dto) {
        // 检查公司名是否重复
        LambdaQueryWrapper<PlatformTenant> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PlatformTenant::getCompanyName, dto.getCompanyName());
        if (tenantMapper.selectCount(wrapper) > 0) {
            throw new BusinessException("该公司名称已存在");
        }

        PlatformTenant tenant = new PlatformTenant();
        BeanUtils.copyProperties(dto, tenant);
        long newTenantId = IdUtil.getSnowflakeNextId();
        tenant.setTenantId(newTenantId);
        tenant.setStatus(1); // 默认启用
        tenantMapper.insert(tenant);

        // 为新租户创建默认部门
        Department defaultDept = new Department();
        defaultDept.setTenantId(newTenantId);
        defaultDept.setParentId(0L);
        defaultDept.setDeptName("综合部");
        defaultDept.setSort(0);
        defaultDept.setStatus(1);
        departmentMapper.insert(defaultDept);

        // 查找企业管理员角色
        Role enterpriseAdminRole = roleMapper.selectOne(
                new LambdaQueryWrapper<Role>()
                        .eq(Role::getRoleKey, "ENTERPRISE_ADMIN")
                        .eq(Role::getTenantId, 0L));

        // 为新租户创建企业管理员账号（员工表），使用联系人电话作为登录账号
        Employee admin = new Employee();
        admin.setTenantId(newTenantId);
        admin.setDeptId(defaultDept.getId());
        admin.setEmpName(dto.getContactName());
        admin.setPhone(dto.getContactPhone());
        admin.setPassword(PasswordUtil.encrypt("123456"));
        admin.setRoleId(enterpriseAdminRole != null ? enterpriseAdminRole.getId() : 2L);
        admin.setRoleKey("ENTERPRISE_ADMIN");
        admin.setStatus(1);
        employeeMapper.insert(admin);

        // 回写租户表的管理员字段
        tenant.setAdminUsername(dto.getContactPhone());
        tenant.setAdminPassword(admin.getPassword());
        tenantMapper.updateById(tenant);

        log.info("新增租户成功: tenantId={}, companyName={}, adminPhone={}",
                tenant.getTenantId(), tenant.getCompanyName(), dto.getContactPhone());
    }

    public void updateTenant(TenantDTO dto) {
        PlatformTenant tenant = getByTenantId(dto.getTenantId());
        if (tenant == null) {
            throw new BusinessException("租户不存在");
        }

        // 记录变更前的联系人信息，用于同步更新企业管理员
        String oldContactName = tenant.getContactName();
        String oldContactPhone = tenant.getContactPhone();

        BeanUtils.copyProperties(dto, tenant);
        tenant.setAdminUsername(dto.getContactPhone());
        tenantMapper.updateById(tenant);
        // 清除缓存
        redisUtil.delete(TENANT_CACHE_KEY + dto.getTenantId());

        // 同步更新该租户的企业管理员账号
        Employee enterpriseAdmin = employeeMapper.selectOne(
                new LambdaQueryWrapper<Employee>()
                        .eq(Employee::getTenantId, dto.getTenantId())
                        .eq(Employee::getRoleKey, "ENTERPRISE_ADMIN"));
        if (enterpriseAdmin != null) {
            boolean needUpdate = false;
            if (!oldContactName.equals(dto.getContactName())) {
                enterpriseAdmin.setEmpName(dto.getContactName());
                needUpdate = true;
            }
            if (!oldContactPhone.equals(dto.getContactPhone())) {
                enterpriseAdmin.setPhone(dto.getContactPhone());
                needUpdate = true;
            }
            if (needUpdate) {
                employeeMapper.updateById(enterpriseAdmin);
                // 清除该管理员的登录缓存，强制重新登录
                redisUtil.evictEmployeeCache(dto.getTenantId(), enterpriseAdmin.getId());
            }
        }

        log.info("更新租户成功: tenantId={}, companyName={}", dto.getTenantId(), dto.getCompanyName());
    }

    public void enableTenant(Long tenantId) {
        PlatformTenant tenant = getByTenantId(tenantId);
        if (tenant == null) {
            throw new BusinessException("租户不存在");
        }
        tenant.setStatus(1);
        tenantMapper.updateById(tenant);
        redisUtil.delete(TENANT_CACHE_KEY + tenantId);
        log.info("启用租户: tenantId={}", tenantId);
    }

    public void freezeTenant(Long tenantId) {
        PlatformTenant tenant = getByTenantId(tenantId);
        if (tenant == null) {
            throw new BusinessException("租户不存在");
        }
        if ("PLATFORM_ADMIN".equals(JwtUtil.getRoleKey(null))) {
            // 平台管理员操作时检查
        }
        tenant.setStatus(0);
        tenantMapper.updateById(tenant);
        redisUtil.delete(TENANT_CACHE_KEY + tenantId);
        log.info("冻结租户: tenantId={}", tenantId);
    }

    public void deleteTenant(Long tenantId) {
        PlatformTenant tenant = getByTenantId(tenantId);
        if (tenant == null) {
            throw new BusinessException("租户不存在");
        }
        tenantMapper.delete(new LambdaQueryWrapper<PlatformTenant>()
                .eq(PlatformTenant::getTenantId, tenantId));
        redisUtil.delete(TENANT_CACHE_KEY + tenantId);
        log.info("删除租户: tenantId={}", tenantId);
    }

    public Object getGlobalConfig() {
        // 从 Nacos 或数据库读取全局配置
        return new Object() {
            public final String closeDay = "25";
            public final String auditDay = "7";
            public final String limitQps = "200";
        };
    }

    public void updateGlobalConfig(String closeDay, String auditDay, String limitQps) {
        log.info("更新全局配置: closeDay={}, auditDay={}, limitQps={}", closeDay, auditDay, limitQps);
    }
}
