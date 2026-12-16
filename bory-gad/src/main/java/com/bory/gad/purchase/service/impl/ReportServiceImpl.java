package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScope;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.purchase.domain.MonthClose;
import com.bory.gad.purchase.domain.PurchaseLedgerView;
import com.bory.gad.purchase.domain.PurchaseTask;
import com.bory.gad.purchase.domain.ReportExportLog;
import com.bory.gad.purchase.dto.ReportQuery;
import com.bory.gad.purchase.mapper.BusinessExceptionMapper;
import com.bory.gad.purchase.mapper.InvoiceRegisterMapper;
import com.bory.gad.purchase.mapper.MonthCloseMapper;
import com.bory.gad.purchase.mapper.PurchaseLedgerMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskMapper;
import com.bory.gad.purchase.mapper.ReconciliationDiffMapper;
import com.bory.gad.purchase.mapper.ReportExportLogMapper;
import com.bory.gad.purchase.mapper.SupplyUserMapper;
import com.bory.gad.purchase.service.ReportService;
import com.bory.gad.purchase.support.LedgerRules;
import com.bory.gad.purchase.vo.ReportVO;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 采购报表实现（GAD-02.1.9 冻结口径）。
 *
 * <p>只读聚合，一律走 {@code v_gad_purchase_ledger} 与既有表；报表编号固定 PR-01~PR-10
 * （目录外拒绝，D01/G1）。跨币种永不相加：所有金额行按币种分块输出，排名先分组再排
 * （§4.3）；金额字符串原样 toPlainString，付款缺失为 null 不写 0（裁决 7）；
 * 比率分子/分母缺失或分母为 0 输出 null（前端显示「—」），禁止 double 与除零。
 * 下钻重新做数据范围校验，不继承上游过滤（§8 穿透鉴权）。导出必落 gad_report_export_log。
 */
@Service
public class ReportServiceImpl implements ReportService {

    /** 单次导出的期间展开上限：超过要求收窄区间，不做无界扫描。 */
    private static final int MAX_PERIOD_SPAN = 24;

    private static final int DRILL_PAGE_MAX = 200;

    private final PurchaseLedgerMapper ledgerMapper;

    private final InvoiceRegisterMapper invoiceMapper;

    private final MonthCloseMapper monthCloseMapper;

    private final ReconciliationDiffMapper diffMapper;

    private final BusinessExceptionMapper exceptionMapper;

    private final PurchaseTaskMapper taskMapper;

    private final ReportExportLogMapper exportLogMapper;

    private final SupplyUserMapper userMapper;

    private final CompanyScopeResolver companyScopeResolver;

    private final ObjectMapper objectMapper;

    public ReportServiceImpl(PurchaseLedgerMapper ledgerMapper, InvoiceRegisterMapper invoiceMapper,
                             MonthCloseMapper monthCloseMapper, ReconciliationDiffMapper diffMapper,
                             BusinessExceptionMapper exceptionMapper, PurchaseTaskMapper taskMapper,
                             ReportExportLogMapper exportLogMapper, SupplyUserMapper userMapper,
                             CompanyScopeResolver companyScopeResolver, ObjectMapper objectMapper) {
        this.ledgerMapper = ledgerMapper;
        this.invoiceMapper = invoiceMapper;
        this.monthCloseMapper = monthCloseMapper;
        this.diffMapper = diffMapper;
        this.exceptionMapper = exceptionMapper;
        this.taskMapper = taskMapper;
        this.exportLogMapper = exportLogMapper;
        this.userMapper = userMapper;
        this.companyScopeResolver = companyScopeResolver;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------ 目录

    @Override
    public List<Map<String, String>> catalog() {
        List<Map<String, String>> result = new ArrayList<>();
        for (Map.Entry<String, String> entry : LedgerRules.reportCatalog().entrySet()) {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("reportCode", entry.getKey());
            item.put("reportName", entry.getValue());
            result.add(item);
        }
        return result;
    }

    // ------------------------------------------------------------ 取数入口

    @Override
    public ReportVO query(ReportQuery query) {
        Prepared p = prepare(query);
        ReportVO vo = newVo(p);
        switch (p.reportCode) {
            case "PR-01":
                buildMonthly(vo, p);
                break;
            case "PR-02":
                buildSupplierMonthly(vo, p);
                break;
            case "PR-03":
                buildSupplierDetail(vo, p);
                break;
            case "PR-04":
                buildExecutorMonthly(vo, p);
                break;
            case "PR-05":
                buildCategory(vo, p);
                break;
            case "PR-06":
                buildOpenTasks(vo, p);
                break;
            case "PR-07":
                buildPayableCheck(vo, p);
                break;
            case "PR-08":
                buildSupplierRank(vo, p);
                break;
            case "PR-09":
                buildBudget(vo, p);
                break;
            case "PR-10":
                buildDiff(vo, p);
                break;
            default:
                throw new ServiceException("报表取数未实现：" + p.reportCode);
        }
        vo.setTotalRows((long) vo.getRows().size());
        vo.setTruncated(false);
        return vo;
    }

    @Override
    public ReportVO drillSupplierDetail(ReportQuery query) {
        Prepared p = prepare(query);
        Long supplierId = p.query.getDrillSupplierId() != null
                ? p.query.getDrillSupplierId() : p.query.getSupplierId();
        if (supplierId == null) {
            throw new ServiceException("供应商下钻必须指定供应商ID（穿透鉴权不接受无锚点下钻）");
        }
        ReportVO vo = newVo(p);
        vo.setReportName(LedgerRules.reportName(p.reportCode) + "·供应商下钻");
        vo.setColumns(Arrays.asList(
                new ReportVO.Column("executionNo", "执行单号", "CODE"),
                new ReportVO.Column("periodKey", "期间", "CODE"),
                new ReportVO.Column("purchaseDate", "采购日期", "DATE"),
                new ReportVO.Column("currencyCode", "币种", "CODE"),
                new ReportVO.Column("executionType", "采购方式", "CODE"),
                new ReportVO.Column("procurementAmount", "采购发生额", "AMOUNT"),
                new ReportVO.Column("amountBasis", "金额口径", "CODE")));
        long pageSize = p.query.getPageSize() <= 0L ? 100L
                : Math.min(p.query.getPageSize(), DRILL_PAGE_MAX);
        IPage<PurchaseLedgerView> page = ledgerMapper.selectLedgerPage(
                new Page<>(Math.max(p.query.getPageNum(), 1L), pageSize), p.companyId, p.periodKey,
                p.startPeriod, p.endPeriod, supplierId, p.query.getExecutorId(), null,
                trim(p.query.getCurrencyCode()), null, false);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (PurchaseLedgerView view : page.getRecords()) {
            rows.add(row("executionNo", view.getExecutionNo(),
                    "periodKey", view.getPeriodKey(),
                    "purchaseDate", view.getPurchaseDate() == null ? null : view.getPurchaseDate().toString(),
                    "currencyCode", view.getCurrencyCode(),
                    "executionType", view.getExecutionType(),
                    "procurementAmount", plain(view.getProcurementAmount()),
                    "amountBasis", view.getAmountBasis()));
        }
        vo.setRows(rows);
        vo.setTotalRows(page.getTotal());
        vo.setTruncated(page.getTotal() > rows.size());
        return vo;
    }

    @Override
    public ReportVO drillExecution(ReportQuery query) {
        Prepared p = prepare(query);
        Long executionId = p.query.getDrillExecutionId();
        if (executionId == null) {
            throw new ServiceException("台账行下钻必须指定执行单ID");
        }
        // 二次校验：视图行存在性与公司归属重新校验，不因“从汇总页进来”放行（PR-RPT-015）
        if (ledgerMapper.countLedgerRow(p.companyId, executionId) <= 0L) {
            throw new ServiceException("无权下钻该台账行或记录不存在");
        }
        PurchaseLedgerView view = ledgerMapper.selectOne(Wrappers.<PurchaseLedgerView>lambdaQuery()
                .eq(PurchaseLedgerView::getCompanyId, p.companyId)
                .eq(PurchaseLedgerView::getExecutionId, executionId)
                .last("LIMIT 1"));
        ReportVO vo = newVo(p);
        vo.setReportName(LedgerRules.reportName(p.reportCode) + "·执行单下钻");
        vo.setColumns(Arrays.asList(
                new ReportVO.Column("executionNo", "执行单号", "CODE"),
                new ReportVO.Column("supplierName", "供应商", "TEXT"),
                new ReportVO.Column("periodKey", "期间", "CODE"),
                new ReportVO.Column("currencyCode", "币种", "CODE"),
                new ReportVO.Column("procurementAmount", "采购发生额", "AMOUNT"),
                new ReportVO.Column("poRefNo", "采购订单号", "CODE")));
        List<Map<String, Object>> rows = new ArrayList<>();
        if (view != null) {
            rows.add(row("executionNo", view.getExecutionNo(),
                    "supplierName", view.getSupplierNameSnapshot(),
                    "periodKey", view.getPeriodKey(),
                    "currencyCode", view.getCurrencyCode(),
                    "procurementAmount", plain(view.getProcurementAmount()),
                    "poRefNo", view.getPoRefNo()));
        }
        vo.setRows(rows);
        vo.setTotalRows((long) rows.size());
        vo.setTruncated(false);
        return vo;
    }

    // ------------------------------------------------------------ PR-01 / PR-09：期间 × 币种

    private void buildMonthly(ReportVO vo, Prepared p) {
        vo.setColumns(Arrays.asList(
                new ReportVO.Column("periodKey", "期间", "CODE"),
                new ReportVO.Column("currencyCode", "币种", "CODE"),
                new ReportVO.Column("procurementAmount", "采购发生净额", "AMOUNT"),
                new ReportVO.Column("acceptanceAmount", "验收金额", "AMOUNT"),
                new ReportVO.Column("invoiceAmount", "发票金额", "AMOUNT"),
                new ReportVO.Column("paymentAmount", "财务付款金额", "AMOUNT"),
                new ReportVO.Column("rowCount", "笔数", "COUNT"),
                new ReportVO.Column("note", "标注", "TEXT")));
        List<Map<String, Object>> rows = new ArrayList<>();
        Map<String, Long> openByStatus = new HashMap<>();
        for (Map<String, Object> statusRow : exceptionMapper.groupByStatus(p.companyId)) {
            Object status = statusRow.get("status");
            if (status != null && !LedgerRules.EX_CLOSED.equals(status.toString())
                    && !LedgerRules.EX_CANCELLED.equals(status.toString())) {
                Object count = statusRow.get("rowCount");
                openByStatus.merge("OPEN", count == null ? 0L : number(count), Long::sum);
            }
        }
        for (String period : periods(p.startPeriod, p.endPeriod)) {
            Map<String, Map<String, Object>> byCurrency = new LinkedHashMap<>();
            for (Map<String, Object> src : ledgerMapper.sumProcurementByPeriod(p.companyId, period)) {
                Map<String, Object> target = currencyRow(byCurrency, src.get("currencyCode"), period);
                target.put("procurementAmount", plain(src.get("procurementAmount")));
                target.put("rowCount", number(src.get("rowCount")));
            }
            for (Map<String, Object> src : ledgerMapper.sumAcceptanceByPeriodCurrency(p.companyId,
                    period, period)) {
                currencyRow(byCurrency, src.get("currencyCode"), period)
                        .put("acceptanceAmount", plain(src.get("acceptanceAmount")));
            }
            for (Map<String, Object> src : invoiceMapper.sumByPeriod(p.companyId, period)) {
                currencyRow(byCurrency, src.get("currencyCode"), period)
                        .put("invoiceAmount", plain(src.get("invoiceAmount")));
            }
            List<String> settled = monthCloseMapper.selectSettledPeriods(p.companyId);
            for (Map<String, Object> target : byCurrency.values()) {
                // 付款列：财务未回传即 null，前端显示「—」，不写 0（裁决 7 / G10）
                target.put("paymentAmount", null);
                target.put("note", settled.contains(period) ? "已结账"
                        : "实时，未结账" + (openByStatus.containsKey("OPEN")
                        ? "；未关闭异常 " + openByStatus.get("OPEN") + " 单" : ""));
                rows.add(target);
            }
        }
        vo.setRows(rows);
    }

    private void buildBudget(ReportVO vo, Prepared p) {
        vo.setColumns(Arrays.asList(
                new ReportVO.Column("periodKey", "期间", "CODE"),
                new ReportVO.Column("currencyCode", "币种", "CODE"),
                new ReportVO.Column("budgetAmount", "年度预算", "AMOUNT"),
                new ReportVO.Column("requestedAmount", "已申请金额", "AMOUNT"),
                new ReportVO.Column("reviewedAmount", "已审核金额", "AMOUNT"),
                new ReportVO.Column("procurementAmount", "采购发生金额", "AMOUNT"),
                new ReportVO.Column("acceptanceAmount", "验收金额", "AMOUNT"),
                new ReportVO.Column("note", "标注", "TEXT")));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> src : ledgerMapper.sumProcurementByCurrency(p.companyId,
                p.startPeriod, p.endPeriod)) {
            Map<String, Object> target = row("periodKey", p.startPeriod + "~" + p.endPeriod,
                    "currencyCode", src.get("currencyCode") == null ? "CNY" : src.get("currencyCode"),
                    // 预算 / 申请 / 审核列只用预算模块返回值，本模块不自算剩余（02.1.9 §7 禁止项）
                    "budgetAmount", null, "requestedAmount", null, "reviewedAmount", null,
                    "procurementAmount", plain(src.get("procurementAmount")),
                    "acceptanceAmount", null,
                    "note", "预算模块未接入：预算/申请/审核列为 null，禁止用「预算−已申请」自算余额");
            rows.add(target);
        }
        vo.setRows(rows);
    }

    // ------------------------------------------------------------ PR-02 / PR-03 / PR-08：供应商维度

    private void buildSupplierMonthly(ReportVO vo, Prepared p) {
        vo.setColumns(Arrays.asList(
                new ReportVO.Column("supplierId", "供应商ID", "CODE"),
                new ReportVO.Column("supplierName", "供应商", "TEXT"),
                new ReportVO.Column("currencyCode", "币种", "CODE"),
                new ReportVO.Column("procurementAmount", "采购金额", "AMOUNT"),
                new ReportVO.Column("invoiceAmount", "发票金额", "AMOUNT"),
                new ReportVO.Column("rowCount", "交易次数", "COUNT"),
                new ReportVO.Column("note", "标注", "TEXT")));
        Map<Long, Map<String, Map<String, Object>>> invoices = new HashMap<>();
        for (Map<String, Object> src : invoiceMapper.sumBySupplier(p.companyId, p.startPeriod,
                p.endPeriod, p.query.getSupplierId())) {
            Long supplierId = longValue(src.get("supplierId"));
            String currency = src.get("currencyCode") == null ? "CNY" : src.get("currencyCode").toString();
            invoices.computeIfAbsent(supplierId, k -> new HashMap<>()).put(currency, src);
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> src : ledgerMapper.rankSuppliers(p.companyId, p.startPeriod,
                p.endPeriod, limit(p))) {
            Long supplierId = longValue(src.get("supplierId"));
            String currency = src.get("currencyCode") == null ? "CNY" : src.get("currencyCode").toString();
            Map<String, Object> invoice = invoices.getOrDefault(supplierId, new HashMap<>())
                    .get(currency);
            rows.add(row("supplierId", ValueFormats.id(supplierId),
                    "supplierName", src.get("supplierName"),
                    "currencyCode", currency,
                    "procurementAmount", plain(src.get("procurementAmount")),
                    "invoiceAmount", invoice == null ? null : plain(invoice.get("invoiceAmount")),
                    "rowCount", number(src.get("rowCount")),
                    "note", "验收额按台账币种口径见 PR-01，不跨币种相加"));
        }
        vo.setRows(rows);
    }

    private void buildSupplierDetail(ReportVO vo, Prepared p) {
        vo.setColumns(Arrays.asList(
                new ReportVO.Column("itemCode", "物品编码", "CODE"),
                new ReportVO.Column("itemName", "品名（快照）", "TEXT"),
                new ReportVO.Column("specification", "规格（快照）", "TEXT"),
                new ReportVO.Column("unitCode", "单位", "CODE"),
                new ReportVO.Column("currencyCode", "币种", "CODE"),
                new ReportVO.Column("procurementAmount", "采购金额", "AMOUNT"),
                new ReportVO.Column("purchasedQty", "数量", "COUNT")));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> src : ledgerMapper.groupByItem(p.companyId, p.startPeriod,
                p.endPeriod, p.query.getSupplierId(), DRILL_PAGE_MAX * 5)) {
            rows.add(row("itemCode", src.get("itemCode"),
                    "itemName", src.get("itemName"),
                    "specification", src.get("specification"),
                    "unitCode", src.get("unitCode"),
                    "currencyCode", src.get("currencyCode"),
                    "procurementAmount", plain(src.get("procurementAmount")),
                    "purchasedQty", plain(src.get("purchasedQty"))));
        }
        vo.setRows(rows);
    }

    private void buildSupplierRank(ReportVO vo, Prepared p) {
        vo.setColumns(Arrays.asList(
                new ReportVO.Column("rankNo", "名次（币种内）", "COUNT"),
                new ReportVO.Column("supplierName", "供应商", "TEXT"),
                new ReportVO.Column("currencyCode", "币种", "CODE"),
                new ReportVO.Column("procurementAmount", "采购发生净额", "AMOUNT"),
                new ReportVO.Column("rowCount", "成交次数", "COUNT"),
                new ReportVO.Column("note", "标注", "TEXT")));
        List<Map<String, Object>> rows = new ArrayList<>();
        Map<String, Integer> rankByCurrency = new HashMap<>();
        for (Map<String, Object> src : ledgerMapper.rankSuppliers(p.companyId, p.startPeriod,
                p.endPeriod, limit(p))) {
            String currency = src.get("currencyCode") == null ? "CNY" : src.get("currencyCode").toString();
            int rank = rankByCurrency.merge(currency, 1, Integer::sum);
            rows.add(row("rankNo", rank,
                    "supplierName", src.get("supplierName"),
                    "currencyCode", currency,
                    "procurementAmount", plain(src.get("procurementAmount")),
                    "rowCount", number(src.get("rowCount")),
                    // 主指标 = 采购发生净额（含冲销，裁决 1），辅助指标不合成分数（§4.3）
                    "note", "先分币种后排名；折算仅用于合计视图"));
        }
        vo.setRows(rows);
    }

    // ------------------------------------------------------------ PR-04 / PR-05 / PR-06 / PR-07 / PR-10

    private void buildExecutorMonthly(ReportVO vo, Prepared p) {
        vo.setColumns(Arrays.asList(
                new ReportVO.Column("executorName", "执行人", "TEXT"),
                new ReportVO.Column("currencyCode", "币种", "CODE"),
                new ReportVO.Column("taskCount", "任务数", "COUNT"),
                new ReportVO.Column("completedCount", "完成任务数", "COUNT"),
                new ReportVO.Column("completeRate", "完成率", "COUNT"),
                new ReportVO.Column("procurementAmount", "成交额", "AMOUNT"),
                new ReportVO.Column("overdueTaskCount", "逾期任务数", "COUNT"),
                new ReportVO.Column("note", "标注", "TEXT")));
        Map<Long, long[]> taskStats = new HashMap<>();
        LocalDate today = LocalDate.now();
        List<PurchaseTask> tasks = taskMapper.selectList(Wrappers.<PurchaseTask>lambdaQuery()
                .eq(PurchaseTask::getCompanyId, p.companyId)
                .in(PurchaseTask::getStatus, Arrays.asList(PurchaseTask.STATUS_ASSIGNED,
                        PurchaseTask.STATUS_IN_PROGRESS, PurchaseTask.STATUS_PARTIAL_COMPLETED,
                        PurchaseTask.STATUS_COMPLETED, PurchaseTask.STATUS_CLOSED))
                .ge(p.query.getExecutorId() != null, PurchaseTask::getOwnerUserId,
                        p.query.getExecutorId())
                .le(p.query.getExecutorId() != null, PurchaseTask::getOwnerUserId,
                        p.query.getExecutorId()));
        for (PurchaseTask task : tasks) {
            Long owner = task.getOwnerUserId();
            if (owner == null) {
                continue;
            }
            long[] stat = taskStats.computeIfAbsent(owner, k -> new long[3]);
            stat[0]++;
            if (PurchaseTask.STATUS_COMPLETED.equals(task.getStatus())
                    || PurchaseTask.STATUS_CLOSED.equals(task.getStatus())) {
                stat[1]++;
            }
            if (task.getPlannedFinishDate() != null && task.getPlannedFinishDate().isBefore(today)
                    && !PurchaseTask.STATUS_COMPLETED.equals(task.getStatus())
                    && !PurchaseTask.STATUS_CLOSED.equals(task.getStatus())
                    && !PurchaseTask.STATUS_CANCELLED.equals(task.getStatus())) {
                stat[2]++;
            }
        }
        Map<Long, String> names = displayNames(taskStats.keySet());
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> src : ledgerMapper.groupByExecutor(p.companyId, p.startPeriod,
                p.endPeriod)) {
            Long executorId = longValue(src.get("executorId"));
            long[] stat = executorId == null ? new long[3]
                    : taskStats.getOrDefault(executorId, new long[3]);
            rows.add(row("executorName", names.get(executorId),
                    "currencyCode", src.get("currencyCode"),
                    "taskCount", stat[0],
                    "completedCount", stat[1],
                    "completeRate", ratio(stat[1], stat[0]),
                    "procurementAmount", plain(src.get("procurementAmount")),
                    "overdueTaskCount", stat[2],
                    // §4.4：金额不得单独作为个人绩效依据，任务数并列展示
                    "note", "并列展示任务复杂程度，不按金额做单一绩效排名"));
        }
        vo.setRows(rows);
    }

    private void buildCategory(ReportVO vo, Prepared p) {
        vo.setColumns(Arrays.asList(
                new ReportVO.Column("categoryName", "类别", "TEXT"),
                new ReportVO.Column("currencyCode", "币种", "CODE"),
                new ReportVO.Column("procurementAmount", "金额", "AMOUNT"),
                new ReportVO.Column("purchasedQty", "数量", "COUNT"),
                new ReportVO.Column("rowCount", "行数", "COUNT"),
                new ReportVO.Column("note", "标注", "TEXT")));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> src : ledgerMapper.groupByCategory(p.companyId, p.startPeriod,
                p.endPeriod)) {
            rows.add(row("categoryName", src.get("categoryName"),
                    "currencyCode", src.get("currencyCode"),
                    "procurementAmount", plain(src.get("procurementAmount")),
                    "purchasedQty", plain(src.get("purchasedQty")),
                    "rowCount", number(src.get("rowCount")),
                    // G9 偏差：读当前分类（执行明细无分类快照列），已在交付报告标注
                    "note", "读当前分类聚合，历史分类变更追溯待快照列落地"));
        }
        vo.setRows(rows);
    }

    private void buildOpenTasks(ReportVO vo, Prepared p) {
        vo.setColumns(Arrays.asList(
                new ReportVO.Column("taskNo", "任务单号", "CODE"),
                new ReportVO.Column("taskTitle", "任务标题", "TEXT"),
                new ReportVO.Column("ownerName", "负责人", "TEXT"),
                new ReportVO.Column("status", "状态", "CODE"),
                new ReportVO.Column("plannedFinishDate", "计划完成日", "DATE"),
                new ReportVO.Column("overdueDays", "逾期天数", "COUNT"),
                new ReportVO.Column("currencyCode", "币种", "CODE")));
        LocalDate today = LocalDate.now();
        List<PurchaseTask> tasks = taskMapper.selectList(Wrappers.<PurchaseTask>lambdaQuery()
                .eq(PurchaseTask::getCompanyId, p.companyId)
                .in(PurchaseTask::getStatus, Arrays.asList(PurchaseTask.STATUS_ASSIGNED,
                        PurchaseTask.STATUS_IN_PROGRESS, PurchaseTask.STATUS_PARTIAL_COMPLETED))
                .eq(p.query.getExecutorId() != null, PurchaseTask::getOwnerUserId,
                        p.query.getExecutorId())
                .orderByAsc(PurchaseTask::getPlannedFinishDate)
                .last("LIMIT " + DRILL_PAGE_MAX));
        Map<Long, String> names = displayNames(new ArrayList<>(collectOwners(tasks)));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (PurchaseTask task : tasks) {
            Long overdue = task.getPlannedFinishDate() != null
                    && task.getPlannedFinishDate().isBefore(today)
                    ? java.time.temporal.ChronoUnit.DAYS.between(task.getPlannedFinishDate(), today)
                    : 0L;
            rows.add(row("taskNo", task.getTaskNo(),
                    "taskTitle", task.getTaskTitle(),
                    "ownerName", names.get(task.getOwnerUserId()),
                    "status", task.getStatus(),
                    "plannedFinishDate", task.getPlannedFinishDate() == null ? null
                            : task.getPlannedFinishDate().toString(),
                    "overdueDays", overdue,
                    "currencyCode", task.getCurrencyCode()));
        }
        vo.setRows(rows);
    }

    private void buildPayableCheck(ReportVO vo, Prepared p) {
        vo.setColumns(Arrays.asList(
                new ReportVO.Column("currencyCode", "币种", "CODE"),
                new ReportVO.Column("procurementAmount", "GAD 采购净额", "AMOUNT"),
                new ReportVO.Column("invoiceAmount", "发票金额", "AMOUNT"),
                new ReportVO.Column("paymentAmount", "财务付款金额", "AMOUNT"),
                new ReportVO.Column("diffAmount", "核对差异", "AMOUNT"),
                new ReportVO.Column("note", "标注", "TEXT")));
        Map<String, BigDecimal> procurement = new LinkedHashMap<>();
        Map<String, Long> counts = new HashMap<>();
        for (Map<String, Object> src : ledgerMapper.sumProcurementByCurrency(p.companyId,
                p.startPeriod, p.endPeriod)) {
            String currency = src.get("currencyCode") == null ? "CNY" : src.get("currencyCode").toString();
            procurement.put(currency, decimal(src.get("procurementAmount")));
            counts.put(currency, number(src.get("rowCount")));
        }
        Map<String, BigDecimal> invoices = new LinkedHashMap<>();
        for (Map<String, Object> src : invoiceMapper.sumByPeriodRange(p.companyId, p.startPeriod,
                p.endPeriod)) {
            String currency = src.get("currencyCode") == null ? "CNY" : src.get("currencyCode").toString();
            invoices.put(currency, decimal(src.get("invoiceAmount")));
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        Set<String> currencies = new java.util.LinkedHashSet<>(procurement.keySet());
        currencies.addAll(invoices.keySet());
        for (String currency : currencies) {
            BigDecimal proc = procurement.get(currency);
            BigDecimal invoice = invoices.get(currency);
            BigDecimal diff = proc != null && invoice != null ? proc.subtract(invoice) : null;
            rows.add(row("currencyCode", currency,
                    "procurementAmount", plain(proc),
                    "invoiceAmount", plain(invoice),
                    // 付款以财务模块确认数据为准（G10）：未回传即 null，绝不写 0
                    "paymentAmount", null,
                    "diffAmount", plain(diff),
                    "note", "付款数据未回传（MISSING），核对只到发票口径"));
        }
        vo.setRows(rows);
    }

    private void buildDiff(ReportVO vo, Prepared p) {
        vo.setColumns(Arrays.asList(
                new ReportVO.Column("dimensionName", "维度", "TEXT"),
                new ReportVO.Column("dimensionCode", "编码", "CODE"),
                new ReportVO.Column("currencyCode", "币种", "CODE"),
                new ReportVO.Column("diffAmount", "差异金额", "AMOUNT"),
                new ReportVO.Column("rowCount", "笔数", "COUNT"),
                new ReportVO.Column("note", "标注", "TEXT")));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> src : diffMapper.sumOpenByPeriod(p.companyId, p.endPeriod)) {
            rows.add(row("dimensionName", "未关闭对账差异",
                    "dimensionCode", "DIFF_OPEN",
                    "currencyCode", src.get("currencyCode"),
                    "diffAmount", plain(src.get("diffAmount")),
                    "rowCount", number(src.get("openCount")),
                    "note", "差异滚动超 3 期升级（裁决 8）"));
        }
        for (Map<String, Object> src : exceptionMapper.groupByStatus(p.companyId)) {
            rows.add(row("dimensionName", "异常工单分布",
                    "dimensionCode", String.valueOf(src.get("status")),
                    "currencyCode", "MIXED",
                    "diffAmount", null,
                    "rowCount", number(src.get("rowCount")),
                    "note", "RESOLVED 仍算未关闭（02.1.10 §3.1）"));
        }
        rows.add(row("dimensionName", "长期未关闭异常（超期）", "dimensionCode", "EX_AGING",
                "currencyCode", "MIXED", "diffAmount", null,
                "rowCount", (long) exceptionMapper.selectAging(p.companyId).size(),
                "note", "超期 > 15 天进月报附列（§8）"));
        rows.add(row("dimensionName", "被重开工单", "dimensionCode", "EX_REOPENED",
                "currencyCode", "MIXED", "diffAmount", null,
                "rowCount", exceptionMapper.countReopened(p.companyId),
                "note", "reopen_count > 0 且未关闭（02.1.10 §3.2）"));
        vo.setRows(rows);
    }

    // ------------------------------------------------------------ 导出（D05/G6：留痕含数据范围快照）

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<ReportVO.ReportRow> exportRows(ReportQuery query, String fileName) {
        ReportVO vo = query(query);
        if (vo.getRows().size() > LedgerRules.REPORT_ROW_LIMIT) {
            throw new ServiceException("导出行数超过 " + LedgerRules.REPORT_ROW_LIMIT
                    + " 行，请收窄期间或维度（超阈值转异步任务未开通）");
        }
        OperatorContext operator = OperatorContext.current();
        List<ReportVO.ReportRow> rows = new ArrayList<>();
        for (Map<String, Object> src : vo.getRows()) {
            ReportVO.ReportRow out = new ReportVO.ReportRow();
            out.setPeriodKey(strOf(src.get("periodKey")));
            out.setDimensionName(firstNonBlank(strOf(src.get("supplierName")), strOf(src.get("itemName")),
                    strOf(src.get("categoryName")), strOf(src.get("executorName")),
                    strOf(src.get("dimensionName")), strOf(src.get("taskNo")),
                    strOf(src.get("dimensionCode")), strOf(src.get("status"))));
            out.setDimensionCode(firstNonBlank(strOf(src.get("dimensionCode")), strOf(src.get("taskNo"))));
            out.setCurrencyCode(strOf(src.get("currencyCode")));
            out.setProcurementAmount(strOf(src.get("procurementAmount")));
            out.setAcceptanceAmount(strOf(src.get("acceptanceAmount")));
            out.setInvoiceAmount(strOf(src.get("invoiceAmount")));
            out.setPaymentAmount(strOf(src.get("paymentAmount")));
            out.setDiffAmount(strOf(src.get("diffAmount")));
            out.setQuantity(strOf(src.get("purchasedQty")));
            out.setRowCount(number(src.get("rowCount")));
            out.setNote(strOf(src.get("note")));
            rows.add(out);
        }
        ReportExportLog log = new ReportExportLog();
        log.setCompanyId(vo.getCompanyId() == null ? query.getCompanyId()
                : Long.valueOf(vo.getCompanyId()));
        log.setReportCode(vo.getReportCode());
        log.setReportName(vo.getReportName());
        log.setExporterId(operator.getOperatorId());
        log.setExporterName(operator.getOperatorName());
        log.setExportTime(LocalDateTime.now());
        log.setFilterJson(writeJson(query));
        // G6：范围快照存导出时刻实际可见公司集合，事后审计能回答「他当时能看哪些公司」
        log.setScopeSnapshot(writeJson(scopeSnapshot(operator.getOperatorId())));
        log.setDataBasis(vo.getDataBasis());
        log.setPeriodKey(vo.getStartPeriod() == null ? null
                : vo.getStartPeriod() + "~" + vo.getEndPeriod());
        log.setRowCount(rows.size());
        log.setFileName(StringUtils.hasText(fileName) ? fileName.trim() : vo.getReportCode() + ".xlsx");
        exportLogMapper.insert(log);
        return rows;
    }

    @Override
    public List<Map<String, Object>> exportLogs(Long companyId, String reportCode, Integer limit) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        assertReadable(companyId);
        int size = limit == null || limit <= 0 ? 50 : Math.min(limit, 200);
        List<Map<String, Object>> result = new ArrayList<>();
        for (ReportExportLog log : exportLogMapper.selectRecent(companyId, trimToNull(reportCode), size)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", ValueFormats.id(log.getId()));
            item.put("reportCode", log.getReportCode());
            item.put("reportName", log.getReportName());
            item.put("exporterId", ValueFormats.id(log.getExporterId()));
            item.put("exporterName", log.getExporterName());
            item.put("exportTime", ValueFormats.dateTime(log.getExportTime()));
            item.put("filterJson", log.getFilterJson());
            item.put("scopeSnapshot", log.getScopeSnapshot());
            item.put("dataBasis", log.getDataBasis());
            item.put("periodKey", log.getPeriodKey());
            item.put("rowCount", log.getRowCount());
            item.put("fileName", log.getFileName());
            result.add(item);
        }
        return result;
    }

    // ------------------------------------------------------------ 内部：条件解析与出参装配

    /** 校验并收窄后的取数条件。 */
    private static final class Prepared {
        ReportQuery query;
        String reportCode;
        Long companyId;
        String startPeriod;
        String endPeriod;
        String periodKey;
    }

    private Prepared prepare(ReportQuery query) {
        if (query == null || query.getCompanyId() == null) {
            throw new ServiceException("缺少公司ID");
        }
        Prepared p = new Prepared();
        p.query = query;
        p.reportCode = LedgerRules.reportName(query.getReportCode() == null
                ? "" : query.getReportCode().trim());
        assertReadable(query.getCompanyId());
        p.companyId = query.getCompanyId();
        p.periodKey = StringUtils.hasText(query.getPeriodKey())
                ? LedgerRules.requirePeriodKey(query.getPeriodKey().trim()) : null;
        String start = p.periodKey != null ? p.periodKey
                : (StringUtils.hasText(query.getStartPeriod())
                ? LedgerRules.requirePeriodKey(query.getStartPeriod().trim()) : null);
        String end = p.periodKey != null ? p.periodKey
                : (StringUtils.hasText(query.getEndPeriod())
                ? LedgerRules.requirePeriodKey(query.getEndPeriod().trim()) : null);
        if (start == null) {
            LocalDate now = LocalDate.now();
            start = String.format("%04d%02d", now.getYear(), now.getMonthValue());
        }
        if (end == null) {
            end = start;
        }
        if (start.compareTo(end) > 0) {
            throw new ServiceException("起始期间不能晚于结束期间");
        }
        if (StringUtils.hasText(query.getCurrencyCode()) && query.getCurrencyCode().trim().length() != 3) {
            throw new ServiceException("币种需为 3 位 ISO 代码");
        }
        p.startPeriod = start;
        p.endPeriod = end;
        return p;
    }

    /** D04/§12：实时与快照并行且必须标注状态。 */
    private ReportVO newVo(Prepared p) {
        ReportVO vo = new ReportVO();
        vo.setReportCode(p.reportCode);
        vo.setReportName(LedgerRules.reportName(p.reportCode));
        vo.setCompanyId(ValueFormats.id(p.companyId));
        vo.setStartPeriod(p.startPeriod);
        vo.setEndPeriod(p.endPeriod);
        List<String> closed = monthCloseMapper.selectSettledPeriods(p.companyId);
        vo.setClosedPeriods(closed);
        vo.setDataAsOf(ValueFormats.dateTime(LocalDateTime.now()));
        MonthClose batch = monthCloseMapper.selectActiveBatch(p.companyId, p.endPeriod);
        if (batch == null || !closed.contains(p.endPeriod)) {
            vo.setDataBasis(LedgerRules.BASIS_REALTIME);
        } else if (LedgerRules.STATE_FINAL.equals(batch.getCloseState())) {
            vo.setDataBasis(LedgerRules.BASIS_SNAPSHOT);
        } else {
            vo.setDataBasis(LedgerRules.BASIS_PROVISIONAL);
        }
        vo.setRows(new ArrayList<>());
        vo.setColumns(new ArrayList<>());
        return vo;
    }

    /** 服务端收窄：请求公司不在数据权限内就拒，报表 SQL 只带服务端算出的 company_id。 */
    private void assertReadable(Long companyId) {
        OperatorContext operator = OperatorContext.current();
        if (!companyScopeResolver.readScope(operator.getOperatorId()).contains(companyId)) {
            throw new ServiceException("无权访问该公司的采购报表数据（AC-GAD-01）");
        }
    }

    private Map<String, Object> scopeSnapshot(Long operatorId) {
        CompanyScope scope = companyScopeResolver.readScope(operatorId);
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("allCompanies", scope.isAllCompanies());
        snapshot.put("companyIds", scope.getAllowedCompanyIds());
        return snapshot;
    }

    // ------------------------------------------------------------ 内部：小件

    /** 期间序列（含端点），上限 MAX_PERIOD_SPAN 防无界扫描。 */
    private List<String> periods(String start, String end) {
        List<String> result = new ArrayList<>();
        int startY = Integer.parseInt(start.substring(0, 4));
        int startM = Integer.parseInt(start.substring(4));
        int endY = Integer.parseInt(end.substring(0, 4));
        int endM = Integer.parseInt(end.substring(4));
        int y = startY;
        int m = startM;
        while ((y < endY || (y == endY && m <= endM)) && result.size() < MAX_PERIOD_SPAN) {
            result.add(String.format("%04d%02d", y, m));
            m++;
            if (m > 12) {
                m = 1;
                y++;
            }
        }
        if (result.isEmpty()) {
            result.add(start);
        }
        return result;
    }

    private Map<String, Object> currencyRow(Map<String, Map<String, Object>> bucket, Object currency,
                                            String period) {
        String code = currency == null ? "CNY" : currency.toString();
        Map<String, Object> row = bucket.get(code);
        if (row == null) {
            row = row("periodKey", period, "currencyCode", code,
                    "procurementAmount", null, "acceptanceAmount", null,
                    "invoiceAmount", null, "paymentAmount", null, "rowCount", 0L, "note", null);
            bucket.put(code, row);
        }
        return row;
    }

    private Map<Long, String> displayNames(java.util.Collection<Long> userIds) {
        Map<Long, String> names = new HashMap<>();
        List<Long> ids = new ArrayList<>();
        for (Long id : userIds) {
            if (id != null && !names.containsKey(id)) {
                ids.add(id);
            }
        }
        if (ids.isEmpty()) {
            return names;
        }
        for (Map<String, Object> row : userMapper.selectDisplayNames(ids)) {
            Object userId = row.get("userId");
            if (userId == null) {
                continue;
            }
            Object nick = row.get("nickName");
            Object login = row.get("userName");
            names.put(Long.valueOf(userId.toString()),
                    nick == null ? (login == null ? null : login.toString()) : nick.toString());
        }
        return names;
    }

    private Set<Long> collectOwners(List<PurchaseTask> tasks) {
        Set<Long> owners = new java.util.LinkedHashSet<>();
        for (PurchaseTask task : tasks) {
            if (task.getOwnerUserId() != null) {
                owners.add(task.getOwnerUserId());
            }
        }
        return owners;
    }

    private static Map<String, Object> row(Object... pairs) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            row.put(String.valueOf(pairs[i]), pairs[i + 1]);
        }
        return row;
    }

    /** 金额字符串原样输出（toPlainString）；缺失即 null，前端显示「—」，不写 0。 */
    private static String plain(Object value) {
        return value == null ? null : new BigDecimal(value.toString()).toPlainString();
    }

    private static String plain(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static BigDecimal decimal(Object value) {
        return value == null ? BigDecimal.ZERO : new BigDecimal(value.toString());
    }

    private static Long number(Object value) {
        return value == null ? null : Long.valueOf(value.toString());
    }

    private static Long longValue(Object value) {
        return value == null ? null : Long.valueOf(value.toString());
    }

    /** 比率：分子/分母缺失或分母为 0 输出 null（禁止除零与 double，§11 口径 2 位百分数）。 */
    private static String ratio(Long numerator, Long denominator) {
        if (numerator == null || denominator == null || denominator == 0L) {
            return null;
        }
        return BigDecimal.valueOf(numerator)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP)
                .toPlainString();
    }

    private int limit(Prepared p) {
        Integer topN = p.query.getTopN();
        if (topN == null || topN <= 0) {
            return 20;
        }
        return Math.min(topN, 100);
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (tools.jackson.core.JacksonException ex) {
            throw new ServiceException("导出条件序列化失败");
        }
    }

    private static String strOf(Object value) {
        return value == null ? null : value.toString();
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return null;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String trim(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}
