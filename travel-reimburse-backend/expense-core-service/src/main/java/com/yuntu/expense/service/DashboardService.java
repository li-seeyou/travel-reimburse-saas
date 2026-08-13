package com.yuntu.expense.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yuntu.common.entity.SysNotification;
import com.yuntu.common.enums.BillStatusEnum;
import com.yuntu.common.enums.TravelStatusEnum;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.common.utils.RedisUtil;
import com.yuntu.expense.dto.DashboardDTO;
import com.yuntu.expense.entity.ExpenseBill;
import com.yuntu.expense.entity.TravelApply;
import com.yuntu.expense.mapper.ExpenseBillMapper;
import com.yuntu.expense.mapper.SysNotificationMapper;
import com.yuntu.expense.mapper.TravelApplyMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final RedisUtil redisUtil;
    private final ExpenseBillMapper expenseBillMapper;
    private final TravelApplyMapper travelApplyMapper;
    private final SysNotificationMapper sysNotificationMapper;

    private static final DateTimeFormatter DT_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter NOTIF_DT_FORMATTER = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    /**
     * 获取员工首页数据
     */
    public DashboardDTO getEmployeeDashboard() {
        Long tenantId = LoginUserContext.getTenantId();
        Long empId = LoginUserContext.getEmpId();

        String cacheKey = "dashboard:employee:" + tenantId + ":" + empId;
        Object cached = redisUtil.get(cacheKey);
        if (cached instanceof DashboardDTO) return (DashboardDTO) cached;

        DashboardDTO dto = new DashboardDTO();

        // 1. 我的报销单数量（草稿+审批中+已通过，不含已取消）
        LambdaQueryWrapper<ExpenseBill> billWrapper = new LambdaQueryWrapper<>();
        billWrapper.eq(ExpenseBill::getTenantId, tenantId)
                   .eq(ExpenseBill::getEmpId, empId)
                   .ne(ExpenseBill::getStatus, BillStatusEnum.CANCELLED.getCode());
        long myBillsCount = expenseBillMapper.selectCount(billWrapper);
        dto.setMyBills((int) myBillsCount);

        // 2. 累计报销金额（只统计已付款的）
        LambdaQueryWrapper<ExpenseBill> paidBills = new LambdaQueryWrapper<>();
        paidBills.eq(ExpenseBill::getTenantId, tenantId)
                 .eq(ExpenseBill::getEmpId, empId)
                 .eq(ExpenseBill::getStatus, BillStatusEnum.PAID.getCode());
        BigDecimal totalExpense = expenseBillMapper.selectList(paidBills).stream()
                .map(b -> b.getTotalAmount() != null ? b.getTotalAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        dto.setTotalExpense(totalExpense);

        // 3. 出差次数（已完成的出差申请）
        LambdaQueryWrapper<TravelApply> travelWrapper = new LambdaQueryWrapper<>();
        travelWrapper.eq(TravelApply::getTenantId, tenantId)
                     .eq(TravelApply::getEmpId, empId)
                     .ne(TravelApply::getStatus, TravelStatusEnum.REJECTED.getCode());
        long travelCount = travelApplyMapper.selectCount(travelWrapper);
        dto.setTravelCount((int) travelCount);

        // 4. 最近报销记录（最近5条）
        LambdaQueryWrapper<ExpenseBill> recentWrapper = new LambdaQueryWrapper<>();
        recentWrapper.eq(ExpenseBill::getTenantId, tenantId)
                     .eq(ExpenseBill::getEmpId, empId)
                     .ne(ExpenseBill::getStatus, BillStatusEnum.CANCELLED.getCode())
                     .orderByDesc(ExpenseBill::getCreateTime)
                     .last("LIMIT 5");
        List<ExpenseBill> recentBills = expenseBillMapper.selectList(recentWrapper);
        List<DashboardDTO.BillItem> billItems = recentBills.stream().map(bill -> {
            DashboardDTO.BillItem item = new DashboardDTO.BillItem();
            item.setId(bill.getId());
            item.setBillNo(bill.getBillNo());
            item.setTotalAmount(bill.getTotalAmount());
            item.setStatus(bill.getStatus());
            item.setStatusName(getStatusName(bill.getStatus()));
            item.setCreateTime(bill.getCreateTime() != null ? bill.getCreateTime().format(DT_FORMATTER) : "");
            return item;
        }).toList();
        dto.setRecentBills(billItems);

        // 5. 我的待办
        List<DashboardDTO.TodoItem> todos = new ArrayList<>();
        // 待提交的报销单
        LambdaQueryWrapper<ExpenseBill> draftWrapper = new LambdaQueryWrapper<>();
        draftWrapper.eq(ExpenseBill::getTenantId, tenantId)
                    .eq(ExpenseBill::getEmpId, empId)
                    .eq(ExpenseBill::getStatus, BillStatusEnum.DRAFT.getCode());
        long draftCount = expenseBillMapper.selectCount(draftWrapper);
        if (draftCount > 0) {
            DashboardDTO.TodoItem todo = new DashboardDTO.TodoItem();
            todo.setId(1L);
            todo.setTitle("待提交报销单");
            todo.setDescription("您有 " + draftCount + " 份报销单待提交");
            todo.setType("info");
            todo.setLink("/expense/bill?type=draft");
            todos.add(todo);
        }
        // 报销单被驳回（status=4）
        LambdaQueryWrapper<ExpenseBill> rejectedBillWrapper = new LambdaQueryWrapper<>();
        rejectedBillWrapper.eq(ExpenseBill::getTenantId, tenantId)
                    .eq(ExpenseBill::getEmpId, empId)
                    .eq(ExpenseBill::getStatus, BillStatusEnum.REJECTED.getCode());
        long rejectedBillCount = expenseBillMapper.selectCount(rejectedBillWrapper);
        if (rejectedBillCount > 0) {
            DashboardDTO.TodoItem todo = new DashboardDTO.TodoItem();
            todo.setId(2L);
            todo.setTitle("报销单被驳回");
            todo.setDescription("您有 " + rejectedBillCount + " 份报销单被驳回，请查看意见后修改重新提交");
            todo.setType("danger");
            todo.setLink("/expense/bill?status=rejected");
            todos.add(todo);
        }
        // 差旅申请被驳回
        LambdaQueryWrapper<TravelApply> rejectedTravelWrapper = new LambdaQueryWrapper<>();
        rejectedTravelWrapper.eq(TravelApply::getTenantId, tenantId)
                    .eq(TravelApply::getEmpId, empId)
                    .eq(TravelApply::getStatus, TravelStatusEnum.REJECTED.getCode());
        long rejectedTravelCount = travelApplyMapper.selectCount(rejectedTravelWrapper);
        if (rejectedTravelCount > 0) {
            DashboardDTO.TodoItem todo = new DashboardDTO.TodoItem();
            todo.setId(3L);
            todo.setTitle("差旅申请被驳回");
            todo.setDescription("您有 " + rejectedTravelCount + " 份差旅申请被驳回，请查看意见后修改重新提交");
            todo.setType("danger");
            todo.setLink("/travel/apply?status=rejected");
            todos.add(todo);
        }
        dto.setMyTodos(todos);

        // 6. 系统通知/公告
        List<DashboardDTO.NotificationItem> notifications = new ArrayList<>();
        LambdaQueryWrapper<SysNotification> notifWrapper = new LambdaQueryWrapper<>();
        notifWrapper.eq(SysNotification::getTenantId, tenantId)
                   .eq(SysNotification::getTargetEmpId, empId)
                   .eq(SysNotification::getIsDeleted, 0)
                   .orderByDesc(SysNotification::getCreateTime)
                   .last("LIMIT 10");
        List<SysNotification> notificationList = sysNotificationMapper.selectList(notifWrapper);

        int unreadCount = 0;
        for (SysNotification n : notificationList) {
            DashboardDTO.NotificationItem item = new DashboardDTO.NotificationItem();
            item.setId(n.getId());
            item.setType(n.getType());
            item.setTypeName(getTypeName(n.getType()));
            item.setTitle(n.getTitle());
            item.setContent(n.getContent());
            item.setBizType(n.getBizType());
            item.setBizId(n.getBizId());
            item.setIsRead(n.getIsRead());
            item.setCreateTime(n.getCreateTime() != null ? n.getCreateTime().format(NOTIF_DT_FORMATTER) : "");
            notifications.add(item);
            if (n.getIsRead() != null && n.getIsRead() == 0) {
                unreadCount++;
            }
        }
        dto.setNotifications(notifications);
        dto.setUnreadCount(unreadCount);

        redisUtil.set(cacheKey, dto, 2, java.util.concurrent.TimeUnit.MINUTES);
        return dto;
    }

    private String getTypeName(String type) {
        if (type == null) return "";
        return switch (type) {
            case SysNotification.TYPE_NOTICE -> "公告";
            case SysNotification.TYPE_REMIND -> "提醒";
            case SysNotification.TYPE_NOTIFY -> "通知";
            default -> "通知";
        };
    }

    private String getStatusName(Integer status) {
        if (status == null) return "";
        for (BillStatusEnum e : BillStatusEnum.values()) {
            if (e.getCode() == status) {
                return e.getDesc();
            }
        }
        return "";
    }
}
