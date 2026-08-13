package com.yuntu.common.interceptor;

import com.yuntu.common.utils.LoginUserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * 用户上下文拦截器
 * <p>
 * 从请求头中提取 Gateway 转发的用户信息，填充到 LoginUserContext
 */
@Slf4j
@Component
public class UserContextInterceptor implements HandlerInterceptor {

    private static final String EMP_ID_HEADER = "X-Emp-Id";
    private static final String TENANT_ID_HEADER = "X-Tenant-Id";
    private static final String ROLE_KEY_HEADER = "X-Role-Key";
    private static final String EMP_NAME_HEADER = "X-Emp-Name";
    private static final String TOKEN_HEADER = "X-Token";
    private static final String DEPT_ID_HEADER = "X-Dept-Id";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String empIdStr = request.getHeader(EMP_ID_HEADER);
        String tenantIdStr = request.getHeader(TENANT_ID_HEADER);
        String roleKey = request.getHeader(ROLE_KEY_HEADER);
        String empName = request.getHeader(EMP_NAME_HEADER);
        if (empName != null && !empName.isEmpty()) {
            empName = URLDecoder.decode(empName, StandardCharsets.UTF_8);
        }
        String token = request.getHeader(TOKEN_HEADER);
        String deptIdStr = request.getHeader(DEPT_ID_HEADER);

        if (empIdStr != null && !empIdStr.isEmpty()) {
            try {
                LoginUserContext.LoginUser user = new LoginUserContext.LoginUser();
                user.setEmpId(Long.parseLong(empIdStr));
                if (tenantIdStr != null && !tenantIdStr.isEmpty()) {
                    user.setTenantId(Long.parseLong(tenantIdStr));
                }
                user.setRoleKey(roleKey);
                user.setEmpName(empName);
                if (deptIdStr != null && !deptIdStr.isEmpty()) {
                    user.setDeptId(Long.parseLong(deptIdStr));
                }
                LoginUserContext.setUser(user);
                log.info("用户上下文已设置: empId={}, tenantId={}, roleKey={}, deptId={}",
                        user.getEmpId(), user.getTenantId(), user.getRoleKey(), user.getDeptId());
            } catch (NumberFormatException e) {
                log.warn("解析用户ID失败: {}", empIdStr);
            }
        }

        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        // 请求结束后清理 ThreadLocal，防止内存泄漏
        LoginUserContext.clear();
    }
}
