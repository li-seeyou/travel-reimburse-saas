package com.yuntu.tenant.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.common.utils.RedisUtil;
import com.yuntu.tenant.user.entity.Role;
import com.yuntu.tenant.user.mapper.RoleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RoleService {

    private final RedisUtil redisUtil;
    private final RoleMapper roleMapper;

    public Page<Role> getRolePage(Long tenantId, String keyword, Integer page, Integer size) {
        LambdaQueryWrapper<Role> wrapper = new LambdaQueryWrapper<>();
        if (tenantId != null) {
            wrapper.eq(Role::getTenantId, tenantId);
        } else {
            wrapper.eq(Role::getTenantId, 0); // 默认查平台角色
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(Role::getRoleName, keyword);
        }
        wrapper.orderByDesc(Role::getCreateTime);

        Page<Role> pageResult = new Page<>(page, size);
        return roleMapper.selectPage(pageResult, wrapper);
    }

    public List<Role> getAllRoles(Long tenantId) {
        String cacheKey = "cache:role:list:" + (tenantId != null ? tenantId : 0);
        Object cached = redisUtil.get(cacheKey);
        if (cached instanceof List) return (List<Role>) cached;

        LambdaQueryWrapper<Role> wrapper = new LambdaQueryWrapper<>();
        if (tenantId != null) {
            wrapper.eq(Role::getTenantId, tenantId).or().eq(Role::getTenantId, 0);
        } else {
            wrapper.eq(Role::getTenantId, 0);
        }
        List<Role> roles = roleMapper.selectList(wrapper);
        redisUtil.set(cacheKey, roles, 30, java.util.concurrent.TimeUnit.MINUTES);
        return roles;
    }

    public void addRole(Role role) {
        Long tid = LoginUserContext.getTenantId() != null ? LoginUserContext.getTenantId() : 0L;
        role.setTenantId(tid);
        roleMapper.insert(role);
        redisUtil.delete("cache:role:list:" + tid);
    }

    public void updateRole(Role role) {
        roleMapper.updateById(role);
        redisUtil.delete("cache:role:list:" + LoginUserContext.getTenantId());
    }

    public void deleteRole(Long id) {
        roleMapper.deleteById(id);
        redisUtil.delete("cache:role:list:" + LoginUserContext.getTenantId());
    }
}
