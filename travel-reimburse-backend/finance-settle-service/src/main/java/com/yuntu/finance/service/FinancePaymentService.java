package com.yuntu.finance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.common.enums.PaymentStatusEnum;
import com.yuntu.common.exception.BusinessException;
import com.yuntu.common.security.TenantSecurity;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.common.utils.RedisUtil;
import com.yuntu.common.utils.Util;
import com.yuntu.finance.config.RabbitMQConfig;
import com.yuntu.finance.dto.PaymentDTO;
import com.yuntu.finance.entity.BankLedger;
import com.yuntu.finance.entity.CompanyBankCard;
import com.yuntu.finance.entity.FinancePayment;
import com.yuntu.finance.mapper.BankLedgerMapper;
import com.yuntu.finance.mapper.CompanyBankCardMapper;
import com.yuntu.finance.mapper.FinancePaymentMapper;
import com.yuntu.finance.mq.BankTransferMessage;
import com.yuntu.finance.mq.PaymentRetryMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 付款服务（支持模拟银企直连异步流程 — RabbitMQ 版）
 *
 * 付款状态流转：
 *   PENDING(0) ──提交银行──► PROCESSING(3) ──银行回调──► SUCCESS(1)
 *       │                                          ▲
 *       └────────────取消/重试──────────── FAILED(2)─┘
 *
 * 两阶段设计（基于 RabbitMQ）：
 *   第一阶段（同步）：财务提交 → 校验余额/卡状态 → 状态置 PROCESSING
 *                    → 发转账消息到 RabbitMQ → 立即返回"已提交银行"
 *   第二阶段（异步）：银行消费者 BankCallbackConsumer 消费 → 模拟银行处理
 *                    → 发回调消息 → 企业消费者更新 SUCCESS/FAILED
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FinancePaymentService {

    private final FinancePaymentMapper financePaymentMapper;
    private final NotificationService notificationService;
    private final CompanyBankCardMapper bankCardMapper;
    private final BankLedgerMapper bankLedgerMapper;
    private final MockBankService mockBankService;
    private final com.yuntu.common.utils.DistributedLock distributedLock;
    private final BudgetService budgetService;
    /**
     * 月度关账服务（同一服务内可直接注入，2026-08-17 增加）
     * <p>付款/重试前调用 checkCanOperate(..., PAY)，
     * 关账 + allow_post_submit=0 时禁止付款，但默认 PAY 类型允许继续付款。
     */
    private final MonthClosingService monthClosingService;
    private final RedisUtil redisUtil;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private DefaultRedisScript<String> bankBalanceDeductScript;
    @Autowired
    private RabbitTemplate rabbitTemplate;

    /** 银行卡余额 Redis key 前缀（P1-2 新增） */
    private static final String BANK_BALANCE_KEY = "bank:balance:";
    /** 银行卡余额缓存 TTL：30 分钟（余额变更时由 Lua 脚本刷新） */
    private static final long BANK_BALANCE_TTL_SECONDS = 1800L;

    // ==================== 查询 ====================

    public Page<FinancePayment> getPaymentPage(Long tenantId, Integer payStatus, Integer page, Integer size) {
        LambdaQueryWrapper<FinancePayment> wrapper = new LambdaQueryWrapper<>();
        Long safeTenantId = TenantSecurity.resolveTenantId(tenantId);
        wrapper.eq(FinancePayment::getTenantId, safeTenantId);
        if (payStatus != null) {
            wrapper.eq(FinancePayment::getPayStatus, payStatus);
        }
        wrapper.orderByDesc(FinancePayment::getCreateTime);
        Page<FinancePayment> pageResult = new Page<>(page, size);
        Page<FinancePayment> result = financePaymentMapper.selectPage(pageResult, wrapper);
        for (FinancePayment p : result.getRecords()) enrichPayment(p);
        return result;
    }

    public PaymentDTO getPaymentById(Long id) {
        FinancePayment payment = financePaymentMapper.selectById(id);
        if (payment == null) throw new BusinessException("付款记录不存在");
        TenantSecurity.validateRecordAccess(payment.getTenantId());
        PaymentDTO dto = new PaymentDTO();
        BeanUtils.copyProperties(payment, dto);
        dto.setPayStatusName(getStatusName(payment.getPayStatus()));
        enrichPayment(payment);
        dto.setBillNo(payment.getBillNo());
        dto.setPayeeName(payment.getPayeeName());
        dto.setFinanceEmpName(payment.getFinanceEmpName());
        return dto;
    }

    private void enrichPayment(FinancePayment p) {
        enrichPaymentPublic(p);
    }

    /**
     * 暴露给其他 Controller（如 EnterprisePaymentController）使用，复用付款记录富化逻辑。
     * <p>注意：保持事务一致性仍由调用方负责；这里仅做读取填充。
     */
    public void enrichPaymentPublic(FinancePayment p) {
        try {
            var rs = jdbcTemplate.queryForRowSet(
                "SELECT b.bill_no, e.emp_name as payee, fe.emp_name as finance_name, " +
                "       c.card_no, c.bank_name " +
                "FROM expense_bill b " +
                "LEFT JOIN sys_employee e ON b.emp_id = e.id " +
                "LEFT JOIN sys_employee fe ON fe.id = ? " +
                "LEFT JOIN finance_company_bank_card c ON c.id = ? AND c.is_deleted = 0 " +
                "WHERE b.id = ? AND b.is_deleted = 0",
                p.getFinanceEmpId(), p.getCardId(), p.getBillId());
            if (rs.next()) {
                p.setBillNo(rs.getString("bill_no"));
                p.setPayeeName(rs.getString("payee"));
                p.setFinanceEmpName(rs.getString("finance_name"));
                String rawCardNo = rs.getString("card_no");
                p.setCardNoSnapshot(maskCardNo(rawCardNo));
            }
        } catch (Exception ignored) {}
    }

    /**
     * 卡号脱敏：保留前4位 + **** + 后4位；空值或长度<=8 原样返回。
     */
    private String maskCardNo(String cardNo) {
        if (cardNo == null) return null;
        String s = cardNo.replaceAll("\\s+", "");
        if (s.length() <= 8) return s;
        return s.substring(0, 4) + "****" + s.substring(s.length() - 4);
    }

    // ==================== 创建 ====================

    @Transactional
    public void createPayment(Long billId, BigDecimal payAmount) {
        FinancePayment payment = new FinancePayment();
        payment.setBillId(billId);
        payment.setPaymentNo(Util.generatePaymentNo());
        payment.setPayAmount(payAmount);
        payment.setPayStatus(PaymentStatusEnum.PENDING.getCode());
        payment.setTenantId(LoginUserContext.getTenantId());
        payment.setFinanceEmpId(LoginUserContext.getEmpId() != null ? LoginUserContext.getEmpId() : 1L);
        financePaymentMapper.insert(payment);
    }

    /**
     * 内部接口：免审报销单预创建"待付款"台账
     * tenantId/empId 由调用方传入（跨服务不依赖 ThreadLocal）
     */
    @Transactional
    public void createPaymentInternal(Long billId, BigDecimal payAmount, Long tenantId, Long empId) {
        FinancePayment payment = new FinancePayment();
        payment.setBillId(billId);
        payment.setPaymentNo(Util.generatePaymentNo());
        payment.setPayAmount(payAmount);
        payment.setPayStatus(PaymentStatusEnum.PENDING.getCode());
        payment.setTenantId(tenantId);
        // 内部调用时无法获取财务 empId，置空；财务实际付款时再绑定
        payment.setFinanceEmpId(null);
        financePaymentMapper.insert(payment);
    }

    @Transactional
    public void batchPayment(java.util.List<Long> billIds) {
        for (Long billId : billIds) {
            createPayment(billId, BigDecimal.ZERO);
        }
    }

    // ==================== 提交银行（第一阶段）====================

    /**
     * 【第一阶段】提交付款请求到银行
     *
     * 财务点击"提交银行"后的处理：
     * 1. 校验银行卡余额/状态
     * 2. 预冻结余额（暂不减，防止超扣）
     * 3. 调用银行 Mock 接口，获取银行流水号
     * 4. 状态置为 PROCESSING，立即返回"已提交银行处理中"
     *
     * 注意：此方法不执行真正的扣款和流水写入，这些在回调成功后才执行
     */
    @Transactional
    public String submitToBank(Long id, Long cardId) {
        // 分布式锁：防止并发重复点击付款按钮（同一笔付款串行化）
        // 注意：锁在事务内部，存在锁释放→事务提交的微小窗口，
        //       但方法内的状态检查（PROCESSING 则拒绝）提供了第二层防御
        return distributedLock.executeWithLock(
                com.yuntu.common.utils.DistributedLock.buildKey("payment", String.valueOf(id)),
                () -> submitToBankLocked(id, cardId)
        );
    }

    private String submitToBankLocked(Long id, Long cardId) {
        if (cardId == null) throw new BusinessException("请选择付款银行卡");

        FinancePayment payment = financePaymentMapper.selectById(id);
        if (payment == null) throw new BusinessException("付款记录不存在");
        TenantSecurity.validateRecordAccess(payment.getTenantId());

        // 防止重复提交
        if (payment.getPayStatus() == PaymentStatusEnum.SUCCESS.getCode()) {
            throw new BusinessException("该笔付款已完成，无需重复提交");
        }
        if (payment.getPayStatus() == PaymentStatusEnum.PROCESSING.getCode()) {
            throw new BusinessException("该笔付款正在银行处理中，请勿重复提交");
        }

        // 2026-08-17：付款前关账校验（PAY 类型），按当前业务规则 PAY 类型放行（关账后允许继续付款）
        // 调用失败/异常时不阻断付款，保证月底存量单能走完流程（fail-open 策略）
        checkMonthClosedForPay(payment.getBillId());

        // 校验银行卡
        CompanyBankCard card = bankCardMapper.selectById(cardId);
        if (card == null || card.getStatus() == null || card.getStatus() != 1) {
            throw new BusinessException("所选银行卡不可用");
        }
        TenantSecurity.validateRecordAccess(card.getTenantId());

        // 校验余额（预检查，不直接扣减）
        if (card.getBalance() == null || payment.getPayAmount() == null
                || card.getBalance().compareTo(payment.getPayAmount()) < 0) {
            throw new BusinessException("银行卡余额不足，无法提交银行");
        }

        // 查询报销单 + 员工信息（用于银行转账）
        Map<String, Object> billInfo = loadBillInfo(payment.getBillId());
        String billNo = (String) billInfo.get("billNo");
        Long empId = (Long) billInfo.get("empId");
        String empCardNo = (String) billInfo.get("empCardNo");
        String empName = (String) billInfo.get("empName");

        // 生成银行流水号（同步受理，模拟银行"返回流水号"的接口响应）
        String bankSerialNo = mockBankService.generateBankSerialNo();

        // 暂存原始状态：MQ 发送失败时回滚，防止付款永久卡在"银行处理中"
        Integer originalStatus = payment.getPayStatus();

        // 更新付款状态为"处理中"，记录银行流水号
        payment.setPayStatus(PaymentStatusEnum.PROCESSING.getCode());
        payment.setCardId(cardId);
        payment.setBankSerialNo(bankSerialNo);
        financePaymentMapper.updateById(payment);

        // 构造转账请求消息，发到 RabbitMQ
        // 银行消费者 BankCallbackConsumer 会从 bank.transfer.queue 拉取处理
        BankTransferMessage message = BankTransferMessage.builder()
                .bizNo(payment.getPaymentNo())
                .paymentId(id)
                .tenantId(payment.getTenantId())
                .cardId(cardId)
                .cardNo(card.getCardNo())
                .toAccount(empCardNo)
                .toName(empName)
                .amount(payment.getPayAmount())
                .empCardHint(empCardNo)
                .submitTime(LocalDateTime.now())
                .retryCount(0)
                .build();
        try {
            mockBankService.sendTransferRequest(message);
        } catch (Exception e) {
            // MQ 不可用：消息从未入队，永远不会有回调 → 必须回滚状态，否则永久卡死
            // 注：MyBatis Plus updateById 跳过 null 字段，清空 bank_serial_no 需用 UpdateWrapper 显式 set
            financePaymentMapper.update(null, new LambdaUpdateWrapper<FinancePayment>()
                    .eq(FinancePayment::getId, id)
                    .set(FinancePayment::getPayStatus, originalStatus)
                    .set(FinancePayment::getBankSerialNo, null));
            log.error("[付款服务] MQ 发送失败，已回滚付款状态 | paymentId={} | bankSerial={} | error={}",
                    id, bankSerialNo, e.getMessage(), e);
            throw new BusinessException("消息队列暂不可用，付款未提交成功，请稍后重试");
        }

        log.info("[付款服务] 提交银行成功（已发 MQ） | paymentId={} | bankSerial={} | 金额={}",
                id, bankSerialNo, payment.getPayAmount());

        evictPaymentDashboards(payment);
        return bankSerialNo;
    }

    // ==================== 银行异步回调处理（第二阶段）====================

    /**
     * 【第二阶段】银行回调成功 → 执行真正的付款完成逻辑
     *
     * 由 BankCallbackScheduler 调用（模拟银行异步通知）
     * 此处执行：
     * 1. 更新 payment 状态为 SUCCESS
     * 2. 真正扣减企业卡余额（乐观锁条件更新）
     * 3. 写入企业卡支出 + 员工收入双流水
     * 4. 更新报销单状态为已付款
     * 5. 发送付款成功通知
     */
    @Transactional
    public void processBankCallbackSuccess(Long paymentId, Long cardId,
            BigDecimal amount, String paymentNo,
            String empCardHint, LocalDateTime callbackTime) {
        // 分布式锁：防止 MQ 重复投递导致回调被并发处理
        distributedLock.execute(
                com.yuntu.common.utils.DistributedLock.buildKey("payment_cb", String.valueOf(paymentId)),
                () -> doProcessBankCallbackSuccess(paymentId, cardId, amount, paymentNo, empCardHint, callbackTime)
        );
    }

    private void doProcessBankCallbackSuccess(Long paymentId, Long cardId,
            BigDecimal amount, String paymentNo,
            String empCardHint, LocalDateTime callbackTime) {

        FinancePayment payment = financePaymentMapper.selectById(paymentId);
        if (payment == null) {
            log.warn("[回调处理] 付款记录不存在，跳过 | paymentId={}", paymentId);
            return;
        }

        // 幂等：非 PROCESSING 状态说明已处理过，直接跳过
        if (payment.getPayStatus() != PaymentStatusEnum.PROCESSING.getCode()) {
            log.info("[回调处理] 非处理中状态，跳过幂等 | paymentId={} | status={}", paymentId, payment.getPayStatus());
            return;
        }

        // 更新状态
        payment.setPayStatus(PaymentStatusEnum.SUCCESS.getCode());
        payment.setPayTime(callbackTime);
        payment.setCallbackTime(callbackTime);
        if (cardId != null) payment.setCardId(cardId);
        financePaymentMapper.updateById(payment);

        // === P1-2 银行卡余额扣减（Redis Lua 原子操作 + DB 同步兜底）===
        Long cid = cardId != null ? cardId : payment.getCardId();
        if (cid != null) {
            BigDecimal remaining = tryDeductBankBalance(cid, payment.getTenantId(), amount);
            if (remaining == null) {
                // Redis Lua 不可用或余额不足 → 降级到 DB 条件 UPDATE
                int affected = jdbcTemplate.update(
                        "UPDATE finance_company_bank_card SET balance = balance - ?, update_time = NOW() " +
                        "WHERE id = ? AND tenant_id = ? AND status = 1 AND balance >= ?",
                        amount, cid, payment.getTenantId(), amount);
                if (affected == 0) {
                    log.warn("[回调处理] 余额扣减失败（DB 兜底亦失败，余额不足或并发） | paymentId={} | cardId={}",
                            paymentId, cid);
                }
            } else {
                log.info("[回调处理] Lua 扣减银行卡成功 | paymentId={} | cardId={} | remaining={}",
                        paymentId, cid, remaining);
            }
        }

        // 写入流水：企业侧支出（员工收入侧不再写本表，由员工通知 + /my-income 汇总接口承担）
        CompanyBankCard card = bankCardMapper.selectById(cid);
        String payMasked = card != null ? CompanyBankCardService.mask(card.getCardNo()) : "****";

        Map<String, Object> info = loadBillInfo(payment.getBillId());
        Long empId = (Long) info.get("empId");
        String billNo = (String) info.get("billNo");

        // 幂等保护：同一笔付款 + 同一企业卡 不能存在多条 direction=2 的 EXPENSE_PAYMENT 流水
        // （防止 RabbitMQ 重投 / 人工重复触发回调 时出现"一笔付款 N 条支出"的脏数据）
        Long existingCount = bankLedgerMapper.selectCount(
                new LambdaQueryWrapper<BankLedger>()
                        .eq(BankLedger::getTenantId, payment.getTenantId())
                        .eq(BankLedger::getBizType, "EXPENSE_PAYMENT")
                        .eq(BankLedger::getBizId, payment.getId())
                        .eq(BankLedger::getDirection, 2));
        if (existingCount != null && existingCount > 0) {
            log.warn("[回调处理] 重复回调，已存在流水，跳过写入 | paymentId={} | existing={}",
                    paymentId, existingCount);
        } else {
            BankLedger out = new BankLedger();
            out.setTenantId(payment.getTenantId());
            out.setCardId(cid);
            out.setCardNoSnapshot(payMasked);
            out.setDirection(2);
            out.setAmount(amount);
            out.setBizType("EXPENSE_PAYMENT");
            out.setBizId(payment.getId());
            out.setBizNo(payment.getPaymentNo());
            out.setEmpId(empId);
            if (empCardHint != null && !empCardHint.isEmpty()) {
                out.setEmpCardNoSnapshot(CompanyBankCardService.mask(empCardHint));
            }
            out.setRemark("付款给员工：" + billNo);
            out.setHappenedTime(callbackTime);
            bankLedgerMapper.insert(out);
        }

        // === P1-2 预算扣减（Redis Lua 原子操作）===
        // 必须在 bill status=6 之前调用，确保 initSurplus 计算口径为"未含本次付款"
        Long deptId = (Long) info.get("deptId");
        String closeMonth = (String) info.get("closeMonth");
        if (deptId != null && closeMonth != null && !closeMonth.isBlank()) {
            BigDecimal budgetRemaining = budgetService.tryDeductBudget(
                    payment.getTenantId(), deptId, closeMonth, amount);
            if (budgetRemaining == null) {
                log.warn("[回调处理] 预算扣减失败（余额不足或 Redis 异常），不阻断付款 | paymentId={} | deptId={} | month={}",
                        paymentId, deptId, closeMonth);
            }
        }

        // 更新报销单状态
        jdbcTemplate.update(
                "UPDATE expense_bill SET status = 6, update_time = NOW() WHERE id = ? AND is_deleted = 0",
                payment.getBillId());

        // 发送通知
        BigDecimal totalAmount = (BigDecimal) info.get("totalAmount");
        if (empId != null && billNo != null) {
            notificationService.sendPaymentSuccessNotification(
                    payment.getTenantId(), empId, billNo,
                    totalAmount != null ? totalAmount : amount,
                    payment.getBillId(), callbackTime);
        }

        evictPaymentDashboards(payment);
    }

    // ==================== P1-2 Lua 原子银行卡余额扣减 ====================

    /**
     * 原子扣减企业银行卡余额（基于 Redis Lua 脚本）。
     * <p>
     * 用于银行回调成功后扣减余额，确保并发回调不会超扣：
     * <pre>
     *   Lua 原子操作：GET balance → 校验 balance >= amount → SET balance-amount
     * </pre>
     * Lua 成功后，DB 侧仍需执行条件 UPDATE 同步持久化（防止 Redis 与 DB 不一致）。
     * <p>
     * 失败场景：
     * <ul>
     *   <li>余额不足（Lua 返回 -1）：返回 null，调用方降级到 DB 兜底</li>
     *   <li>Redis 异常：返回 null，调用方降级到 DB 条件 UPDATE（原 SQL 原子性保留）</li>
     * </ul>
     *
     * @return 扣减后剩余余额；失败返回 null
     */
    private BigDecimal tryDeductBankBalance(Long cardId, Long tenantId, BigDecimal amount) {
        if (cardId == null || tenantId == null || amount == null
                || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        String key = BANK_BALANCE_KEY + cardId;
        BigDecimal initBalance = loadCardBalanceFromDB(cardId, tenantId);
        if (initBalance == null) {
            // 卡不存在或非本租户，直接返回 null（上层会走 DB 兜底，同样会失败）
            return null;
        }
        try {
            String result = stringRedisTemplate.execute(
                    bankBalanceDeductScript,
                    Collections.singletonList(key),
                    amount.toPlainString(),
                    initBalance.toPlainString(),
                    String.valueOf(BANK_BALANCE_TTL_SECONDS));
            if (result == null || "-1".equals(result) || "-2".equals(result)) {
                log.warn("[银行卡扣减] Lua 拒绝 | cardId={} | amount={} | result={} | initBalance={}",
                        cardId, amount, result, initBalance);
                return null;
            }
            // Lua 成功 → 同步到 DB（条件 UPDATE 保持 DB 层原子性）
            jdbcTemplate.update(
                    "UPDATE finance_company_bank_card SET balance = balance - ?, update_time = NOW() " +
                    "WHERE id = ? AND tenant_id = ? AND status = 1 AND balance >= ?",
                    amount, cardId, tenantId, amount);
            return new BigDecimal(result);
        } catch (Exception e) {
            log.warn("[银行卡扣减] Redis 异常，降级到 DB 兜底 | key={} | error={}", key, e.getMessage());
            return null;
        }
    }

    /**
     * 从 DB 加载银行卡余额（Redis 缓存缺失时冷启动用）。
     */
    private BigDecimal loadCardBalanceFromDB(Long cardId, Long tenantId) {
        try {
            CompanyBankCard card = bankCardMapper.selectById(cardId);
            if (card == null || !tenantId.equals(card.getTenantId())
                    || card.getStatus() == null || card.getStatus() != 1) {
                return null;
            }
            return card.getBalance() != null ? card.getBalance() : BigDecimal.ZERO;
        } catch (Exception e) {
            log.warn("[银行卡扣减] 查询余额失败 | cardId={} | error={}", cardId, e.getMessage());
            return null;
        }
    }

    /**
     * 【第二阶段】银行回调失败 → 更新状态，记录失败原因
     */
    @Transactional
    public void processBankCallbackFail(Long paymentId, String failReason, LocalDateTime callbackTime) {
        // 分布式锁：防止 MQ 重复投递导致失败回调被并发处理
        distributedLock.execute(
                com.yuntu.common.utils.DistributedLock.buildKey("payment_cb", String.valueOf(paymentId)),
                () -> doProcessBankCallbackFail(paymentId, failReason, callbackTime)
        );
    }

    private void doProcessBankCallbackFail(Long paymentId, String failReason, LocalDateTime callbackTime) {
        FinancePayment payment = financePaymentMapper.selectById(paymentId);
        if (payment == null) return;

        // 幂等
        if (payment.getPayStatus() != PaymentStatusEnum.PROCESSING.getCode()) return;

        payment.setPayStatus(PaymentStatusEnum.FAILED.getCode());
        payment.setFailReason(failReason);
        payment.setCallbackTime(callbackTime);
        financePaymentMapper.updateById(payment);

        log.info("[回调处理] 付款失败 | paymentId={} | failReason={}", paymentId, failReason);

        // P1-1：发送付款失败重试延迟消息（TTL 30s + DLX）
        // 消息进入 payment.retry.delay.queue 等待 30s，超时后转死信到 handle.queue
        // PaymentRetryConsumer 校验 payStatus==FAILED && retryCount<maxRetry → 自动重试
        sendPaymentRetryMessage(payment, failReason, callbackTime);
        evictPaymentDashboards(payment);
    }

    /**
     * P1-1：发送付款失败重试延迟消息（TTL 30s + DLX）
     *
     * <p>消息流向：
     * <pre>
     *   payment.retry.delay.exchange → payment.retry.delay.queue (TTL 30s)
     *      → 死信转发 → payment.retry.handle.exchange
     *      → payment.retry.handle.queue → PaymentRetryConsumer
     * </pre>
     *
     * <p>重试上限：达到 maxRetry (3) 后只发通知给财务，不再投递下一条延迟消息。
     * <p>发送失败不影响主流程（状态已更新为 FAILED），仅 log warn。
     */
    private void sendPaymentRetryMessage(FinancePayment payment, String failReason, LocalDateTime firstFailTime) {
        try {
            PaymentRetryMessage message = PaymentRetryMessage.builder()
                    .paymentId(payment.getId())
                    .tenantId(payment.getTenantId())
                    .cardId(payment.getCardId())
                    .retryCount(0)
                    .maxRetry(RabbitMQConfig.PAYMENT_RETRY_MAX)
                    .failReason(failReason)
                    .firstFailTime(firstFailTime != null ? firstFailTime : LocalDateTime.now())
                    .build();
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.PAYMENT_RETRY_DELAY_EXCHANGE,
                    RabbitMQConfig.PAYMENT_RETRY_DELAY_ROUTING_KEY,
                    message);
            log.info("[付款重试] 已发送首条延迟消息 | paymentId={} | cardId={}",
                    payment.getId(), payment.getCardId());
        } catch (Exception e) {
            log.warn("[付款重试] 发送延迟消息失败 | paymentId={} | error={}",
                    payment.getId(), e.getMessage());
        }
    }

    // ==================== 重试 / 取消 ====================

    /**
     * P1-1 修复：付款失败重试专用入口（绕过 PROCESSING 防重复守卫）
     *
     * <p>历史 bug：PaymentRetryConsumer 原本的逻辑是
     * <pre>
     *   retryPayment(id)      → 把状态置 PROCESSING
     *   submitToBank(id, ...) → 守卫拦截 PROCESSING → 抛异常 → 重试失败
     * </pre>
     * 形成"自我死锁"，付款永远卡 PROCESSING、转账消息再也发不出。
     *
     * <p>本方法仅给重试消费者调用，行为：
     * <ul>
     *   <li>允许 payStatus=FAILED 进入（不会误触发正常用户重提）</li>
     *   <li>复用 submitToBank 的转账消息构建 + MQ 发送 + 失败回滚逻辑</li>
     *   <li>状态由本方法从 FAILED → PROCESSING（避免重试消费端先 set 再 submit 的中间态）</li>
     * </ul>
     */
    @Transactional
    public String resubmitToBankForRetry(Long id, Long cardId) {
        return distributedLock.executeWithLock(
                com.yuntu.common.utils.DistributedLock.buildKey("payment", String.valueOf(id)),
                () -> doResubmitToBankForRetry(id, cardId)
        );
    }

    private String doResubmitToBankForRetry(Long id, Long cardId) {
        if (cardId == null) throw new BusinessException("请选择付款银行卡");

        FinancePayment payment = financePaymentMapper.selectById(id);
        if (payment == null) throw new BusinessException("付款记录不存在");
        TenantSecurity.validateRecordAccess(payment.getTenantId());

        // 仅允许 FAILED 状态进入；SUCCESS/PROCESSING/PENDING 一律拒绝
        if (payment.getPayStatus() == PaymentStatusEnum.SUCCESS.getCode()) {
            throw new BusinessException("该笔付款已完成，无需重试");
        }
        if (payment.getPayStatus() != PaymentStatusEnum.FAILED.getCode()) {
            throw new BusinessException("仅 FAILED 状态的付款可走自动重试通道");
        }

        // 2026-08-17：付款重试前关账校验（PAY 类型），关账后允许继续
        checkMonthClosedForPay(payment.getBillId());

        CompanyBankCard card = bankCardMapper.selectById(cardId);
        if (card == null || card.getStatus() == null || card.getStatus() != 1) {
            throw new BusinessException("所选银行卡不可用");
        }
        TenantSecurity.validateRecordAccess(card.getTenantId());

        if (card.getBalance() == null || payment.getPayAmount() == null
                || card.getBalance().compareTo(payment.getPayAmount()) < 0) {
            throw new BusinessException("银行卡余额不足，无法重试");
        }

        Map<String, Object> billInfo = loadBillInfo(payment.getBillId());

        String bankSerialNo = mockBankService.generateBankSerialNo();
        Integer originalStatus = payment.getPayStatus(); // FAILED

        payment.setPayStatus(PaymentStatusEnum.PROCESSING.getCode());
        payment.setCardId(cardId);
        payment.setBankSerialNo(bankSerialNo);
        payment.setFailReason(null);
        financePaymentMapper.updateById(payment);

        BankTransferMessage message = BankTransferMessage.builder()
                .bizNo(payment.getPaymentNo())
                .paymentId(id)
                .tenantId(payment.getTenantId())
                .cardId(cardId)
                .cardNo(card.getCardNo())
                .toAccount((String) billInfo.get("empCardNo"))
                .toName((String) billInfo.get("empName"))
                .amount(payment.getPayAmount())
                .empCardHint((String) billInfo.get("empCardNo"))
                .submitTime(LocalDateTime.now())
                .retryCount(0)
                .build();
        try {
            mockBankService.sendTransferRequest(message);
        } catch (Exception e) {
            financePaymentMapper.update(null, new LambdaUpdateWrapper<FinancePayment>()
                    .eq(FinancePayment::getId, id)
                    .set(FinancePayment::getPayStatus, originalStatus)
                    .set(FinancePayment::getBankSerialNo, null));
            log.error("[付款重试] MQ 发送失败，已回滚付款状态 | paymentId={} | bankSerial={} | error={}",
                    id, bankSerialNo, e.getMessage(), e);
            throw new BusinessException("消息队列暂不可用，重试未提交成功，请稍后重试");
        }

        log.info("[付款重试] 重提银行成功（已发 MQ） | paymentId={} | bankSerial={} | 金额={}",
                id, bankSerialNo, payment.getPayAmount());

        evictPaymentDashboards(payment);
        return bankSerialNo;
    }

    /**
     * DLQ 补偿专用入口（仅给 PaymentCallbackDlqJob 调用）。
     *
     * <p>与 resubmitToBankForRetry 的区别：
     * <ul>
     *   <li>允许 pay_status=PROCESSING 进入（卡死场景；正常重试入口不允许，避免误触发）</li>
     *   <li>进入后强制把状态写为 PROCESSING + 重新生成 bankSerialNo + 重发 MQ</li>
     *   <li>如果原状态是 PROCESSING（说明回调真的丢了），会顺带把 callback_time 清掉、记一行补偿日志</li>
     * </ul>
     *
     * <p>不做的事情：
     * <ul>
     *   <li>不改 fail_reason（避免污染财务对账视图）</li>
     *   <li>不写 fail_reason="DLQ_REDRIVE"——保持失败原因字段的语义纯粹</li>
     * </ul>
     */
    @Transactional
    public String redrivePaymentFromDlq(Long id, Long cardId) {
        return distributedLock.executeWithLock(
                com.yuntu.common.utils.DistributedLock.buildKey("payment", String.valueOf(id)),
                () -> doRedrivePaymentFromDlq(id, cardId)
        );
    }

    private String doRedrivePaymentFromDlq(Long id, Long cardId) {
        if (cardId == null) throw new BusinessException("请选择付款银行卡");

        FinancePayment payment = financePaymentMapper.selectById(id);
        if (payment == null) throw new BusinessException("付款记录不存在");
        TenantSecurity.validateRecordAccess(payment.getTenantId());

        // 仅允许 PROCESSING（卡死）和 FAILED 进入；SUCCESS/PENDING 拒绝
        Integer status = payment.getPayStatus();
        if (status == PaymentStatusEnum.SUCCESS.getCode()) {
            throw new BusinessException("该笔付款已完成，无需补偿");
        }
        if (status != PaymentStatusEnum.PROCESSING.getCode()
                && status != PaymentStatusEnum.FAILED.getCode()) {
            throw new BusinessException("仅 PROCESSING/FAILED 状态的付款可走 DLQ 补偿通道");
        }

        CompanyBankCard card = bankCardMapper.selectById(cardId);
        if (card == null || card.getStatus() == null || card.getStatus() != 1) {
            throw new BusinessException("所选银行卡不可用");
        }
        TenantSecurity.validateRecordAccess(card.getTenantId());

        if (card.getBalance() == null || payment.getPayAmount() == null
                || card.getBalance().compareTo(payment.getPayAmount()) < 0) {
            throw new BusinessException("银行卡余额不足，无法补偿");
        }

        Map<String, Object> billInfo = loadBillInfo(payment.getBillId());

        String bankSerialNo = mockBankService.generateBankSerialNo();

        // 重新置 PROCESSING + 清掉旧的 callback_time（标记本轮补偿）
        payment.setPayStatus(PaymentStatusEnum.PROCESSING.getCode());
        payment.setCardId(cardId);
        payment.setBankSerialNo(bankSerialNo);
        payment.setCallbackTime(null);
        payment.setFailReason(null);
        financePaymentMapper.updateById(payment);

        BankTransferMessage message = BankTransferMessage.builder()
                .bizNo(payment.getPaymentNo())
                .paymentId(id)
                .tenantId(payment.getTenantId())
                .cardId(cardId)
                .cardNo(card.getCardNo())
                .toAccount((String) billInfo.get("empCardNo"))
                .toName((String) billInfo.get("empName"))
                .amount(payment.getPayAmount())
                .empCardHint((String) billInfo.get("empCardNo"))
                .submitTime(LocalDateTime.now())
                .retryCount(0)
                .build();
        try {
            mockBankService.sendTransferRequest(message);
        } catch (Exception e) {
            // MQ 失败：把状态回滚为原状态，避免脏数据
            financePaymentMapper.update(null, new LambdaUpdateWrapper<FinancePayment>()
                    .eq(FinancePayment::getId, id)
                    .set(FinancePayment::getPayStatus, status)
                    .set(FinancePayment::getBankSerialNo, null));
            log.error("[DLQ补偿] MQ 发送失败，已回滚付款状态 | paymentId={} | bankSerial={} | error={}",
                    id, bankSerialNo, e.getMessage(), e);
            throw new BusinessException("消息队列暂不可用，DLQ 补偿未提交成功");
        }

        log.info("[DLQ补偿] 重发成功 | paymentId={} | bankSerial={} | 原状态={} | 金额={}",
                id, bankSerialNo, status, payment.getPayAmount());

        evictPaymentDashboards(payment);
        return bankSerialNo;
    }

    @Transactional
    public void cancelPayment(Long id) {
        FinancePayment payment = financePaymentMapper.selectById(id);
        if (payment == null) throw new BusinessException("付款记录不存在");
        TenantSecurity.validateRecordAccess(payment.getTenantId());
        if (payment.getPayStatus() == PaymentStatusEnum.SUCCESS.getCode()) {
            throw new BusinessException("已成功的付款不能取消");
        }
        payment.setPayStatus(PaymentStatusEnum.FAILED.getCode());
        financePaymentMapper.updateById(payment);
        evictPaymentDashboards(payment);
    }

    // ==================== 工具方法 ====================

    /**
     * 付款状态变更后，失效相关人员的首页缓存。
     * 财务首页"待付款"统计 finance_payment.pay_status=0 且缓存 2 分钟，
     * 不主动失效会出现"付完款待办还挂着"的现象。
     * 付款流转多为 MQ 异步回调（无登录上下文），相关人从数据本身解析。
     */
    private void evictPaymentDashboards(FinancePayment payment) {
        if (payment == null || payment.getTenantId() == null) return;
        try {
            Long tenantId = payment.getTenantId();
            Set<String> keys = new HashSet<>();
            Object applicantId = loadBillInfo(payment.getBillId()).get("empId");
            if (applicantId != null) {
                keys.add("dashboard:employee:" + tenantId + ":" + applicantId);
            }
            // 待付款列表对租户内所有财务可见，逐个失效
            var rs = jdbcTemplate.queryForRowSet(
                    "SELECT id FROM sys_employee WHERE tenant_id = ? AND role_key = 'FINANCE' " +
                    "AND status = 1 AND is_deleted = 0", tenantId);
            while (rs.next()) {
                keys.add("dashboard:finance:" + tenantId + ":" + rs.getLong("id"));
            }
            keys.add("dashboard:entAdmin:" + tenantId);
            keys.add("dashboard:platAdmin");
            redisUtil.delete(keys);
            log.info("[付款状态变更] 已失效首页缓存 | paymentId={} | keys={}", payment.getId(), keys);
        } catch (Exception e) {
            log.warn("[付款状态变更] 失效首页缓存失败(不影响付款) | paymentId={} | error={}",
                    payment.getId(), e.getMessage());
        }
    }

    private Map<String, Object> loadBillInfo(Long billId) {
        Map<String, Object> info = new HashMap<>();
        try {
            var rs = jdbcTemplate.queryForRowSet(
                    "SELECT b.bill_no, b.emp_id, b.total_amount, b.dept_id, b.close_month, " +
                    "       e.emp_name, e.bank_card_no " +
                    "FROM expense_bill b LEFT JOIN sys_employee e ON b.emp_id = e.id " +
                    "WHERE b.id = ? AND b.is_deleted = 0", billId);
            if (rs.next()) {
                long empIdRaw = rs.getLong("emp_id");
                boolean empIdNull = rs.wasNull();
                long deptIdRaw = rs.getLong("dept_id");
                boolean deptIdNull = rs.wasNull();
                info.put("billNo", rs.getString("bill_no"));
                info.put("empId", empIdNull ? null : empIdRaw);
                info.put("totalAmount", rs.getBigDecimal("total_amount"));
                info.put("empName", rs.getString("emp_name"));
                info.put("empCardNo", rs.getString("bank_card_no"));
                info.put("deptId", deptIdNull ? null : deptIdRaw);
                info.put("closeMonth", rs.getString("close_month"));
            }
        } catch (Exception e) {
            log.warn("查询报销单信息失败: {}", e.getMessage());
        }
        return info;
    }

    private String getStatusName(Integer status) {
        if (status == null) return "";
        for (PaymentStatusEnum e : PaymentStatusEnum.values()) {
            if (e.getCode() == status) return e.getDesc();
        }
        return "";
    }

    /**
     * 付款前关账校验（2026-08-17 业务侧确认）
     * <p>
     * 业务规则：付款（PAY）类型在关账后允许继续，保证存量单据能走完付款流程。
     * 这里调用的是 MonthClosingService.checkCanOperate(..., PAY)，因为 PAY 类型不会抛异常，
     * 所以这个方法本身基本不会阻断付款；但保留调用以满足：
     *   1. 后续若业务规则调整（如关账后禁止付款），可一行改动
     *   2. 统一在关账逻辑入口打日志，便于审计
     * <p>
     * 实现策略：fail-open，关账服务不可用时不影响付款主流程。
     */
    private void checkMonthClosedForPay(Long billId) {
        try {
            Map<String, Object> billInfo = loadBillInfo(billId);
            String closeMonth = (String) billInfo.get("closeMonth");
            Long tenantId = (Long) billInfo.get("tenantId"); // loadBillInfo 没返回这个，下面兜底取 payment 的 tenantId
            if (closeMonth == null || closeMonth.isBlank()) {
                return;
            }
            if (tenantId == null) {
                FinancePayment p = financePaymentMapper.selectById(billId);
                if (p != null) tenantId = p.getTenantId();
            }
            if (tenantId == null) {
                log.debug("付款关账校验跳过：billId={} tenantId 为空", billId);
                return;
            }
            // PAY 类型默认放行，但调用以保留日志/审计点
            monthClosingService.checkCanOperate(tenantId, closeMonth, com.yuntu.common.enums.OperationType.PAY);
            log.debug("付款关账校验通过 | billId={} closeMonth={} tenantId={}", billId, closeMonth, tenantId);
        } catch (Exception e) {
            log.warn("付款关账校验异常，fail-open 不阻断付款 | billId={} err={}", billId, e.getMessage());
        }
    }
}
