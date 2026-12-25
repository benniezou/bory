package com.bory.outsource.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.outsource.domain.OsCostRecord;
import com.bory.outsource.domain.OsReconcileStatement;
import com.bory.outsource.domain.dto.OsStatementGenerateDTO;
import com.bory.outsource.domain.dto.OsStatementInvoiceDTO;
import com.bory.outsource.domain.dto.OsStatementPayDTO;
import com.bory.outsource.domain.vo.OsStatementDetailVO;
import com.bory.outsource.mapper.OsCostRecordMapper;
import com.bory.outsource.mapper.OsReconcileStatementMapper;
import com.bory.outsource.service.IOutsourceReconcileService;
import com.bory.scm.supplier.control.ScmSupplierControlBizType;
import com.bory.scm.supplier.control.service.IScmSupplierControlGuard;
import com.bory.scm.supplier.control.support.ScmSupplierControlModeSupport;
import com.bory.scm.supplier.domain.Supplier;
import com.bory.scm.supplier.service.ISupplierService;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * 委外月度对账服务实现。
 * <p>生成：按供应商 + 账期汇总 UNRECONCILED 费用（加工费 − 工废扣款 + 调账），
 * 落 DRAFT 并把费用行置 RECONCILED / 回写对账单号；账期唯一由 uk_os_statement_supplier_period 兜底。
 * 确认：锁单并锁费用行后四值比对，防止生成后费用被篡改；生成后才写入账期的残留费用并入后
 * 重算并留痕到 remark，置 CONFIRMED。
 * 开票/付款只做状态机推进，付款累计不超过应付。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class OutsourceReconcileServiceImpl implements IOutsourceReconcileService
{
    private static final String RULE_RECONCILE = "OUTSOURCE_RECONCILE";

    private static final String PERIOD_REGEX = "\\d{4}-\\d{2}";

    private static final String FEE_PROCESSING = "PROCESSING_FEE";

    private static final String FEE_DEDUCT = "MATERIAL_DEDUCT";

    private static final String FEE_ADJUST = "ADJUSTMENT";

    private static final String RECON_RECONCILED = "RECONCILED";

    private static final String DOC_DRAFT = "DRAFT";

    private static final String DOC_CONFIRMED = "CONFIRMED";

    private static final String DOC_INVOICED = "INVOICED";

    private static final String DOC_PARTIAL_PAID = "PARTIAL_PAID";

    private static final String DOC_PAID = "PAID";

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private static final int REMARK_MAX_LEN = 500;

    @Autowired
    private OsReconcileStatementMapper statementMapper;

    @Autowired
    private OsCostRecordMapper costRecordMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private ISupplierService supplierService;

    @Autowired
    private IScmSupplierControlGuard supplierControlGuard;

    @Autowired
    private ScmSupplierControlModeSupport controlModeSupport;

    @Override
    public IPage<OsReconcileStatement> selectStatementPage(Page<OsReconcileStatement> page,
            OsReconcileStatement query)
    {
        OsReconcileStatement q = query == null ? new OsReconcileStatement() : query;
        LambdaQueryWrapper<OsReconcileStatement> wrapper = new LambdaQueryWrapper<OsReconcileStatement>()
                .eq(q.getSupplierId() != null, OsReconcileStatement::getSupplierId, q.getSupplierId())
                .eq(StringUtils.hasText(q.getPeriod()), OsReconcileStatement::getPeriod, q.getPeriod())
                .eq(StringUtils.hasText(q.getStatementStatus()), OsReconcileStatement::getStatementStatus,
                        q.getStatementStatus());
        wrapper.orderByDesc(OsReconcileStatement::getGmtCreate).orderByDesc(OsReconcileStatement::getId);
        return statementMapper.selectPage(page, wrapper);
    }

    @Override
    public OsStatementDetailVO selectStatementDetail(Long id)
    {
        OsReconcileStatement statement = id == null ? null : statementMapper.selectById(id);
        if (statement == null)
        {
            throw new ServiceException("OS_STATEMENT_NOT_FOUND: 对账单不存在或已删除");
        }
        OsStatementDetailVO vo = new OsStatementDetailVO();
        vo.setStatement(statement);
        vo.setCosts(selectCostsByStatementNo(statement.getStatementNo()));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long generateStatement(OsStatementGenerateDTO dto, String operator)
    {
        if (dto == null || dto.getSupplierId() == null)
        {
            throw new ServiceException("OS_STATEMENT_SUPPLIER_REQUIRED: 供应商不能为空");
        }
        String period = dto.getPeriod() == null ? null : dto.getPeriod().trim();
        YearMonth yearMonth = parsePeriod(period);
        Supplier supplier = supplierService.selectSupplierById(dto.getSupplierId());
        if (supplier == null)
        {
            throw new ServiceException("OS_SUPPLIER_NOT_FOUND: 供应商不存在或已删除");
        }
        ScmSupplierControlModeSupport.Gate controlGate = controlModeSupport.gate(
                supplierControlGuard, dto.getSupplierId(), ScmSupplierControlBizType.OUTSOURCE, "outsource_statement_generate");
        if (controlGate.enforceBlocked())
        {
            throw new ServiceException("SCM 管控拦截：" + controlGate.blockReason());
        }
        if (statementMapper.selectBySupplierPeriod(dto.getSupplierId(), period) != null)
        {
            throw new ServiceException("OS_STATEMENT_DUPLICATE: 该供应商该账期已存在对账单");
        }
        List<OsCostRecord> rows = costRecordMapper.selectUnreconciled(dto.getSupplierId(),
                yearMonth.atDay(1), yearMonth.atEndOfMonth());
        if (rows == null || rows.isEmpty())
        {
            throw new ServiceException("OS_STATEMENT_COST_EMPTY: 该账期无未对账费用，无法生成对账单");
        }
        BigDecimal total = sumFee(rows, FEE_PROCESSING, false);
        BigDecimal deduct = sumFee(rows, FEE_DEDUCT, true);
        BigDecimal adjust = sumFee(rows, FEE_ADJUST, false);
        BigDecimal payable = total.subtract(deduct).add(adjust);
        if (payable.signum() <= 0)
        {
            throw new ServiceException("OS_STATEMENT_PAYABLE_INVALID: 应付金额必须大于 0，请先调整费用");
        }
        OsReconcileStatement statement = new OsReconcileStatement();
        statement.setStatementNo(businessCodeService.generate(RULE_RECONCILE));
        statement.setSupplierId(dto.getSupplierId());
        statement.setSupplierName(supplier.getSupplierName());
        statement.setPeriod(period);
        statement.setTotalAmount(total);
        statement.setDeductAmount(deduct);
        statement.setAdjustAmount(adjust);
        statement.setPayableAmount(payable);
        statement.setPaidAmount(ZERO);
        statement.setStatementStatus(DOC_DRAFT);
        statement.setRemark(dto.getRemark());
        statement.setCreateBy(operator);
        statement.setUpdateBy(operator);
        try
        {
            statementMapper.insert(statement);
        }
        catch (DuplicateKeyException e)
        {
            // 仅消化 uk_os_statement_supplier_period 并发冲突；锁定读可见并发刚提交的行，
            // statement_no 撞号（查不到账期行）必须显式失败
            if (statementMapper.selectBySupplierPeriodForUpdate(dto.getSupplierId(), period) == null)
            {
                throw e;
            }
            throw new ServiceException("OS_STATEMENT_DUPLICATE: 该供应商该账期已存在对账单");
        }
        for (OsCostRecord row : rows)
        {
            OsCostRecord update = new OsCostRecord();
            update.setId(row.getId());
            update.setReconcileStatus(RECON_RECONCILED);
            update.setReconcileNo(statement.getStatementNo());
            update.setUpdateBy(operator);
            costRecordMapper.updateById(update);
        }
        return statement.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmStatement(Long id, String operator)
    {
        OsReconcileStatement statement = lockStatement(id);
        requireStatus(statement, DOC_DRAFT);
        // 锁定已纳入的费用行并逐值比对，防止生成后费用被篡改（含换类不换总额）
        List<OsCostRecord> included = costRecordMapper.selectByReconcileNoForUpdate(statement.getStatementNo());
        if (included == null)
        {
            included = new ArrayList<>();
        }
        assertStatementAmounts(statement, included);
        // 并入生成后才写入该账期的费用（收货月早于判定月的迟到费用），保证账单完整且不永久悬挂
        YearMonth yearMonth = parsePeriod(statement.getPeriod());
        List<OsCostRecord> pending = costRecordMapper.selectUnreconciled(statement.getSupplierId(),
                yearMonth.atDay(1), yearMonth.atEndOfMonth());
        if (pending != null && !pending.isEmpty())
        {
            Set<Long> includedIds = new HashSet<>();
            for (OsCostRecord row : included)
            {
                includedIds.add(row.getId());
            }
            int merged = 0;
            for (OsCostRecord row : pending)
            {
                if (!includedIds.add(row.getId()))
                {
                    // 单号未清但状态回退：只修复状态，不重复计入金额
                    OsCostRecord repair = new OsCostRecord();
                    repair.setId(row.getId());
                    repair.setReconcileStatus(RECON_RECONCILED);
                    repair.setReconcileNo(statement.getStatementNo());
                    repair.setUpdateBy(operator);
                    costRecordMapper.updateById(repair);
                    continue;
                }
                OsCostRecord update = new OsCostRecord();
                update.setId(row.getId());
                update.setReconcileStatus(RECON_RECONCILED);
                update.setReconcileNo(statement.getStatementNo());
                update.setUpdateBy(operator);
                costRecordMapper.updateById(update);
                included.add(row);
                merged++;
            }
            if (merged > 0)
            {
                BigDecimal before = nz(statement.getPayableAmount());
                applyAmounts(statement, included);
                statement.setRemark(appendRemark(statement.getRemark(),
                        "确认并入账期残留费用 " + merged + " 笔，应付 " + before.toPlainString()
                                + "→" + nz(statement.getPayableAmount()).toPlainString() + "（" + operator + "）"));
            }
        }
        if (nz(statement.getPayableAmount()).signum() <= 0)
        {
            throw new ServiceException("OS_STATEMENT_PAYABLE_INVALID: 应付金额必须大于 0，请先调整费用");
        }
        statement.setStatementStatus(DOC_CONFIRMED);
        statement.setConfirmedBy(operator);
        statement.setConfirmedTime(new Date());
        statement.setUpdateBy(operator);
        statementMapper.updateById(statement);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void invoiceStatement(Long id, OsStatementInvoiceDTO dto, String operator)
    {
        OsReconcileStatement statement = lockStatement(id);
        requireStatus(statement, DOC_CONFIRMED);
        if (dto == null || !StringUtils.hasText(dto.getInvoiceNo()))
        {
            throw new ServiceException("OS_STATEMENT_INVOICE_REQUIRED: 发票号不能为空");
        }
        statement.setInvoiceNo(dto.getInvoiceNo().trim());
        statement.setInvoiceDate(dto.getInvoiceDate() == null ? LocalDate.now() : dto.getInvoiceDate());
        statement.setStatementStatus(DOC_INVOICED);
        statement.setUpdateBy(operator);
        statementMapper.updateById(statement);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void payStatement(Long id, OsStatementPayDTO dto, String operator)
    {
        OsReconcileStatement statement = lockStatement(id);
        requireStatus(statement, DOC_INVOICED, DOC_PARTIAL_PAID);
        BigDecimal raw = dto == null ? null : dto.getAmount();
        if (raw == null || raw.signum() <= 0)
        {
            throw new ServiceException("OS_STATEMENT_PAY_INVALID: 付款金额必须大于 0");
        }
        if (raw.stripTrailingZeros().scale() > 2)
        {
            throw new ServiceException("OS_STATEMENT_PAY_INVALID: 付款金额最多 2 位小数");
        }
        BigDecimal amount = raw.setScale(2, RoundingMode.HALF_UP);
        BigDecimal paid = nz(statement.getPaidAmount()).add(amount);
        BigDecimal payable = nz(statement.getPayableAmount());
        if (paid.compareTo(payable) > 0)
        {
            throw new ServiceException("OS_STATEMENT_PAY_EXCEED: 累计付款超过应付金额");
        }
        statement.setPaidAmount(paid);
        statement.setStatementStatus(paid.compareTo(payable) >= 0 ? DOC_PAID : DOC_PARTIAL_PAID);
        statement.setUpdateBy(operator);
        statementMapper.updateById(statement);
    }

    private YearMonth parsePeriod(String period)
    {
        if (!StringUtils.hasText(period) || !period.matches(PERIOD_REGEX))
        {
            throw new ServiceException("OS_STATEMENT_PERIOD_INVALID: 账期格式必须为 yyyy-MM");
        }
        try
        {
            return YearMonth.parse(period);
        }
        catch (DateTimeParseException e)
        {
            throw new ServiceException("OS_STATEMENT_PERIOD_INVALID: 账期格式必须为 yyyy-MM");
        }
    }

    private List<OsCostRecord> selectCostsByStatementNo(String statementNo)
    {
        return costRecordMapper.selectList(new LambdaQueryWrapper<OsCostRecord>()
                .eq(OsCostRecord::getReconcileNo, statementNo)
                .orderByAsc(OsCostRecord::getId));
    }

    private void assertStatementAmounts(OsReconcileStatement statement, List<OsCostRecord> rows)
    {
        BigDecimal total = sumFee(rows, FEE_PROCESSING, false);
        BigDecimal deduct = sumFee(rows, FEE_DEDUCT, true);
        BigDecimal adjust = sumFee(rows, FEE_ADJUST, false);
        BigDecimal payable = total.subtract(deduct).add(adjust);
        if (total.compareTo(nz(statement.getTotalAmount())) != 0
                || deduct.compareTo(nz(statement.getDeductAmount())) != 0
                || adjust.compareTo(nz(statement.getAdjustAmount())) != 0
                || payable.compareTo(nz(statement.getPayableAmount())) != 0)
        {
            throw new ServiceException("OS_STATEMENT_AMOUNT_MISMATCH: 对账金额与费用明细合计不一致，请重新生成");
        }
    }

    private void applyAmounts(OsReconcileStatement statement, List<OsCostRecord> rows)
    {
        BigDecimal total = sumFee(rows, FEE_PROCESSING, false);
        BigDecimal deduct = sumFee(rows, FEE_DEDUCT, true);
        BigDecimal adjust = sumFee(rows, FEE_ADJUST, false);
        statement.setTotalAmount(total);
        statement.setDeductAmount(deduct);
        statement.setAdjustAmount(adjust);
        statement.setPayableAmount(total.subtract(deduct).add(adjust));
    }

    private static String appendRemark(String origin, String append)
    {
        if (append.length() >= REMARK_MAX_LEN)
        {
            return append.substring(0, REMARK_MAX_LEN);
        }
        if (!StringUtils.hasText(origin))
        {
            return append;
        }
        int keep = REMARK_MAX_LEN - append.length() - 1;
        String head = origin.length() > keep ? origin.substring(0, keep) : origin;
        return head + "；" + append;
    }

    private OsReconcileStatement lockStatement(Long id)
    {
        OsReconcileStatement statement = id == null ? null : statementMapper.selectByIdForUpdate(id);
        if (statement == null)
        {
            throw new ServiceException("OS_STATEMENT_NOT_FOUND: 对账单不存在或已删除");
        }
        return statement;
    }

    private void requireStatus(OsReconcileStatement statement, String... allowed)
    {
        for (String status : allowed)
        {
            if (status.equals(statement.getStatementStatus()))
            {
                return;
            }
        }
        throw new ServiceException("OS_STATEMENT_STATUS_INVALID: 当前状态["
                + statement.getStatementStatus() + "]不允许该操作");
    }

    private BigDecimal sumFee(List<OsCostRecord> rows, String feeType, boolean negate)
    {
        BigDecimal sum = ZERO;
        for (OsCostRecord row : rows)
        {
            if (feeType.equals(row.getFeeType()))
            {
                BigDecimal amount = nz(row.getAmount());
                sum = sum.add(negate ? amount.negate() : amount);
            }
        }
        return sum;
    }

    private BigDecimal nz(BigDecimal value)
    {
        return value == null ? ZERO : value;
    }
}
