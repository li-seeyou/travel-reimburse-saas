package com.yuntu.tenant.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.common.exception.BusinessException;
import com.yuntu.common.utils.*;
import com.yuntu.tenant.user.dto.EmployeeDTO;
import com.yuntu.tenant.user.dto.LoginDTO;
import com.yuntu.tenant.user.dto.MenuDTO;
import com.yuntu.tenant.user.dto.UserInfoDTO;
import com.yuntu.tenant.user.entity.Department;
import com.yuntu.tenant.user.entity.Employee;
import com.yuntu.tenant.user.entity.PlatformTenant;
import com.yuntu.tenant.user.entity.Role;
import com.yuntu.tenant.user.mapper.DepartmentMapper;
import com.yuntu.tenant.user.mapper.EmployeeMapper;
import com.yuntu.tenant.user.mapper.PlatformTenantMapper;
import com.yuntu.tenant.user.mapper.RoleMapper;
import com.yuntu.tenant.user.vo.EmployeeVO;
import com.yuntu.tenant.user.vo.LoginVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmployeeService {

    private final EmployeeMapper employeeMapper;
    private final DepartmentMapper departmentMapper;
    private final RoleMapper roleMapper;
    private final PlatformTenantMapper tenantMapper;
    private final RedisUtil redisUtil;

    @Value("${jwt.secret:yunTuZhiBao2026TravelReimburseSaaSPlatformSecretKey}")
    private String jwtSecret;

    @Value("${jwt.expire-time:43200000}")
    private Long jwtExpireTime;

    public LoginVO login(LoginDTO dto) {
        log.info("登录请求: username={}", dto.getUsername());

        // 1. 查询员工
        LambdaQueryWrapper<Employee> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Employee::getPhone, dto.getUsername());
        Employee employee = employeeMapper.selectOne(wrapper);

        if (employee == null) {
            throw new BusinessException("用户不存在");
        }

        if (employee.getStatus() == 0) {
            throw new BusinessException("账号已被禁用");
        }

        // 2. 验证密码（支持 BCrypt 和 MD5 两种格式）
        if (!PasswordUtil.verify(dto.getPassword(), employee.getPassword())) {
            throw new BusinessException("密码错误");
        }

        // 3. 获取角色信息
        Role role = roleMapper.selectById(employee.getRoleId());
        String roleName = role != null ? role.getRoleName() : "";
        String roleKey = role != null ? role.getRoleKey() : "";

        if (roleKey == null || roleKey.isEmpty()) {
            log.error("登录失败：用户角色未配置, empId={}, phone={}", employee.getId(), dto.getUsername());
            throw new BusinessException("用户角色未配置，请联系管理员");
        }

        // 4. 获取租户名称
        String tenantName = "";
        if (employee.getTenantId() != null && employee.getTenantId() > 0) {
            PlatformTenant tenant = tenantMapper.selectOne(
                    new LambdaQueryWrapper<PlatformTenant>()
                            .eq(PlatformTenant::getTenantId, employee.getTenantId()));
            if (tenant != null) {
                tenantName = tenant.getCompanyName();
            }
        }

        // 5. 生成 JWT Token
        String token = JwtUtil.generateToken(
                employee.getId(),
                employee.getTenantId(),
                tenantName,
                employee.getEmpName(),
                employee.getPhone(),
                roleKey,
                roleName,
                employee.getDeptId()
        );

        // 6. 缓存登录信息到 Redis（7天过期）
        String loginCacheKey = "login:emp:" + employee.getId();
        redisUtil.set(loginCacheKey, token, 7, java.util.concurrent.TimeUnit.DAYS);

        // 7. 构建返回结果
        LoginVO.UserInfoVO userInfoVO = new LoginVO.UserInfoVO();
        userInfoVO.setEmpId(employee.getId());
        userInfoVO.setTenantId(employee.getTenantId());
        userInfoVO.setTenantName(tenantName);
        userInfoVO.setEmpName(employee.getEmpName());
        userInfoVO.setPhone(employee.getPhone());
        userInfoVO.setAvatar(employee.getAvatar());
        userInfoVO.setRoleKey(roleKey);
        userInfoVO.setRoleName(roleName);
        userInfoVO.setDeptId(employee.getDeptId());
        userInfoVO.setMenus(getMenusByRole(roleKey));

        log.info("登录成功: empId={}, tenantId={}, roleKey={}", employee.getId(), employee.getTenantId(), roleKey);
        return new LoginVO(token, userInfoVO);
    }

    public UserInfoDTO getUserInfo() {
        Long empId = LoginUserContext.getEmpId();
        if (empId == null) {
            throw new BusinessException(401, "用户未登录");
        }

        // 优先从 Redis 缓存读取
        String cacheKey = "cache:userinfo:" + empId;
        Object cached = redisUtil.get(cacheKey);
        if (cached instanceof UserInfoDTO) {
            return (UserInfoDTO) cached;
        }

        Employee employee = employeeMapper.selectById(empId);
        if (employee == null) {
            throw new BusinessException("用户不存在");
        }

        Role role = roleMapper.selectById(employee.getRoleId());

        String tenantName = "";
        if (employee.getTenantId() != null && employee.getTenantId() > 0) {
            PlatformTenant tenant = tenantMapper.selectOne(
                    new LambdaQueryWrapper<PlatformTenant>()
                            .eq(PlatformTenant::getTenantId, employee.getTenantId()));
            if (tenant != null) {
                tenantName = tenant.getCompanyName();
            }
        }

        UserInfoDTO dto = new UserInfoDTO();
        dto.setEmpId(employee.getId());
        dto.setTenantId(employee.getTenantId());
        dto.setTenantName(tenantName);
        dto.setEmpName(employee.getEmpName());
        dto.setPhone(employee.getPhone());
        dto.setAvatar(employee.getAvatar());
        dto.setRoleKey(employee.getRoleKey());
        dto.setRoleName(role != null ? role.getRoleName() : "");
        dto.setBankCardNo(employee.getBankCardNo());
        dto.setBankName(employee.getBankName());
        dto.setMenus(getMenusByRole(employee.getRoleKey()));

        // 写入缓存，TTL 2 分钟
        redisUtil.set(cacheKey, dto, 2, java.util.concurrent.TimeUnit.MINUTES);
        return dto;
    }

    /**
     * 根据角色生成菜单树（与前端路由保持一致）
     */
    public List<MenuDTO> getMenusByRole(String roleKey) {
        List<MenuDTO> menus = new ArrayList<>();

        if (!StringUtils.hasText(roleKey)) {
            return menus;
        }

        // 首页 - 所有角色可见
        menus.add(createMenu(1L, 0L, "首页", "/home", "HomeFilled", 1, 0));

        switch (roleKey) {
            case "PLATFORM_ADMIN" -> {
                // 平台超级管理员
                menus.add(createMenu(2L, 0L, "系统管理", "/system", "Setting", 1, 1));
                menus.add(createMenu(21L, 2L, "租户管理", "/system/tenant", "OfficeBuilding", 1, 0));
                menus.add(createMenu(22L, 2L, "参数配置", "/system/parameter", "Tools", 1, 1));
                menus.add(createMenu(23L, 2L, "运维管控", "/system/operation", "Monitor", 1, 2));
                menus.add(createMenu(8L, 0L, "系统设置", "/settings", "Tools", 1, 7));
                menus.add(createMenu(81L, 8L, "权限菜单", "/settings/permission", "Key", 1, 0));
            }
            case "ENTERPRISE_ADMIN" -> {
                // 企业管理员
                menus.add(createMenu(3L, 0L, "企业管理", "/enterprise", "OfficeBuilding", 1, 2));
                menus.add(createMenu(31L, 3L, "部门管理", "/enterprise/department", "Grid", 1, 0));
                menus.add(createMenu(32L, 3L, "预算管理", "/enterprise/budget", "Coin", 1, 1));
                menus.add(createMenu(33L, 3L, "员工管理", "/enterprise/employee", "User", 1, 2));
                menus.add(createMenu(34L, 3L, "审批规则", "/enterprise/approvalRule", "SetUp", 1, 3));
            }
            case "DEPT_MANAGER" -> {
                // 部门主管
                menus.add(createMenu(3L, 0L, "部门管理", "/dept", "User", 1, 2));
                menus.add(createMenu(31L, 3L, "员工管理", "/dept/employee", "User", 1, 0));
                menus.add(createMenu(4L, 0L, "出差管理", "/travel", "Promotion", 1, 3));
                menus.add(createMenu(41L, 4L, "出差申请", "/travel/apply", "Promotion", 1, 0));
                menus.add(createMenu(5L, 0L, "报销管理", "/expense", "Document", 1, 4));
                menus.add(createMenu(51L, 5L, "报销单管理", "/expense/bill", "Document", 1, 0));
                menus.add(createMenu(52L, 5L, "发票管理", "/expense/invoice", "Tickets", 1, 1));
            }
            case "EMPLOYEE" -> {
                // 普通员工
                menus.add(createMenu(4L, 0L, "出差管理", "/travel", "Promotion", 1, 3));
                menus.add(createMenu(41L, 4L, "出差申请", "/travel/apply", "Promotion", 1, 0));
                menus.add(createMenu(5L, 0L, "报销管理", "/expense", "Document", 1, 4));
                menus.add(createMenu(51L, 5L, "报销单管理", "/expense/bill", "Document", 1, 0));
            }
            case "FINANCE" -> {
                // 企业财务
                menus.add(createMenu(4L, 0L, "出差管理", "/travel", "Promotion", 1, 3));
                menus.add(createMenu(41L, 4L, "出差申请", "/travel/apply", "Promotion", 1, 0));
                menus.add(createMenu(5L, 0L, "报销管理", "/expense", "Document", 1, 4));
                menus.add(createMenu(51L, 5L, "报销单管理", "/expense/bill", "Document", 1, 0));
                menus.add(createMenu(52L, 5L, "发票管理", "/expense/invoice", "Tickets", 1, 1));
                menus.add(createMenu(7L, 0L, "财务管理", "/finance", "Money", 1, 6));
                menus.add(createMenu(71L, 7L, "付款管理", "/finance/payment", "Wallet", 1, 0));
                menus.add(createMenu(72L, 7L, "对账管理", "/finance/reconciliation", "TrendCharts", 1, 1));
                menus.add(createMenu(73L, 7L, "报表导出", "/finance/report", "DataLine", 1, 2));
            }
        }

        // 构建父子关系
        return buildMenuTree(menus, 0L);
    }

    private List<MenuDTO> buildMenuTree(List<MenuDTO> flatMenus, Long parentId) {
        List<MenuDTO> result = new ArrayList<>();
        for (MenuDTO menu : flatMenus) {
            if (menu.getParentId().equals(parentId)) {
                menu.setChildren(buildMenuTree(flatMenus, menu.getId()));
                result.add(menu);
            }
        }
        return result;
    }

    private MenuDTO createMenu(Long id, Long parentId, String name, String path, String icon, Integer type, Integer sort) {
        MenuDTO menu = new MenuDTO();
        menu.setId(id);
        menu.setParentId(parentId);
        menu.setName(name);
        menu.setPath(path);
        menu.setIcon(icon);
        menu.setType(type);
        menu.setSort(sort);
        return menu;
    }

    public Page<EmployeeVO> getEmployeePage(Long tenantId, String keyword, Long deptId, Integer status, Integer page, Integer size) {
        Page<Employee> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<Employee> wrapper = new LambdaQueryWrapper<>();
        if (tenantId != null && tenantId > 0) {
            wrapper.eq(Employee::getTenantId, tenantId);
        } else {
            wrapper.eq(Employee::getTenantId, LoginUserContext.getTenantId() != null ? LoginUserContext.getTenantId() : 1L);
        }
        // 部门主管只看自己部门
        String roleKey = LoginUserContext.getRoleKey();
        if ("DEPT_MANAGER".equals(roleKey)) {
            wrapper.eq(Employee::getDeptId, LoginUserContext.getDeptId());
        } else if (deptId != null) {
            wrapper.eq(Employee::getDeptId, deptId);
        }
        if (status != null) {
            wrapper.eq(Employee::getStatus, status);
        }
        // 企业管理页不显示平台管理员、企业管理员本人也不应出现在员工列表里
        wrapper.ne(Employee::getRoleKey, "PLATFORM_ADMIN");
        wrapper.ne(Employee::getRoleKey, "ENTERPRISE_ADMIN");
        if (keyword != null && !keyword.trim().isEmpty()) {
            wrapper.and(w -> w.like(Employee::getEmpName, keyword)
                    .or().like(Employee::getPhone, keyword)
                    .or().like(Employee::getBankCardNo, keyword)
                    .or().like(Employee::getBankName, keyword));
        }
        wrapper.orderByDesc(Employee::getCreateTime);

        IPage<Employee> mpPage = employeeMapper.selectPage(pageParam, wrapper);
        List<Employee> records = mpPage.getRecords();

        List<EmployeeVO> voList = records.stream().map(e -> {
            EmployeeVO vo = new EmployeeVO();
            vo.setId(e.getId());
            vo.setTenantId(e.getTenantId());
            vo.setDeptId(e.getDeptId());
            vo.setEmpName(e.getEmpName());
            vo.setPhone(e.getPhone());
            vo.setRoleKey(e.getRoleKey());
            vo.setAvatar(e.getAvatar());
            vo.setBankCardNo(e.getBankCardNo());
            vo.setBankName(e.getBankName());
            vo.setStatus(e.getStatus());
            vo.setCreateTime(e.getCreateTime());
            vo.setUpdateTime(e.getUpdateTime());
            if (e.getDeptId() != null) {
                Department dept = departmentMapper.selectById(e.getDeptId());
                if (dept != null) {
                    vo.setDeptName(dept.getDeptName());
                    // 查询本部门的部门主管姓名
                    Employee manager = employeeMapper.selectOne(
                            new LambdaQueryWrapper<Employee>()
                                    .eq(Employee::getDeptId, e.getDeptId())
                                    .eq(Employee::getRoleKey, "DEPT_MANAGER")
                                    .last("LIMIT 1"));
                    if (manager != null) {
                        vo.setDeptManagerName(manager.getEmpName());
                    }
                }
            }
            return vo;
        }).collect(Collectors.toList());

        Page<EmployeeVO> result = new Page<>(mpPage.getCurrent(), mpPage.getSize(), mpPage.getTotal());
        result.setRecords(voList);
        return result;
    }

    public void addEmployee(EmployeeDTO dto) {
        // 检查手机号是否已注册
        Long tenantId = LoginUserContext.getTenantId();
        if (tenantId == null || tenantId == 0) {
            tenantId = 1L;
        }

        // 部门主管只能在自己部门下创建员工
        if ("DEPT_MANAGER".equals(LoginUserContext.getRoleKey())) {
            dto.setDeptId(LoginUserContext.getDeptId());
        }

        LambdaQueryWrapper<Employee> phoneCheck = new LambdaQueryWrapper<>();
        phoneCheck.eq(Employee::getTenantId, tenantId)
                  .eq(Employee::getPhone, dto.getPhone());
        if (employeeMapper.selectCount(phoneCheck) > 0) {
            throw new BusinessException("该手机号已被注册");
        }

        Employee employee = new Employee();
        org.springframework.beans.BeanUtils.copyProperties(dto, employee);
        employee.setPassword(PasswordUtil.encrypt("123456")); // 默认密码
        employee.setTenantId(tenantId);

        // 部门主管只能创建本部门普通员工（忽略传入角色，防越权）
        Long roleId = dto.getRoleId();
        if ("DEPT_MANAGER".equals(LoginUserContext.getRoleKey())) {
            roleId = null;
        }

        // 设置角色信息：未指定角色时默认为普通员工（部门主管表单无角色选择）
        Role role;
        if (roleId != null) {
            role = roleMapper.selectById(roleId);
            if (role == null) {
                throw new BusinessException("指定角色不存在");
            }
        } else {
            LambdaQueryWrapper<Role> defaultRoleQuery = new LambdaQueryWrapper<>();
            defaultRoleQuery.eq(Role::getRoleKey, "EMPLOYEE").last("LIMIT 1");
            role = roleMapper.selectOne(defaultRoleQuery);
            if (role == null) {
                throw new BusinessException("系统缺少默认员工角色，请联系平台管理员");
            }
        }
        employee.setRoleId(role.getId());
        employee.setRoleKey(role.getRoleKey());

        employeeMapper.insert(employee);
        // 清除部门树缓存（新员工可能是部门主管）
        redisUtil.delete("cache:dept:tree:" + employee.getTenantId());
        log.info("新增员工: empName={}, phone={}, roleKey={}",
                employee.getEmpName(), employee.getPhone(), employee.getRoleKey());
    }

    public void updateEmployee(EmployeeDTO dto) {
        Employee employee = employeeMapper.selectById(dto.getId());
        if (employee == null) {
            throw new BusinessException("员工不存在");
        }
        // 部门主管只能操作本部门员工
        if ("DEPT_MANAGER".equals(LoginUserContext.getRoleKey())
                && !LoginUserContext.getDeptId().equals(employee.getDeptId())) {
            throw new BusinessException(403, "无权操作其他部门员工");
        }
        org.springframework.beans.BeanUtils.copyProperties(dto, employee);

        // 如果改了角色，同步更新 roleKey
        if (dto.getRoleId() != null) {
            Role role = roleMapper.selectById(dto.getRoleId());
            if (role != null) {
                employee.setRoleKey(role.getRoleKey());
            }
        }

        employeeMapper.updateById(employee);
        // 清除缓存
        evictUserCaches(employee.getId());
        log.info("更新员工: empId={}", dto.getId());
    }

    public void deleteEmployee(Long id) {
        Employee employee = employeeMapper.selectById(id);
        if (employee == null) {
            throw new BusinessException("员工不存在");
        }
        if ("DEPT_MANAGER".equals(LoginUserContext.getRoleKey())
                && !LoginUserContext.getDeptId().equals(employee.getDeptId())) {
            throw new BusinessException(403, "无权操作其他部门员工");
        }
        employeeMapper.deleteById(id);
        evictUserCaches(id);
    }

    public void resetPassword(Long id) {
        Employee employee = employeeMapper.selectById(id);
        if (employee == null) {
            throw new BusinessException("员工不存在");
        }
        employee.setPassword(PasswordUtil.encrypt("123456"));
        employeeMapper.updateById(employee);
        log.info("重置密码: empId={}", id);
    }

    public void toggleStatus(Long id, Integer status) {
        Employee existing = employeeMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException("员工不存在");
        }
        if ("DEPT_MANAGER".equals(LoginUserContext.getRoleKey())
                && !LoginUserContext.getDeptId().equals(existing.getDeptId())) {
            throw new BusinessException(403, "无权操作其他部门员工");
        }
        Employee employee = new Employee();
        employee.setId(id);
        employee.setStatus(status);
        employeeMapper.updateById(employee);
        evictUserCaches(id);
        log.info("切换员工状态: empId={}, status={}", id, status);
    }

    public Long countByDeptId(Long deptId) {
        LambdaQueryWrapper<Employee> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Employee::getDeptId, deptId);
        return employeeMapper.selectCount(wrapper);
    }

    public Employee getByEmpId(Long empId) {
        return employeeMapper.selectById(empId);
    }

    /**
     * 修改当前用户密码
     */
    public void changePassword(Long empId, String oldPassword, String newPassword) {
        Employee employee = employeeMapper.selectById(empId);
        if (employee == null) {
            throw new BusinessException("用户不存在");
        }

        // 验证旧密码
        if (!PasswordUtil.verify(oldPassword, employee.getPassword())) {
            throw new BusinessException("原密码错误");
        }

        // 更新密码
        employee.setPassword(PasswordUtil.encrypt(newPassword));
        employeeMapper.updateById(employee);

        // 清除登录缓存，强制重新登录
        String loginCacheKey = "login:emp:" + empId;
        redisUtil.delete(loginCacheKey);

        log.info("密码修改成功: empId={}", empId);
    }

    /**
     * 更新个人资料
     */
    public void updateProfile(Long empId, String empName, String avatar,
                              String phone, String bankCardNo, String bankName) {
        if (empId == null) {
            throw new BusinessException("用户不存在");
        }

        Employee employee = employeeMapper.selectById(empId);
        if (employee == null) {
            throw new BusinessException("用户不存在");
        }

        if (empName != null && !empName.isBlank()) {
            employee.setEmpName(empName.trim());
        }
        if (avatar != null) {
            employee.setAvatar(avatar);
        }
        if (phone != null && !phone.isBlank()) {
            // 检查手机号是否已被同租户其他人占用
            Long count = employeeMapper.selectCount(
                    new LambdaQueryWrapper<Employee>()
                            .eq(Employee::getTenantId, employee.getTenantId())
                            .eq(Employee::getPhone, phone.trim())
                            .ne(Employee::getId, empId));
            if (count > 0) {
                throw new BusinessException("该手机号已被占用");
            }
            employee.setPhone(phone.trim());
        }
        if (bankCardNo != null) {
            employee.setBankCardNo(bankCardNo.trim());
        }
        if (bankName != null) {
            employee.setBankName(bankName.trim());
        }

        employeeMapper.updateById(employee);

        // 清除缓存
        evictUserCaches(empId);

        log.info("个人资料更新: empId={}", empId);
    }

    public void logout() {
        Long empId = LoginUserContext.getEmpId();
        if (empId != null) {
            // 删除 Redis 缓存的登录信息
            String loginCacheKey = "login:emp:" + empId;
            redisUtil.delete(loginCacheKey);
        }
        LoginUserContext.clear();
    }

    /**
     * 获取完整权限树（用于权限配置页面）
     */
    public List<MenuDTO> getPermissionTree() {
        List<MenuDTO> menus = new ArrayList<>();
        menus.add(createMenu(1L, 0L, "首页", "/home", "HomeFilled", 1, 0));
        menus.add(createMenu(2L, 0L, "系统管理", "/system", "Setting", 1, 1));
        menus.add(createMenu(21L, 2L, "租户管理", "/system/tenant", "OfficeBuilding", 1, 0));
        menus.add(createMenu(22L, 2L, "参数配置", "/system/parameter", "Tools", 1, 1));
        menus.add(createMenu(23L, 2L, "运维管控", "/system/operation", "Monitor", 1, 2));
        menus.add(createMenu(3L, 0L, "企业管理", "/enterprise", "OfficeBuilding", 1, 2));
        menus.add(createMenu(31L, 3L, "部门管理", "/enterprise/department", "Grid", 1, 0));
        menus.add(createMenu(32L, 3L, "预算管理", "/enterprise/budget", "Coin", 1, 1));
        menus.add(createMenu(33L, 3L, "员工管理", "/enterprise/employee", "User", 1, 2));
        menus.add(createMenu(34L, 3L, "审批规则", "/enterprise/approvalRule", "SetUp", 1, 3));
        menus.add(createMenu(4L, 0L, "出差管理", "/travel", "Promotion", 1, 3));
        menus.add(createMenu(41L, 4L, "出差申请", "/travel/apply", "Promotion", 1, 0));
        menus.add(createMenu(5L, 0L, "报销管理", "/expense", "Document", 1, 4));
        menus.add(createMenu(51L, 5L, "报销单管理", "/expense/bill", "Document", 1, 0));
        menus.add(createMenu(52L, 5L, "发票管理", "/expense/invoice", "Tickets", 1, 1));
        menus.add(createMenu(6L, 0L, "审批管理", "/audit", "Check", 1, 5));
        menus.add(createMenu(61L, 6L, "出差审批", "/audit/travel", "Promotion", 1, 0));
        menus.add(createMenu(62L, 6L, "报销审批", "/audit/expense", "Document", 1, 1));
        menus.add(createMenu(7L, 0L, "财务管理", "/finance", "Money", 1, 6));
        menus.add(createMenu(71L, 7L, "付款管理", "/finance/payment", "Wallet", 1, 0));
        menus.add(createMenu(72L, 7L, "对账管理", "/finance/reconciliation", "TrendCharts", 1, 1));
        menus.add(createMenu(73L, 7L, "报表导出", "/finance/report", "DataLine", 1, 2));
        menus.add(createMenu(8L, 0L, "系统设置", "/settings", "Tools", 1, 7));
        menus.add(createMenu(81L, 8L, "权限菜单", "/settings/permission", "Key", 1, 0));
        return buildMenuTree(menus, 0L);
    }

    /** 统一清除用户相关缓存 */
    private void evictUserCaches(Long empId) {
        Long tenantId = LoginUserContext.getTenantId();
        redisUtil.evictEmployeeCache(tenantId, empId);
        redisUtil.delete("cache:userinfo:" + empId);
        redisUtil.delete("login:emp:" + empId);
        // 部门树缓存了部门主管名称，员工变更时一并清除
        if (tenantId != null) redisUtil.delete("cache:dept:tree:" + tenantId);
    }
}
