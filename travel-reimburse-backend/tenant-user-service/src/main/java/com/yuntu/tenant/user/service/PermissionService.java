package com.yuntu.tenant.user.service;

import com.yuntu.tenant.user.dto.MenuDTO;
import com.yuntu.tenant.user.dto.PermissionDTO;
import com.yuntu.tenant.user.entity.Permission;
import com.yuntu.tenant.user.mapper.PermissionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PermissionService {

    private final PermissionMapper permissionMapper;

    /**
     * 获取完整权限菜单树（用于权限配置页面）
     */
    public List<MenuDTO> getPermissionTree() {
        List<Permission> all = permissionMapper.selectList(null);
        return buildTree(all, 0L);
    }

    /**
     * 新增权限
     */
    public void addPermission(PermissionDTO dto) {
        Permission entity = new Permission();
        BeanUtils.copyProperties(dto, entity);
        if (entity.getParentId() == null) {
            entity.setParentId(0L);
        }
        permissionMapper.insert(entity);
    }

    /**
     * 更新权限
     */
    public void updatePermission(PermissionDTO dto) {
        Permission entity = new Permission();
        BeanUtils.copyProperties(dto, entity);
        permissionMapper.updateById(entity);
    }

    /**
     * 删除权限（及其所有子节点）
     */
    @Transactional
    public void deletePermission(Long id) {
        // 递归删除子节点
        List<Permission> all = permissionMapper.selectList(null);
        List<Long> toDelete = new ArrayList<>();
        collectChildrenIds(all, id, toDelete);
        toDelete.add(id);
        for (Long delId : toDelete) {
            permissionMapper.deleteById(delId);
        }
    }

    private void collectChildrenIds(List<Permission> all, Long parentId, List<Long> result) {
        for (Permission p : all) {
            if (parentId.equals(p.getParentId())) {
                result.add(p.getId());
                collectChildrenIds(all, p.getId(), result);
            }
        }
    }

    private List<MenuDTO> buildTree(List<Permission> all, Long parentId) {
        return all.stream()
                .filter(p -> parentId.equals(p.getParentId()))
                .sorted((a, b) -> Integer.compare(a.getSort() != null ? a.getSort() : 0,
                        b.getSort() != null ? b.getSort() : 0))
                .map(p -> {
                    MenuDTO dto = new MenuDTO();
                    dto.setId(p.getId());
                    dto.setParentId(p.getParentId());
                    dto.setName(p.getPermName());
                    dto.setPath(p.getPath());
                    dto.setIcon(p.getIcon());
                    dto.setType(p.getType());
                    dto.setSort(p.getSort());
                    dto.setChildren(buildTree(all, p.getId()));
                    return dto;
                })
                .collect(Collectors.toList());
    }
}
