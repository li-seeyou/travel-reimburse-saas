package com.yuntu.finance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yuntu.common.security.TenantSecurity;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.finance.dto.BankLedgerDTO;
import com.yuntu.finance.dto.MyIncomeSummaryDTO;
import com.yuntu.finance.dto.ReconciliationDTO;
import com.yuntu.finance.dto.ReconciliationDTO.CardSummary;
import com.yuntu.finance.dto.ReconciliationDTO.EmployeeSummary;
import com.yuntu.finance.entity.BankLedger;
import com.yuntu.finance.entity.CompanyBankCard;
import com.yuntu.finance.mapper.BankLedgerMapper;
import com.yuntu.finance.mapper.CompanyBankCardMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 对账管理：
 *  1. 企业银行卡：余额、收入、支出（本月 + 累计）
 *  2. 员工收支：每个员工的报销到账金额
 *  3. 流水台账：每笔收支（可选筛选：月份 / 员工 / 银行卡）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReconciliationService {

    private final CompanyBankCardMapper cardMapper;
    private final BankLedgerMapper ledgerMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 聚合主页数据
     */
    public ReconciliationDTO getDashboard() {
        Long tenantId = LoginUserContext.getTenantId();
        safeTenant(tenantId);

        ReconciliationDTO dto = new ReconciliationDTO();
        dto.setCards(new ArrayList<>());
        dto.setEmployees(new ArrayList<>());
        dto.setTotalIncome(BigDecimal.ZERO);
        dto.setTotalExpense(BigDecimal.ZERO);
        dto.setTotalBalance(BigDecimal.ZERO);
        dto.setCardCount(0);
        dto.setEmployeeCount(0);

        // 1) 企业卡列表（含本月/累计统计）
        YearMonth ym = YearMonth.now();
        String monthStart = ym.atDay(1).atStartOfDay().toString().replace('T', ' ');
        String nextMonthStart = ym.plusMonths(1).atDay(1).atStartOfDay().toString().replace('T', ' ');

        List<CompanyBankCard> cards = cardMapper.selectList(
                new LambdaQueryWrapper<CompanyBankCard>()
                        .eq(CompanyBankCard::getTenantId, tenantId)
                        .orderByDesc(CompanyBankCard::getCreateTime));
        dto.setCardCount((int) cards.stream().filter(c -> c.getStatus() != null && c.getStatus() == 1).count());
        for (CompanyBankCard c : cards) {
            CardSummary s = new CardSummary();
            s.setCardId(c.getId());
            s.setCardNo(c.getCardNo());
            s.setCardNoMasked(CompanyBankCardService.mask(c.getCardNo()));
            s.setCardName(c.getCardName());
            s.setBankName(c.getBankName());
            s.setAccountHolder(c.getAccountHolder());
            s.setBalance(c.getBalance());
            s.setStatus(c.getStatus());
            // 累计收入/支出
            BigDecimal totalIn = sumAmount(tenantId, c.getId(), 1, null, null);
            BigDecimal totalOut = sumAmount(tenantId, c.getId(), 2, null, null);
            s.setTotalIncome(totalIn);
            s.setTotalExpense(totalOut);
            // 本月
            s.setMonthIncome(sumAmount(tenantId, c.getId(), 1, monthStart, nextMonthStart));
            s.setMonthExpense(sumAmount(tenantId, c.getId(), 2, monthStart, nextMonthStart));
            // 流水条数
            s.setTxnCount(Math.toIntExact(ledgerMapper.selectCount(
                    new LambdaQueryWrapper<BankLedger>().eq(BankLedger::getCardId, c.getId()))));
            dto.getCards().add(s);
            if (c.getBalance() != null && c.getStatus() != null && c.getStatus() == 1) {
                dto.setTotalBalance(dto.getTotalBalance().add(c.getBalance()));
            }
            dto.setTotalIncome(dto.getTotalIncome().add(totalIn));
            dto.setTotalExpense(dto.getTotalExpense().add(totalOut));
        }

        // 2) 员工收支汇总
        //   数据源改为 expense_bill（已付款的报销单 status=PAID(6)），
        //   不再查 finance_bank_ledger.direction=1（避免与"企业侧只记支出"的设计口径冲突）。
        List<Map<String, Object>> rows = new ArrayList<>();
        try {
            rows = jdbcTemplate.queryForList(
                "SELECT b.emp_id, b.tenant_id, COUNT(*) AS cnt, SUM(b.total_amount) AS total_in, MAX(b.update_time) AS last_time, " +
                "       e.emp_name, e.bank_card_no " +
                "FROM expense_bill b " +
                "JOIN sys_employee e ON e.id = b.emp_id AND e.is_deleted = 0 " +
                "WHERE b.tenant_id = ? AND b.status = 6 AND b.is_deleted = 0 " +
                "GROUP BY b.emp_id " +
                "ORDER BY total_in DESC", tenantId);
        } catch (Exception e) {
            log.warn("查询员工收支汇总失败: {}", e.getMessage());
        }
        for (Map<String, Object> row : rows) {
            EmployeeSummary es = new EmployeeSummary();
            es.setEmpId(((Number) row.get("emp_id")).longValue());
            es.setEmpName((String) row.get("emp_name"));
            es.setEmpCardNoMasked(CompanyBankCardService.mask((String) row.get("bank_card_no")));
            es.setTotalIncome((BigDecimal) row.get("total_in"));
            es.setPaymentCount(((Number) row.get("cnt")).intValue());
            Object t = row.get("last_time");
            if (t != null) {
                es.setLastPaymentTime(t instanceof LocalDateTime ? t.toString() : t.toString());
            }
            dto.getEmployees().add(es);
        }
        dto.setEmployeeCount(dto.getEmployees().size());

        return dto;
    }

    /** 流水列表（带联表展示） */
    public List<BankLedgerDTO> listLedger(Long cardId, Long empId, String month, Integer direction, Integer page, Integer size) {
        Long tenantId = LoginUserContext.getTenantId();
        safeTenant(tenantId);

        StringBuilder sql = new StringBuilder(
            "SELECT t.id, t.card_id, t.card_no_snapshot, t.direction, t.amount, t.biz_type, t.biz_id, t.biz_no, " +
            "       t.emp_id, t.emp_card_no_snapshot, t.remark, t.happened_time, t.create_time, " +
            "       c.card_name " +
            "FROM finance_bank_ledger t " +
            "LEFT JOIN finance_company_bank_card c ON c.id = t.card_id " +
            "WHERE t.tenant_id = ? ");
        List<Object> args = new ArrayList<>();
        args.add(tenantId);
        if (cardId != null) { sql.append("AND t.card_id = ? "); args.add(cardId); }
        if (empId != null) { sql.append("AND t.emp_id = ? "); args.add(empId); }
        if (direction != null) { sql.append("AND t.direction = ? "); args.add(direction); }
        if (month != null && !month.isEmpty()) {
            sql.append("AND DATE_FORMAT(t.happened_time, '%Y-%m') = ? ");
            args.add(month);
        }
        sql.append("ORDER BY t.happened_time DESC LIMIT ?, ?");
        args.add((page - 1) * size);
        args.add(size);

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql.toString(), args.toArray());
        List<BankLedgerDTO> result = new ArrayList<>();
        Map<Long, String> empNameCache = new HashMap<>();
        for (Map<String, Object> r : rows) {
            BankLedgerDTO d = new BankLedgerDTO();
            d.setId(((Number) r.get("id")).longValue());
            d.setCardId(((Number) r.get("card_id")).longValue());
            d.setCardNoSnapshot((String) r.get("card_no_snapshot"));
            d.setDirection(((Number) r.get("direction")).intValue());
            d.setDirectionName(d.getDirection() == 1 ? "收入" : "支出");
            d.setAmount((BigDecimal) r.get("amount"));
            d.setBizType((String) r.get("biz_type"));
            d.setBizId(r.get("biz_id") == null ? null : ((Number) r.get("biz_id")).longValue());
            d.setBizNo((String) r.get("biz_no"));
            d.setEmpId(r.get("emp_id") == null ? null : ((Number) r.get("emp_id")).longValue());
            d.setEmpCardNoSnapshot((String) r.get("emp_card_no_snapshot"));
            d.setRemark((String) r.get("remark"));
            d.setCardName((String) r.get("card_name"));
            Object ht = r.get("happened_time");
            if (ht instanceof LocalDateTime) d.setHappenedTime((LocalDateTime) ht);
            // 联查员工姓名（轻量缓存）
            if (d.getEmpId() != null) {
                d.setEmpName(empNameCache.computeIfAbsent(d.getEmpId(),
                        this::lookupEmpName));
            }
            result.add(d);
        }
        return result;
    }

    private String lookupEmpName(Long empId) {
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT emp_name FROM sys_employee WHERE id = ? AND is_deleted = 0 LIMIT 1", empId);
            if (!rows.isEmpty()) return (String) rows.get(0).get("emp_name");
        } catch (Exception ignored) {}
        return "";
    }

    private BigDecimal sumAmount(Long tenantId, Long cardId, int direction, String timeStart, String timeEnd) {
        try {
            StringBuilder sql = new StringBuilder(
                "SELECT COALESCE(SUM(amount),0) FROM finance_bank_ledger WHERE tenant_id = ? AND card_id = ? AND direction = ?");
            List<Object> args = new ArrayList<>();
            args.add(tenantId); args.add(cardId); args.add(direction);
            if (timeStart != null) { sql.append(" AND happened_time >= ?"); args.add(timeStart); }
            if (timeEnd != null)   { sql.append(" AND happened_time < ?");  args.add(timeEnd); }
            BigDecimal r = jdbcTemplate.queryForObject(sql.toString(), BigDecimal.class, args.toArray());
            return r == null ? BigDecimal.ZERO : r;
        } catch (Exception e) {
            log.warn("sumAmount 失败: {}", e.getMessage());
            return BigDecimal.ZERO;
        }
    }

    /** 防止 tenantId 注入（与管理后台 GET 查询使用） */
    public Long safeTenant(Long in) {
        return TenantSecurity.resolveTenantId(in);
    }

    // ================== 员工自助收入（仅 EMPLOYEE 角色） ==================
    // 数据源：expense_bill（status=PAID 已付款），
    // 不再查 finance_bank_ledger.direction=1（设计口径已改为"企业侧只记支出"）。

    /**
     * 当前员工的收入汇总：本月金额 / 累计金额 / 笔数 / 最近到账时间
     */
    public MyIncomeSummaryDTO getMyIncomeSummary() {
        Long tenantId = LoginUserContext.getTenantId();
        Long empId = LoginUserContext.getEmpId();
        safeTenant(tenantId);

        MyIncomeSummaryDTO dto = new MyIncomeSummaryDTO();
        dto.setEmpId(empId);
        dto.setTotalIncome(BigDecimal.ZERO);
        dto.setMonthIncome(BigDecimal.ZERO);
        dto.setTotalCount(0);

        if (empId == null) {
            return dto;
        }

        // 1) 员工姓名
        try {
            List<Map<String, Object>> empRows = jdbcTemplate.queryForList(
                "SELECT emp_name FROM sys_employee WHERE id = ? AND is_deleted = 0 LIMIT 1", empId);
            if (!empRows.isEmpty()) {
                dto.setEmpName((String) empRows.get(0).get("emp_name"));
            }
        } catch (Exception e) {
            log.warn("查询员工姓名失败: {}", e.getMessage());
        }

        // 2) 本月起止时间
        YearMonth ym = YearMonth.now();
        String monthStart = ym.atDay(1).atStartOfDay().toString().replace('T', ' ');
        String nextMonthStart = ym.plusMonths(1).atDay(1).atStartOfDay().toString().replace('T', ' ');

        // 3) 累计：已付款的报销单 pay_amount 之和（取自 finance_payment，金额来源更准确）
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT COALESCE(SUM(p.pay_amount),0) AS total_amount, COUNT(*) AS cnt, MAX(p.callback_time) AS last_time " +
                "FROM expense_bill b " +
                "JOIN finance_payment p ON p.bill_id = b.id AND p.pay_status = 1 AND p.is_deleted = 0 " +
                "WHERE b.tenant_id = ? AND b.emp_id = ? AND b.status = 6 AND b.is_deleted = 0",
                tenantId, empId);
            if (!rows.isEmpty()) {
                Map<String, Object> r = rows.get(0);
                Object t = r.get("total_amount");
                if (t instanceof BigDecimal) dto.setTotalIncome((BigDecimal) t);
                Object c = r.get("cnt");
                if (c instanceof Number) dto.setTotalCount(((Number) c).intValue());
                Object lt = r.get("last_time");
                if (lt instanceof LocalDateTime) dto.setLastIncomeTime((LocalDateTime) lt);
            }
        } catch (Exception e) {
            log.warn("查询员工累计收入失败: {}", e.getMessage());
        }

        // 4) 本月：回调时间在本月范围内的已付款金额
        try {
            BigDecimal m = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(p.pay_amount),0) " +
                "FROM expense_bill b " +
                "JOIN finance_payment p ON p.bill_id = b.id AND p.pay_status = 1 AND p.is_deleted = 0 " +
                "WHERE b.tenant_id = ? AND b.emp_id = ? AND b.status = 6 AND b.is_deleted = 0 " +
                "AND p.callback_time >= ? AND p.callback_time < ?",
                BigDecimal.class, tenantId, empId, monthStart, nextMonthStart);
            dto.setMonthIncome(m == null ? BigDecimal.ZERO : m);
        } catch (Exception e) {
            log.warn("查询员工本月收入失败: {}", e.getMessage());
        }

        return dto;
    }

    /**
     * 当前员工的收入流水列表（数据源：已付款的报销单）
     */
    public List<BankLedgerDTO> listMyIncome(String month, Integer page, Integer size) {
        Long tenantId = LoginUserContext.getTenantId();
        Long empId = LoginUserContext.getEmpId();
        safeTenant(tenantId);

        if (empId == null) {
            return new ArrayList<>();
        }

        StringBuilder sql = new StringBuilder(
            // 联 finance_payment 取企业卡 + 付款时间，联 sys_employee 取员工卡
            "SELECT b.id, b.bill_no AS biz_no, p.pay_amount AS amount, p.callback_time AS happened_time, " +
            "       p.card_id AS card_id, c.card_name, c.card_no AS card_no_full, " +
            "       b.emp_id, e.bank_card_no AS emp_card_no_full " +
            "FROM expense_bill b " +
            "JOIN finance_payment p ON p.bill_id = b.id AND p.pay_status = 1 AND p.is_deleted = 0 " +
            "LEFT JOIN finance_company_bank_card c ON c.id = p.card_id " +
            "LEFT JOIN sys_employee e ON e.id = b.emp_id " +
            "WHERE b.tenant_id = ? AND b.emp_id = ? AND b.status = 6 AND b.is_deleted = 0 ");
        List<Object> args = new ArrayList<>();
        args.add(tenantId);
        args.add(empId);
        if (month != null && !month.isEmpty()) {
            sql.append("AND DATE_FORMAT(p.callback_time, '%Y-%m') = ? ");
            args.add(month);
        }
        sql.append("ORDER BY p.callback_time DESC LIMIT ?, ?");
        args.add((page - 1) * size);
        args.add(size);

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql.toString(), args.toArray());
        List<BankLedgerDTO> result = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            BankLedgerDTO d = new BankLedgerDTO();
            d.setId(((Number) r.get("id")).longValue());
            d.setCardId(r.get("card_id") == null ? null : ((Number) r.get("card_id")).longValue());
            String cardNoFull = (String) r.get("card_no_full");
            d.setCardNoSnapshot(cardNoFull != null ? CompanyBankCardService.mask(cardNoFull) : null);
            d.setCardName((String) r.get("card_name"));
            d.setDirection(1); // 员工视角恒为"收入"
            d.setDirectionName("收入");
            d.setAmount((BigDecimal) r.get("amount"));
            d.setBizType("EXPENSE_PAYMENT");
            d.setBizId(((Number) r.get("id")).longValue());
            d.setBizNo((String) r.get("biz_no"));
            d.setEmpId(empId);
            String empCardFull = (String) r.get("emp_card_no_full");
            d.setEmpCardNoSnapshot(empCardFull != null ? CompanyBankCardService.mask(empCardFull) : null);
            d.setRemark("报销单已付款");
            Object ht = r.get("happened_time");
            if (ht instanceof LocalDateTime) d.setHappenedTime((LocalDateTime) ht);
            result.add(d);
        }
        return result;
    }
}
