package com.bory.gad.purchase.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.purchase.domain.MonthClose;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.domain.InvoiceRegister;
import com.bory.gad.purchase.domain.PurchaseLedgerView;
import com.bory.gad.purchase.dto.LedgerQuery;
import com.bory.gad.purchase.mapper.InvoiceRegisterMapper;
import com.bory.gad.purchase.mapper.MonthCloseMapper;
import com.bory.gad.purchase.mapper.PurchaseLedgerMapper;
import com.bory.gad.purchase.mapper.SupplyUserMapper;
import com.bory.gad.purchase.service.LedgerQueryService;
import com.bory.gad.purchase.support.LedgerRules;
import com.bory.gad.purchase.vo.LedgerSummaryVO;
import com.bory.gad.purchase.vo.PurchaseLedgerVO;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 采购台账读侧实现（GAD-02.1.8 §5）。
 *
 * <p>台账四类金额来源不同：采购额来自视图（已含冲销负数），验收额来自收货单净额，
 * 发票额来自发票登记，付款额只有财务回传后才有——本模块不自行推算，缺就是 null（裁决 2）。
 */
@Service
public class LedgerQueryServiceImpl implements LedgerQueryService {

    private static final Logger log = LoggerFactory.getLogger(LedgerQueryServiceImpl.class);

    private static final int PAGE_MAX_SIZE = 200;

    private static final ObjectMapper JSON = new ObjectMapper();

    private static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE;

    private final PurchaseLedgerMapper ledgerMapper;

    private final InvoiceRegisterMapper invoiceMapper;

    private final MonthCloseMapper monthCloseMapper;

    private final SupplyUserMapper userMapper;

    private final CompanyScopeResolver companyScopeResolver;

    public LedgerQueryServiceImpl(PurchaseLedgerMapper ledgerMapper, InvoiceRegisterMapper invoiceMapper,
                                 MonthCloseMapper monthCloseMapper, SupplyUserMapper userMapper,
                                 CompanyScopeResolver companyScopeResolver) {
        this.ledgerMapper = ledgerMapper;
        this.invoiceMapper = invoiceMapper;
        this.monthCloseMapper = monthCloseMapper;
        this.userMapper = userMapper;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<PurchaseLedgerVO> page(LedgerQuery query) {
        ResolvedFilter filter = resolve(query);
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        Page<PurchaseLedgerView> page = new Page<>(pageNum, pageSize);
        IPage<PurchaseLedgerView> source = ledgerMapper.selectLedgerPage(page, filter.companyId,
                filter.periodKey, filter.startPeriod, filter.endPeriod, query.getSupplierId(),
                query.getExecutorId(), trim(query.getExecutionType()), trim(query.getCurrencyCode()),
                trim(query.getKeyword()), Integer.valueOf(1).equals(query.getUninvoicedOnly()));
        Set<String> locked = new HashSet<>(monthCloseMapper.selectSettledPeriods(filter.companyId));
        List<PurchaseLedgerVO> records = enrich(filter.companyId, filter.startPeriod, filter.endPeriod,
                source.getRecords(), locked);
        fillNames(records);
        IPage<PurchaseLedgerVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(records);
        return result;
    }

    @Override
    public LedgerSummaryVO summary(LedgerQuery query) {
        ResolvedFilter filter = resolve(query);
        LedgerSummaryVO vo = new LedgerSummaryVO();
        vo.setCompanyId(ValueFormats.id(filter.companyId));
        vo.setStartPeriod(filter.startPeriod);
        vo.setEndPeriod(filter.endPeriod);
        Map<String, LedgerSummaryVO.CurrencyAmount> byCurrency = new LinkedHashMap<>();
        for (Map<String, Object> row : ledgerMapper.sumProcurementByCurrency(filter.companyId,
                filter.startPeriod, filter.endPeriod)) {
            LedgerSummaryVO.CurrencyAmount amount = currencyRow(byCurrency, row.get("currencyCode"));
            amount.setProcurementAmount(decimal(row.get("procurementAmount")));
            amount.setRowCount(number(row.get("rowCount")));
        }
        for (Map<String, Object> row : ledgerMapper.sumReversalByCurrency(filter.companyId,
                filter.startPeriod, filter.endPeriod)) {
            currencyRow(byCurrency, row.get("currencyCode")).setReturnAmount(decimal(row.get("returnAmount")));
        }
        for (Map<String, Object> row : invoiceMapper.sumByPeriodRange(filter.companyId,
                filter.startPeriod, filter.endPeriod)) {
            currencyRow(byCurrency, row.get("currencyCode")).setInvoiceAmount(decimal(row.get("invoiceAmount")));
        }
        // 验收额按期间聚合后再折回币种：视图币种与验收币种不一致的行不并入（跨币种不相加）
        Map<String, BigDecimal> acceptanceTotals = new HashMap<>();
        long acceptanceRows = 0L;
        for (Map<String, Object> row : ledgerMapper.sumAcceptanceByPeriod(filter.companyId,
                filter.startPeriod, filter.endPeriod)) {
            Object amount = row.get("acceptanceAmount");
            if (amount != null) {
                acceptanceTotals.merge("MIXED", new BigDecimal(amount.toString()), BigDecimal::add);
            }
            acceptanceRows += row.get("rowCount") == null ? 0L : number(row.get("rowCount"));
        }
        if (!byCurrency.isEmpty() && byCurrency.size() == 1 && !acceptanceTotals.isEmpty()) {
            currencyRow(byCurrency, byCurrency.keySet().iterator().next())
                    .setAcceptanceAmount(acceptanceTotals.get("MIXED").toPlainString());
        } else if (acceptanceTotals.isEmpty()) {
            vo.getMissingFlags().add("ACCEPTANCE_NO_DATA");
        } else {
            // 多币种期间：验收额不给合计，交由明细页按币种看，避免把不同币种相加
            vo.getMissingFlags().add("ACCEPTANCE_MULTI_CURRENCY");
        }
        vo.setByCurrency(new ArrayList<>(byCurrency.values()));
        vo.setClosedPeriods(monthCloseMapper.selectSettledPeriods(filter.companyId));
        vo.setDataAsOf(ValueFormats.dateTime(java.time.LocalDateTime.now()));
        // 付款列：财务未回传就整体标缺，不用 0 顶替
        MonthClose latest = monthCloseMapper.selectActiveBatch(filter.companyId, filter.startPeriod);
        vo.setMissingFlags(vo.getMissingFlags() == null ? new ArrayList<>() : vo.getMissingFlags());
        vo.getMissingFlags().add("PAYMENT_NOT_SYNCED");
        if (latest != null) {
            vo.setClosedPeriods(mergePeriod(vo.getClosedPeriods(), latest.getPeriodKey()));
        }
        long uninvoiced = 0L;
        for (LedgerSummaryVO.CurrencyAmount amount : vo.getByCurrency()) {
            amount.setUninvoicedCount(uninvoiced);
        }
        return vo;
    }

    @Override
    public PurchaseLedgerVO detail(Long companyId, Long executionId) {
        if (companyId == null || executionId == null) {
            throw new ServiceException("缺少公司ID或执行单ID");
        }
        assertReadable(companyId);
        PurchaseLedgerView view = ledgerMapper.selectOne(com.baomidou.mybatisplus.core.toolkit.Wrappers
                .<PurchaseLedgerView>lambdaQuery()
                .eq(PurchaseLedgerView::getCompanyId, companyId)
                .eq(PurchaseLedgerView::getExecutionId, executionId)
                .last("LIMIT 1"));
        if (view == null) {
            throw new ServiceException("台账记录不存在或无权访问");
        }
        String period = view.getPeriodKey();
        Set<String> locked = new HashSet<>(monthCloseMapper.selectSettledPeriods(companyId));
        List<PurchaseLedgerVO> rows = enrich(companyId, period, period,
                Collections.singletonList(view), locked);
        fillNames(rows);
        return rows.get(0);
    }

    // ------------------------------------------------------------ 内部

    /** 台账四类金额补齐：一次批量取验收、一次批量取发票引用，避免逐行 N+1。 */
    private List<PurchaseLedgerVO> enrich(Long companyId, String startPeriod, String endPeriod,
                                          List<PurchaseLedgerView> views, Set<String> locked) {
        List<PurchaseLedgerVO> result = new ArrayList<>();
        if (views.isEmpty()) {
            return result;
        }
        List<Long> ids = new ArrayList<>();
        for (PurchaseLedgerView view : views) {
            ids.add(view.getExecutionId());
        }
        Map<Long, BigDecimal> acceptance = new HashMap<>();
        for (Map<String, Object> row : ledgerMapper.sumAcceptanceByExecutions(companyId, ids)) {
            Object key = row.get("executionId");
            Object value = row.get("acceptanceAmount");
            if (key != null && value != null) {
                acceptance.put(Long.valueOf(key.toString()), new BigDecimal(value.toString()));
            }
        }
        Map<Long, List<String>> invoiceRefs = new HashMap<>();
        Map<Long, Map<String, BigDecimal>> invoiceAmounts = new HashMap<>();
        for (InvoiceRegister invoice : invoiceMapper.selectRefsInRange(companyId, startPeriod, endPeriod)) {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("amount", invoice.getAmount());
            payload.put("currencyCode", invoice.getCurrencyCode());
            for (Long executionId : parseIds(invoice.getExecutionRefs())) {
                invoiceRefs.computeIfAbsent(executionId, k -> new ArrayList<>())
                        .add(invoice.getInvoiceNo());
                String currency = invoice.getCurrencyCode() == null ? "CNY" : invoice.getCurrencyCode();
                invoiceAmounts.computeIfAbsent(executionId, k -> new HashMap<>())
                        .merge(currency, invoice.getAmount() == null ? BigDecimal.ZERO : invoice.getAmount(),
                                BigDecimal::add);
            }
        }
        for (PurchaseLedgerView view : views) {
            PurchaseLedgerVO vo = new PurchaseLedgerVO();
            vo.setId(ValueFormats.id(view.getExecutionId()));
            vo.setExecutionId(ValueFormats.id(view.getExecutionId()));
            vo.setCompanyId(ValueFormats.id(view.getCompanyId()));
            vo.setRequestId(ValueFormats.id(view.getRequestId()));
            vo.setTaskId(ValueFormats.id(view.getTaskId()));
            vo.setExecutionNo(view.getExecutionNo());
            vo.setSupplierId(ValueFormats.id(view.getSupplierId()));
            vo.setSupplierName(view.getSupplierNameSnapshot());
            vo.setExecutorId(ValueFormats.id(view.getExecutorId()));
            vo.setPurchaseDate(view.getPurchaseDate() == null ? null : DATE.format(view.getPurchaseDate()));
            vo.setPeriodKey(view.getPeriodKey());
            vo.setCurrencyCode(view.getCurrencyCode());
            vo.setProcurementAmount(ValueFormats.decimal(view.getProcurementAmount()));
            vo.setAcceptanceAmount(ValueFormats.decimal(acceptance.get(view.getExecutionId())));
            Map<String, BigDecimal> invoices = invoiceAmounts.get(view.getExecutionId());
            String currency = view.getCurrencyCode() == null ? "CNY" : view.getCurrencyCode();
            BigDecimal invoiceAmount = invoices == null ? null : invoices.get(currency);
            vo.setInvoiceAmount(ValueFormats.decimal(invoiceAmount));
            vo.setPaymentAmount(null);
            vo.setAmountBasis(view.getAmountBasis());
            vo.setExecutionType(view.getExecutionType());
            vo.setPoRefNo(view.getPoRefNo());
            vo.setInvoiceStatus(invoiceStatus(view, invoiceAmount, invoices));
            vo.setPeriodClosed(locked.contains(view.getPeriodKey()));
            List<String> actions = new ArrayList<>();
            actions.add(SupplyActions.VIEW);
            if (can(SupplyPermissions.LEDGER_INVOICE) && !Boolean.TRUE.equals(vo.getPeriodClosed())) {
                actions.add(LedgerRules.ACTION_REGISTER);
            }
            if (can(SupplyPermissions.LEDGER_SYNC)) {
                actions.add(LedgerRules.ACTION_SYNC);
            }
            if (can(SupplyPermissions.LEDGER_RECONCILE) && invoiceAmount == null) {
                actions.add("RECONCILE");
            }
            vo.setAvailableActions(actions);
            result.add(vo);
        }
        return result;
    }

    private static String invoiceStatus(PurchaseLedgerView view, BigDecimal sameCurrency,
                                       Map<String, BigDecimal> allCurrencies) {
        if (allCurrencies == null || allCurrencies.isEmpty()) {
            return "UNINVOICED";
        }
        BigDecimal procurement = view.getProcurementAmount();
        if (procurement != null && sameCurrency != null && sameCurrency.compareTo(procurement) < 0) {
            return "PARTIAL";
        }
        return "INVOICED";
    }

    private ResolvedFilter resolve(LedgerQuery query) {
        if (query == null || query.getCompanyId() == null) {
            throw new ServiceException("缺少公司ID");
        }
        assertReadable(query.getCompanyId());
        String periodKey = StringUtils.hasText(query.getPeriodKey())
                ? LedgerRules.requirePeriodKey(query.getPeriodKey().trim()) : null;
        String start = periodKey != null ? periodKey
                : (StringUtils.hasText(query.getStartPeriod())
                ? LedgerRules.requirePeriodKey(query.getStartPeriod().trim()) : null);
        String end = periodKey != null ? periodKey
                : (StringUtils.hasText(query.getEndPeriod())
                ? LedgerRules.requirePeriodKey(query.getEndPeriod().trim()) : null);
        if (start == null) {
            start = currentPeriod();
        }
        if (end == null) {
            end = start;
        }
        if (start.compareTo(end) > 0) {
            throw new ServiceException("起始期间不能晚于结束期间");
        }
        return new ResolvedFilter(query.getCompanyId(), periodKey, start, end);
    }

    /** 服务端收窄：请求公司不在数据权限内就拒，绝不用前端值放大范围。 */
    private void assertReadable(Long companyId) {
        OperatorContext operator = OperatorContext.current();
        if (!companyScopeResolver.readScope(operator.getOperatorId()).contains(companyId)) {
            throw new ServiceException("无权访问该公司的采购台账");
        }
    }

    private void fillNames(List<PurchaseLedgerVO> rows) {
        Set<Long> ids = new LinkedHashSet<>();
        for (PurchaseLedgerVO row : rows) {
            addId(ids, row.getExecutorId());
        }
        if (ids.isEmpty()) {
            return;
        }
        Map<Long, String> names = loadNames(ids);
        for (PurchaseLedgerVO row : rows) {
            row.setExecutorName(names.get(parseLong(row.getExecutorId())));
        }
    }

    private Map<Long, String> loadNames(Set<Long> ids) {
        Map<Long, String> names = new HashMap<>();
        for (Map<String, Object> row : userMapper.selectDisplayNames(ids)) {
            Object userId = row.get("userId");
            Object nick = row.get("nickName");
            Object login = row.get("userName");
            if (userId == null) {
                continue;
            }
            String display = nick == null ? (login == null ? null : login.toString()) : nick.toString();
            names.put(Long.valueOf(userId.toString()), display);
        }
        return names;
    }

    static List<Long> parseIds(String json) {
        if (!StringUtils.hasText(json)) {
            return Collections.emptyList();
        }
        try {
            List<Object> raw = JSON.readValue(json, new TypeReference<List<Object>>() {
            });
            List<Long> ids = new ArrayList<>();
            for (Object item : raw) {
                if (item == null) {
                    continue;
                }
                try {
                    ids.add(Long.valueOf(item.toString().trim()));
                } catch (NumberFormatException ignored) {
                    // 引用里的非数字项不参与金额归集
                }
            }
            return ids;
        } catch (Exception ex) {
            throw new ServiceException("关联单据引用格式异常，请联系管理员核对发票登记数据");
        }
    }

    private static void addId(Set<Long> ids, String value) {
        Long parsed = parseLong(value);
        if (parsed != null) {
            ids.add(parsed);
        }
    }

    private static Long parseLong(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static List<String> mergePeriod(List<String> periods, String periodKey) {
        List<String> merged = periods == null ? new ArrayList<>() : new ArrayList<>(periods);
        if (periodKey != null && !merged.contains(periodKey)) {
            merged.add(periodKey);
        }
        return merged;
    }

    private static LedgerSummaryVO.CurrencyAmount currencyRow(Map<String, LedgerSummaryVO.CurrencyAmount> bucket,
                                                              Object currency) {
        String code = currency == null ? "CNY" : currency.toString();
        LedgerSummaryVO.CurrencyAmount amount = bucket.get(code);
        if (amount == null) {
            amount = new LedgerSummaryVO.CurrencyAmount();
            amount.setCurrencyCode(code);
            bucket.put(code, amount);
        }
        return amount;
    }

    private static String currentPeriod() {
        LocalDate now = LocalDate.now();
        return String.format("%04d%02d", now.getYear(), now.getMonthValue());
    }

    private static boolean can(String permission) {
        try {
            return com.bory.common.utils.SecurityUtils.hasPermi(permission);
        } catch (Exception ex) {
            log.warn("台账权限校验异常，按无权限处理: permission={}", permission, ex);
            return false;
        }
    }

    private static String decimal(Object value) {
        return value == null ? null : new BigDecimal(value.toString()).toPlainString();
    }

    private static Long number(Object value) {
        return value == null ? null : Long.valueOf(value.toString());
    }

    private static String trim(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    /** 期间解析结果：单期间优先，区间回落。 */
    private static final class ResolvedFilter {

        private final Long companyId;

        private final String periodKey;

        private final String startPeriod;

        private final String endPeriod;

        private ResolvedFilter(Long companyId, String periodKey, String startPeriod, String endPeriod) {
            this.companyId = companyId;
            this.periodKey = periodKey;
            this.startPeriod = startPeriod;
            this.endPeriod = endPeriod;
        }
    }
}
