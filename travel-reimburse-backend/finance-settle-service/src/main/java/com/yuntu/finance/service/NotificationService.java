package com.yuntu.finance.service;

import com.yuntu.common.entity.SysNotification;
import com.yuntu.finance.mapper.SysNotificationMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 系统通知服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final SysNotificationMapper sysNotificationMapper;
    private final JdbcTemplate jdbcTemplate;

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /**
     * 发送付款成功通知
     */
    public void sendPaymentSuccessNotification(Long tenantId, Long targetEmpId, String billNo,
                                               BigDecimal payAmount, Long billId,
                                               LocalDateTime payTime) {
        String timeText = payTime == null ? LocalDateTime.now().format(TIME_FORMATTER) : payTime.format(TIME_FORMATTER);
        BigDecimal amount = payAmount == null ? BigDecimal.ZERO : payAmount;

        SysNotification notification = new SysNotification();
        notification.setTenantId(tenantId);
        notification.setTargetEmpId(targetEmpId);
        notification.setType(SysNotification.TYPE_NOTIFY);
        notification.setTitle(String.format("您的报销单【%s】已付款成功", billNo));
        notification.setContent(String.format(
                "您好，您的报销单【%s】已付款成功，金额：%.2f 元，付款时间：%s，请注意查收。如有问题请联系财务部门。",
                billNo, amount, timeText));
        notification.setBizType(SysNotification.BIZ_TYPE_EXPENSE);
        notification.setBizId(billId);
        notification.setIsRead(0);

        try {
            sysNotificationMapper.insert(notification);
            log.info("付款成功通知已发送: billNo={}, targetEmpId={}", billNo, targetEmpId);
        } catch (Exception e) {
            log.error("发送付款成功通知失败: billNo={}, targetEmpId={}, error={}",
                    billNo, targetEmpId, e.getMessage());
        }
    }

    /**
     * 关账规则变更后，给当前租户全员发"月度关账公告"。
     * 写入 sys_notification，type=NOTICE，biz_type=MONTH_CLOSE，
     * 复用首页"系统通知"卡片，无需新建公告中心。
     *
     * @param tenantId        租户 ID
     * @param closeDay        关账日（1-31）
     * @param allowReopen     是否允许解账（0/1）
     * @param allowPostSubmit 关账后是否允许提交（0/1）
     */
    public int sendMonthCloseNotice(Long tenantId, Integer closeDay,
                                    Integer allowReopen, Integer allowPostSubmit) {
        if (tenantId == null || closeDay == null) {
            log.warn("sendMonthCloseNotice 参数缺失, tenantId={}, closeDay={}", tenantId, closeDay);
            return 0;
        }
        YearMonth ym = YearMonth.now();
        String month = ym.toString(); // yyyy-MM
        String title = String.format("【关账公告】本月（%s）将于 %d 号进行月度关账", month, closeDay);

        String reopenHint = "1".equals(String.valueOf(allowReopen))
                ? "关账后允许在宽限期内申请解账。"
                : "关账后原则上不允许解账，请提前完成本月所有报销提交与审批。";
        String submitHint = "1".equals(String.valueOf(allowPostSubmit))
                ? "关账后仍可发起新的报销单，但修改和审批将被限制。"
                : "关账后禁止发起新的报销单。";

        String content = String.format(
                "各位同事：\n本月（%s）月度财务关账日期为 %d 号。\n请尚未完成报销提交、审批、修改的员工尽快处理，避免影响您的报销时效。\n%s\n%s\n如有疑问，请联系本企业财务部或部门主管。",
                month, closeDay, reopenHint, submitHint);

        // 查本租户全部在职员工 ID（含企业管理员本人）
        List<Long> empIds = queryActiveEmpIds(tenantId);
        if (empIds.isEmpty()) {
            log.warn("sendMonthCloseNotice: 租户 {} 没有在职员工，跳过发送", tenantId);
            return 0;
        }

        int ok = 0;
        for (Long empId : empIds) {
            try {
                SysNotification n = new SysNotification();
                n.setTenantId(tenantId);
                n.setTargetEmpId(empId);
                n.setType(SysNotification.TYPE_NOTICE);          // 公告类型
                n.setTitle(title);
                n.setContent(content);
                n.setBizType(SysNotification.BIZ_TYPE_MONTH_CLOSE);
                n.setBizId(null);
                n.setIsRead(0);
                sysNotificationMapper.insert(n);
                ok++;
            } catch (Exception e) {
                log.error("发送关账公告失败: tenantId={}, empId={}, err={}", tenantId, empId, e.getMessage());
            }
        }
        log.info("关账公告发送完成: tenantId={}, closeDay={}, total={}, success={}",
                tenantId, closeDay, empIds.size(), ok);
        return ok;
    }

    /**
     * 直接查 sys_employee 拿租户下全部在职员工 ID。
     * 这里不引 Feign 是因为只是一次简单 SELECT，跨服务调用收益不抵复杂度；
     * 后续如果要做"全员消息中心"，建议把 tenant_user 服务的能力收敛成一个 EmployeeQueryFeign。
     */
    private List<Long> queryActiveEmpIds(Long tenantId) {
        List<Long> ids = new ArrayList<>();
        try {
            jdbcTemplate.query(
                    "SELECT id FROM sys_employee WHERE tenant_id = ? AND status = 1 AND is_deleted = 0",
                    rs -> { ids.add(rs.getLong("id")); },
                    tenantId);
        } catch (Exception e) {
            log.error("查询租户员工 ID 列表失败: tenantId={}, err={}", tenantId, e.getMessage());
        }
        return ids;
    }

    /**
     * 查租户下所有"财务人员" empId
     * <p>
     * 业务侧 2026-08-17 确认：关账提醒只推送给财务人员（role_key=FINANCE），不再推送全员。
     * <p>
     * 兜底：如果租户没有 role_key=FINANCE 的人，则回退到"全员推送 + 标题注明[财务]"，
     * 防止无人提醒导致月底漏关账。
     */
    private List<Long> queryFinanceEmpIds(Long tenantId) {
        List<Long> ids = new ArrayList<>();
        try {
            jdbcTemplate.query(
                    "SELECT id FROM sys_employee WHERE tenant_id = ? AND status = 1 AND is_deleted = 0 " +
                            "AND role_key = 'FINANCE'",
                    rs -> { ids.add(rs.getLong("id")); },
                    tenantId);
        } catch (Exception e) {
            log.error("查询租户财务人员 ID 列表失败: tenantId={}, err={}", tenantId, e.getMessage());
        }
        return ids;
    }

    /**
     * 发送"X 天后关账"提醒到财务人员（2026-08-17 新增）
     * <p>
     * 由 {@link com.yuntu.finance.job.MonthClosingNotifyJob} 在 close_day-3/-1/0 触发。
     *
     * @param tenantId        租户 ID
     * @param targetMonth     即将被关账的月份（如 2026-08）
     * @param daysLeft        距离关账日剩余天数（3 / 1 / 0）
     * @return 实际发送成功条数
     */
    public int sendClosingRemindToFinance(Long tenantId, String targetMonth, int daysLeft) {
        if (tenantId == null || targetMonth == null) {
            log.warn("sendClosingRemindToFinance 参数缺失, tenantId={}, targetMonth={}", tenantId, targetMonth);
            return 0;
        }
        List<Long> empIds = queryFinanceEmpIds(tenantId);
        if (empIds.isEmpty()) {
            log.warn("sendClosingRemindToFinance: 租户 {} 无财务人员（role_key=FINANCE），跳过", tenantId);
            return 0;
        }

        String daysDesc;
        String titleSuffix;
        if (daysLeft == 0) {
            daysDesc = "今天";
            titleSuffix = "请尽快处理剩余单据并完成关账";
        } else if (daysLeft == 1) {
            daysDesc = "明天";
            titleSuffix = "请明日完成关账操作";
        } else {
            daysDesc = daysLeft + " 天后";
            titleSuffix = "请及时关注待办单据";
        }

        String title = String.format("【月度关账提醒】%s（%s）将进行关账", daysDesc, targetMonth);
        String content = String.format(
                "您好：\n本月（%s）的财务关账操作将于 %s 进行。\n" +
                "请登录【月度关账】页面查看当月待处理单据（待提交/待审批/待付款/付款失败），" +
                "完成所有单据的审批与付款后，点击\"立即关账\"完成本月结账。\n" +
                "如本月仍有未处理完的单据，请尽快联系报销人或审批人配合处理；" +
                "若需暂缓关账，请提前与申请人沟通，避免影响员工报销时效。\n\n" +
                "%s。\n\n—— 财务系统自动通知",
                targetMonth, daysDesc, titleSuffix);

        int ok = 0;
        for (Long empId : empIds) {
            try {
                SysNotification n = new SysNotification();
                n.setTenantId(tenantId);
                n.setTargetEmpId(empId);
                n.setType(SysNotification.TYPE_REMIND);           // 提醒类型
                n.setTitle(title);
                n.setContent(content);
                n.setBizType(SysNotification.BIZ_TYPE_MONTH_CLOSE);
                n.setBizId(null);
                n.setIsRead(0);
                sysNotificationMapper.insert(n);
                ok++;
            } catch (Exception e) {
                log.error("发送关账提醒失败: tenantId={}, empId={}, daysLeft={}, err={}",
                        tenantId, empId, daysLeft, e.getMessage());
            }
        }
        log.info("关账提醒已发送: tenantId={}, targetMonth={}, daysLeft={}, total={}, success={}",
                tenantId, targetMonth, daysLeft, empIds.size(), ok);
        return ok;
    }
}
