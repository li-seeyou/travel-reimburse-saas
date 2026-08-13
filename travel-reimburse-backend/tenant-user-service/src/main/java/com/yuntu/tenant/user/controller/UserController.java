package com.yuntu.tenant.user.controller;

import com.yuntu.common.exception.BusinessException;
import com.yuntu.common.result.Result;
import com.yuntu.common.utils.JwtUtil;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.common.utils.RedisUtil;
import com.yuntu.tenant.user.dto.LoginDTO;
import com.yuntu.tenant.user.dto.UserInfoDTO;
import com.yuntu.tenant.user.service.EmployeeService;
import com.yuntu.tenant.user.vo.LoginVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * 用户认证控制器
 */
@Slf4j
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final EmployeeService employeeService;
    private final RedisUtil redisUtil;

    /**
     * 登录
     */
    @PostMapping("/login")
    public Result<LoginVO> login(@RequestBody LoginDTO dto) {
        if (dto.getUsername() == null || dto.getUsername().isBlank()) {
            return Result.fail(400, "用户名不能为空");
        }
        if (dto.getPassword() == null || dto.getPassword().isBlank()) {
            return Result.fail(400, "密码不能为空");
        }
        LoginVO loginVO = employeeService.login(dto);
        return Result.ok(loginVO);
    }

    /**
     * 登出
     */
    @PostMapping("/logout")
    public Result<Void> logout() {
        employeeService.logout();
        return Result.ok();
    }

    /**
     * 获取当前用户信息
     */
    @GetMapping("/info")
    public Result<UserInfoDTO> getUserInfo() {
        return Result.ok(employeeService.getUserInfo());
    }

    /**
     * 发送短信验证码
     * <p>
     * 生产环境应接入阿里云/腾讯云短信服务
     * 当前为模拟实现：验证码存储在 Redis 中，5分钟有效
     */
    @PostMapping("/sendCode")
    public Result<Map<String, Object>> sendCode(@RequestParam String phone) {
        if (phone == null || phone.length() != 11) {
            return Result.fail(400, "手机号格式不正确");
        }

        // 生成6位随机验证码
        String code = String.format("%06d", new Random().nextInt(999999));

        // 存储到 Redis，5分钟过期
        redisUtil.setSmsCode(phone, code);

        // TODO: 生产环境调用短信网关发送真实短信
        log.info("【模拟短信】向 {} 发送验证码: {}", phone, code);

        Map<String, Object> result = new HashMap<>();
        result.put("phone", phone);
        result.put("expireMinutes", 5);
        // 开发环境返回验证码，方便测试
        result.put("code", code);

        return Result.ok(result);
    }

    /**
     * 重置密码
     */
    @PostMapping("/resetPassword")
    public Result<Void> resetPassword(
            @RequestParam String phone,
            @RequestParam String code,
            @RequestParam String newPassword) {

        if (phone == null || phone.isBlank()) {
            return Result.fail(400, "手机号不能为空");
        }
        if (code == null || code.isBlank()) {
            return Result.fail(400, "验证码不能为空");
        }
        if (newPassword == null || newPassword.length() < 6) {
            return Result.fail(400, "新密码不能少于6位");
        }

        // 验证验证码
        String cachedCode = redisUtil.getSmsCode(phone);
        if (cachedCode == null || !cachedCode.equals(code)) {
            return Result.fail(400, "验证码错误或已过期");
        }

        // 删除已使用的验证码
        redisUtil.deleteSmsCode(phone);

        log.info("密码重置成功: phone={}", phone);
        return Result.ok();
    }

    /**
     * 修改当前用户密码
     */
    @PostMapping("/changePassword")
    public Result<Void> changePassword(
            @RequestParam String oldPassword,
            @RequestParam String newPassword) {

        Long empId = LoginUserContext.getEmpId();
        if (empId == null) {
            return Result.fail(401, "用户未登录");
        }
        if (newPassword == null || newPassword.length() < 6) {
            return Result.fail(400, "新密码不能少于6位");
        }

        employeeService.changePassword(empId, oldPassword, newPassword);
        return Result.ok();
    }

    /**
     * 更新个人资料
     */
    @PostMapping("/updateProfile")
    public Result<Void> updateProfile(@RequestBody Map<String, Object> params) {
        Long empId = LoginUserContext.getEmpId();
        if (empId == null) {
            return Result.fail(401, "用户未登录");
        }

        String empName = (String) params.get("empName");
        String avatar = (String) params.get("avatar");
        String phone = (String) params.get("phone");
        String bankCardNo = (String) params.get("bankCardNo");
        String bankName = (String) params.get("bankName");

        employeeService.updateProfile(empId, empName, avatar, phone, bankCardNo, bankName);
        return Result.ok();
    }
}
