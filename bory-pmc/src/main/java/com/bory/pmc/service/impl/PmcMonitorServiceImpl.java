package com.bory.pmc.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.pmc.domain.PmcMonitorAlert;
import com.bory.pmc.domain.PmcMonitorSnapshot;
import com.bory.pmc.domain.vo.PmcMonitorAlertVO;
import com.bory.pmc.domain.vo.PmcMonitorOverviewVO;
import com.bory.pmc.domain.vo.PmcMonitorTrendVO;
import com.bory.pmc.mapper.PmcMonitorMapper;
import com.bory.pmc.mapper.PmcMonitorSourceMapper;
import com.bory.pmc.mapper.PmcMrpReadMapper;
import com.bory.pmc.service.IPmcMonitorService;
import com.bory.pmc.service.IPmcScheduleExecService;
import com.bory.mes.production.domain.MrpPlan;
import com.bory.mes.production.domain.MrpPlanRun;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * PMC 计划跟踪/监控实现。
 * <p>
 * <b>快照幂等</b>：pmc_monitor_snapshot 唯一键是 (snapshot_date, site_id)，本实现按实体 javadoc
 * 约定走「先删后插」的整日替换——同一事务内 delete where snapshot_date=今天 再批量 insert
 * （全厂行 site_id=0 + 分车间行），所以同一天跑 N 次结果集恒等，既不重复也不残留旧值。
 * </p>
 * <p>
 * <b>预警去重</b>：扫描前一次性取回全部未关闭（OPEN/ACKED）预警，按业务键
 * (alertType, bizType, bizId) 建索引。键命中 OPEN → 不新增，只在标题/明细/严重度有变化时刷新摘要
 * （refresh 语句带 alert_status='OPEN' 条件，不会覆盖人工处理结果）；键命中 ACKED → 既不新增
 * 也不改动（已确认的预警由人关闭）；键不存在 → 发号新增。CLOSED 不在索引里，问题复发会开新单，
 * 保留旧单审计痕迹。
 * </p>
 * <p>
 * <b>严重度阈值依据</b>（常量见下方，与字典 erp_pmc_alert_severity 三档对齐）：
 * <ul>
 *   <li>DELAY：按延期天数。≥{@value #DELAY_HIGH_DAYS} 天为 HIGH（一周以上通常已伤及交付），
 *       ≥{@value #DELAY_MEDIUM_DAYS} 天为 MEDIUM（车间一个周转期内可追回），其余 LOW。</li>
 *   <li>SHORTAGE：按工单缺口比例（Σshortage_qty ÷ Σrequired_qty）。≥{@value #SHORTAGE_HIGH_RATIO_PCT}%
 *       为 HIGH（过半需求无着落，基本不可能按期齐套），≥{@value #SHORTAGE_MEDIUM_RATIO_PCT}% 为 MEDIUM。</li>
 *   <li>QTY：按超产比例（(completed−plan)÷plan）。≥{@value #QTY_HIGH_RATIO_PCT}% 为 HIGH，否则 MEDIUM。</li>
 *   <li>CAPACITY：当日累计排程量÷当日标准产能。≥{@value #CAPACITY_HIGH_RATIO_PCT}%（含产能 0 的休息日排产）
 *       为 HIGH，否则 MEDIUM。</li>
 * </ul>
 * 阈值取整数比例便于口径沟通，后续若要按车间差异化再抽字典配置，本轮先常量收敛。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class PmcMonitorServiceImpl implements IPmcMonitorService
{
    /** 编码中心规则：预警单号 ALT-YYYYMM-XXXXX */
    private static final String RULE_ALERT = "PMC_ALERT";

    /** 全厂汇总行的 site_id / site_name */
    private static final long FACTORY_SITE_ID = 0L;
    private static final String FACTORY_SITE_NAME = "全厂";

    /** 预警状态 */
    private static final String ALERT_OPEN = "OPEN";
    private static final String ALERT_ACKED = "ACKED";
    private static final String ALERT_CLOSED = "CLOSED";

    /** 预警类型（字典 erp_pmc_alert_type） */
    private static final String TYPE_SHORTAGE = "SHORTAGE";
    private static final String TYPE_DELAY = "DELAY";
    private static final String TYPE_CAPACITY = "CAPACITY";
    private static final String TYPE_QTY = "QTY";

    /** 严重度（字典 erp_pmc_alert_severity） */
    private static final String SEV_HIGH = "HIGH";
    private static final String SEV_MEDIUM = "MEDIUM";
    private static final String SEV_LOW = "LOW";

    /** 关联对象类型 */
    private static final String BIZ_SCHEDULE_TASK = "SCHEDULE_TASK";
    private static final String BIZ_PRODUCTION_ORDER = "PRODUCTION_ORDER";

    /** DELAY：延期天数 ≥ 该值 → HIGH */
    private static final int DELAY_HIGH_DAYS = 7;

    /** DELAY：延期天数 ≥ 该值 → MEDIUM，否则 LOW */
    private static final int DELAY_MEDIUM_DAYS = 3;

    /** SHORTAGE：缺口比例 ≥ 0.5 → HIGH（百分数 50） */
    private static final BigDecimal SHORTAGE_HIGH_RATIO = new BigDecimal("0.5");
    private static final String SHORTAGE_HIGH_RATIO_PCT = "50";

    /** SHORTAGE：缺口比例 ≥ 0.2 → MEDIUM（百分数 20），否则 LOW */
    private static final BigDecimal SHORTAGE_MEDIUM_RATIO = new BigDecimal("0.2");
    private static final String SHORTAGE_MEDIUM_RATIO_PCT = "20";

    /** QTY：超产比例 ≥ 0.2 → HIGH，否则 MEDIUM */
    private static final BigDecimal QTY_HIGH_RATIO = new BigDecimal("0.2");
    private static final String QTY_HIGH_RATIO_PCT = "20";

    /** CAPACITY：产能占用比 ≥ 1.5 → HIGH（含产能为 0 的排产），否则 MEDIUM */
    private static final BigDecimal CAPACITY_HIGH_RATIO = new BigDecimal("1.5");
    private static final String CAPACITY_HIGH_RATIO_PCT = "150";

    /** 趋势天数默认值与上限 */
    private static final int TREND_DEFAULT_DAYS = 14;
    private static final int TREND_MAX_DAYS = 90;

    /** 列宽上限：alert_title varchar(200) / alert_content varchar(1000) / handle_remark varchar(500) */
    private static final int TITLE_LIMIT = 200;
    private static final int CONTENT_LIMIT = 1000;
    private static final int HANDLE_REMARK_LIMIT = 500;

    /** 数量统一保留 6 位小数（对齐 decimal(18,6) 列宽与全仓 BigDecimal 约定） */
    private static final int QTY_SCALE = 6;

    @Autowired
    private PmcMonitorMapper monitorMapper;

    @Autowired
    private PmcMonitorSourceMapper sourceMapper;

    @Autowired
    private IPmcScheduleExecService scheduleExecService;

    @Autowired
    private PmcMrpReadMapper mrpReadMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int refreshDailySnapshot(String operator)
    {
        LocalDate today = LocalDate.now();
        String op = StringUtils.hasText(operator) ? operator : "system";

        // 一次跨表聚合拿全部分车间统计，无按行补查
        List<PmcMonitorSnapshot> siteRows = sourceMapper.selectSiteStats();

        PmcMonitorSnapshot factory = new PmcMonitorSnapshot();
        factory.setSiteId(FACTORY_SITE_ID);
        factory.setSiteName(FACTORY_SITE_NAME);
        int taskTotal = 0;
        int taskOrdered = 0;
        int taskReleased = 0;
        int taskCompleted = 0;
        int taskDelayed = 0;
        int orderShortage = 0;
        BigDecimal planQty = BigDecimal.ZERO;
        BigDecimal completedQty = BigDecimal.ZERO;
        List<PmcMonitorSnapshot> rows = new ArrayList<>(siteRows.size() + 1);
        for (PmcMonitorSnapshot site : siteRows)
        {
            taskTotal += nullSafe(site.getTaskTotal());
            taskOrdered += nullSafe(site.getTaskOrdered());
            taskReleased += nullSafe(site.getTaskReleased());
            taskCompleted += nullSafe(site.getTaskCompleted());
            taskDelayed += nullSafe(site.getTaskDelayed());
            orderShortage += nullSafe(site.getOrderShortage());
            planQty = planQty.add(nullSafe(site.getPlanQty()));
            completedQty = completedQty.add(nullSafe(site.getCompletedQty()));
            site.setSiteId(site.getSiteId() == null ? FACTORY_SITE_ID : site.getSiteId());
            rows.add(site);
        }
        factory.setTaskTotal(taskTotal);
        factory.setTaskOrdered(taskOrdered);
        factory.setTaskReleased(taskReleased);
        factory.setTaskCompleted(taskCompleted);
        factory.setTaskDelayed(taskDelayed);
        factory.setOrderShortage(orderShortage);
        factory.setPlanQty(scale6(planQty));
        factory.setCompletedQty(scale6(completedQty));

        LocalDateTime now = LocalDateTime.now();
        rows.add(0, factory);
        for (PmcMonitorSnapshot row : rows)
        {
            row.setId(IdWorker.getId());
            row.setSnapshotDate(today);
            row.setPlanQty(scale6(row.getPlanQty()));
            row.setCompletedQty(scale6(row.getCompletedQty()));
            row.setCreateBy(op);
            row.setCreateTime(now);
            row.setUpdateBy(op);
            row.setUpdateTime(now);
        }

        // 幂等：整日替换。删除与插入同事务，重跑当日行数恒等于本次统计出的站点数
        monitorMapper.deleteSnapshotByDate(today);
        return monitorMapper.batchInsertSnapshot(rows);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int scanAlerts(String operator)
    {
        String op = StringUtils.hasText(operator) ? operator : "system";
        // 去重索引：一次取回全部未关闭预警，按 (alertType, bizType, bizId) 建键
        Map<String, PmcMonitorAlert> openIndex = new HashMap<>();
        for (PmcMonitorAlert exist : monitorMapper.selectUnclosedAlerts())
        {
            openIndex.put(alertKey(exist.getAlertType(), exist.getBizType(), exist.getBizId()), exist);
        }

        int written = 0;
        written += scanDelayTasks(op, openIndex);
        written += scanKitShortages(op, openIndex);
        written += scanCapacityOverload(op, openIndex);
        written += scanQtyDeviation(op, openIndex);
        return written;
    }

    @Override
    public PmcMonitorOverviewVO overview()
    {
        PmcMonitorOverviewVO vo = new PmcMonitorOverviewVO();

        LocalDate latestDate = monitorMapper.selectLatestSnapshotDate();
        vo.setSnapshotDate(latestDate);
        if (latestDate != null)
        {
            List<PmcMonitorSnapshot> rows = monitorMapper.selectSnapshotByDate(latestDate);
            List<PmcMonitorSnapshot> sites = new ArrayList<>();
            for (PmcMonitorSnapshot row : rows)
            {
                if (row.getSiteId() != null && row.getSiteId() == FACTORY_SITE_ID)
                {
                    vo.setFactory(row);
                }
                else
                {
                    sites.add(row);
                }
            }
            vo.setSiteSnapshots(sites);
        }
        else
        {
            vo.setSiteSnapshots(List.of());
        }

        List<PmcMonitorOverviewVO.AlertStat> stats = monitorMapper.selectOpenAlertStats();
        vo.setAlertStats(stats);
        int openTotal = 0;
        for (PmcMonitorOverviewVO.AlertStat stat : stats)
        {
            openTotal += nullSafe(stat.getAlertCount());
        }
        vo.setOpenAlertTotal(openTotal);

        // 漏斗改走派生聚合（BORY-12-0173）：原 selectTaskStatusFunnel 依赖回写型 task_status，
        // 工单下达/开工/完工不回写导致 RELEASED 及以后各档结构性恒 0；派生口径见 PmcScheduleExecRules。
        vo.setTaskFunnel(scheduleExecService.execFunnelStats());

        MrpPlan activePlan = mrpReadMapper.selectActivePlan();
        if (activePlan != null)
        {
            vo.setMrpPlanNo(activePlan.getPlanNo());
            MrpPlanRun latestRun = mrpReadMapper.selectLatestSuccessRun(activePlan.getId());
            if (latestRun != null)
            {
                vo.setMrpShortageMaterialCount(mrpReadMapper.selectShortageSummary(latestRun.getId()).size());
            }
        }
        return vo;
    }

    @Override
    public List<PmcMonitorTrendVO> trend(Integer days)
    {
        int n = days == null || days <= 0 ? TREND_DEFAULT_DAYS : Math.min(days, TREND_MAX_DAYS);
        LocalDate from = LocalDate.now().minusDays(n - 1L);

        Map<LocalDate, PmcMonitorSnapshot> snapshots = new LinkedHashMap<>();
        for (PmcMonitorSnapshot row : monitorMapper.selectSnapshotRange(from, FACTORY_SITE_ID))
        {
            snapshots.put(row.getSnapshotDate(), row);
        }
        Map<LocalDate, Integer> alertCounts = new HashMap<>();
        for (PmcMonitorTrendVO row : monitorMapper.selectAlertDailyCounts(from))
        {
            alertCounts.put(row.getSnapshotDate(), nullSafe(row.getAlertNewCount()));
        }

        List<PmcMonitorTrendVO> series = new ArrayList<>(n);
        for (int i = 0; i < n; i++)
        {
            LocalDate date = from.plusDays(i);
            PmcMonitorTrendVO point = new PmcMonitorTrendVO();
            point.setSnapshotDate(date);
            PmcMonitorSnapshot snapshot = snapshots.get(date);
            point.setTaskCompleted(snapshot == null ? 0 : nullSafe(snapshot.getTaskCompleted()));
            point.setTaskDelayed(snapshot == null ? 0 : nullSafe(snapshot.getTaskDelayed()));
            point.setPlanQty(snapshot == null ? BigDecimal.ZERO : scale6(snapshot.getPlanQty()));
            point.setCompletedQty(snapshot == null ? BigDecimal.ZERO : scale6(snapshot.getCompletedQty()));
            point.setAlertNewCount(alertCounts.getOrDefault(date, 0));
            series.add(point);
        }
        return series;
    }

    @Override
    public IPage<PmcMonitorAlertVO> selectAlertPage(Page<PmcMonitorAlertVO> page, PmcMonitorAlert query, String keyword)
    {
        return monitorMapper.selectAlertPage(page, query == null ? new PmcMonitorAlert() : query,
                StringUtils.hasText(keyword) ? keyword.trim() : null);
    }

    @Override
    public PmcMonitorAlertVO selectAlertById(Long id)
    {
        return toVo(requireAlert(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ackAlert(Long id, String operator)
    {
        PmcMonitorAlert alert = requireAlert(id);
        if (ALERT_CLOSED.equals(alert.getAlertStatus()))
        {
            throw new ServiceException("该预警已关闭，不能重复操作");
        }
        if (ALERT_ACKED.equals(alert.getAlertStatus()))
        {
            throw new ServiceException("该预警已确认，请勿重复操作");
        }
        int updated = monitorMapper.ackAlert(id, StringUtils.hasText(operator) ? operator : "system");
        if (updated == 0)
        {
            throw new ServiceException("预警状态已变化，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closeAlert(Long id, String remark, String operator)
    {
        PmcMonitorAlert alert = requireAlert(id);
        if (ALERT_CLOSED.equals(alert.getAlertStatus()))
        {
            throw new ServiceException("该预警已关闭，不能重复操作");
        }
        if (!StringUtils.hasText(remark))
        {
            throw new ServiceException("关闭预警必须填写处理说明");
        }
        int updated = monitorMapper.closeAlert(id, StringUtils.hasText(operator) ? operator : "system",
                cut(remark.trim(), HANDLE_REMARK_LIMIT));
        if (updated == 0)
        {
            throw new ServiceException("预警状态已变化，请刷新后重试");
        }
    }

    // ---------------------------------------------------------------- 扫描分型

    /**
     * DELAY：计划完工日已过且未完结的排程任务。
     * 阈值：延期 ≥{@value #DELAY_HIGH_DAYS} 天 HIGH，≥{@value #DELAY_MEDIUM_DAYS} 天 MEDIUM，其余 LOW。
     */
    private int scanDelayTasks(String op, Map<String, PmcMonitorAlert> openIndex)
    {
        int written = 0;
        for (Map<String, Object> row : sourceMapper.selectDelayTaskRows())
        {
            long taskId = asLong(row.get("bizId"));
            int delayDays = (int) asLong(row.get("delayDays"));
            String severity = delayDays >= DELAY_HIGH_DAYS ? SEV_HIGH : delayDays >= DELAY_MEDIUM_DAYS ? SEV_MEDIUM : SEV_LOW;
            String title = "排程任务延期 " + delayDays + " 天";
            String content = "物料 " + asStr(row.get("materialCode")) + " " + asStr(row.get("materialName"))
                    + " 计划完工日 " + asStr(row.get("planEndDate")) + "，截至快照日已延期 " + delayDays
                    + " 天，产线 " + asStr(row.get("siteName"))
                    + (asStr(row.get("bizNo")).isEmpty() ? "" : "，关联工单 " + asStr(row.get("bizNo")));
            written += upsertAlert(openIndex, TYPE_DELAY, BIZ_SCHEDULE_TASK, taskId,
                    asStr(row.get("bizNo")), asLong(row.get("materialId")),
                    asStr(row.get("materialCode")), asStr(row.get("materialName")),
                    title, content, severity, op);
        }
        return written;
    }

    /**
     * SHORTAGE：最近一次成功齐套检查里按工单聚合的缺料行。
     * 阈值：缺口比例（Σshortage ÷ Σrequired，分母 0 视为无缺口比例不触发 HIGH）
     * ≥{@value #SHORTAGE_HIGH_RATIO_PCT}% HIGH，≥{@value #SHORTAGE_MEDIUM_RATIO_PCT}% MEDIUM，其余 LOW。
     */
    private int scanKitShortages(String op, Map<String, PmcMonitorAlert> openIndex)
    {
        int written = 0;
        for (Map<String, Object> row : sourceMapper.selectKitShortageOrderRows())
        {
            long orderId = asLong(row.get("bizId"));
            BigDecimal shortage = asDecimal(row.get("shortageQty"));
            BigDecimal required = asDecimal(row.get("requiredQty"));
            BigDecimal ratio = required.compareTo(BigDecimal.ZERO) > 0
                    ? shortage.divide(required, 4, RoundingMode.HALF_UP) : BigDecimal.ZERO;
            String severity = ratio.compareTo(SHORTAGE_HIGH_RATIO) >= 0 ? SEV_HIGH
                    : ratio.compareTo(SHORTAGE_MEDIUM_RATIO) >= 0 ? SEV_MEDIUM : SEV_LOW;
            int lineCount = (int) asLong(row.get("shortageLineCount"));
            String title = "工单缺料 " + lineCount + " 种物料，缺口 " + plain(shortage);
            String content = "最近一次齐套检查缺料：代表物料 " + asStr(row.get("materialCode")) + " "
                    + asStr(row.get("materialName")) + " 缺口 " + plain(shortage)
                    + "，全单缺料 " + lineCount + " 行，需求合计 " + plain(required)
                    + "，缺口比例 " + plain(ratio.multiply(BigDecimal.valueOf(100))) + "%";
            written += upsertAlert(openIndex, TYPE_SHORTAGE, BIZ_PRODUCTION_ORDER, orderId,
                    asStr(row.get("bizNo")), asLong(row.get("materialId")),
                    asStr(row.get("materialCode")), asStr(row.get("materialName")),
                    title, content, severity, op);
        }
        return written;
    }

    /**
     * CAPACITY：(车间, 计划完工日) 累计排程量越过工作日历标准产能，代表任务落一条预警。
     * 阈值：占用比 ≥{@value #CAPACITY_HIGH_RATIO_PCT}%（含产能 0 仍排产）HIGH，否则 MEDIUM。
     */
    private int scanCapacityOverload(String op, Map<String, PmcMonitorAlert> openIndex)
    {
        int written = 0;
        for (Map<String, Object> row : sourceMapper.selectCapacityOverloadRows())
        {
            long taskId = asLong(row.get("bizId"));
            BigDecimal cum = asDecimal(row.get("cumQty"));
            BigDecimal cap = asDecimal(row.get("capacityQty"));
            BigDecimal ratio = cap.compareTo(BigDecimal.ZERO) > 0
                    ? cum.divide(cap, 4, RoundingMode.HALF_UP) : new BigDecimal("9.9999");
            String severity = ratio.compareTo(CAPACITY_HIGH_RATIO) >= 0 ? SEV_HIGH : SEV_MEDIUM;
            String title = "产线 " + asStr(row.get("siteName")) + " " + asStr(row.get("loadDate")) + " 排程超产能";
            String content = "车间 " + asStr(row.get("siteName")) + " 在 " + asStr(row.get("loadDate"))
                    + " 累计排程 " + plain(cum) + "，当日标准产能 " + plain(cap)
                    + "，占用比 " + plain(ratio.multiply(BigDecimal.valueOf(100))) + "%；代表任务为越过产能线的任务 ID " + taskId;
            written += upsertAlert(openIndex, TYPE_CAPACITY, BIZ_SCHEDULE_TASK, taskId,
                    asStr(row.get("bizNo")), asLong(row.get("materialId")),
                    asStr(row.get("materialCode")), asStr(row.get("materialName")),
                    title, content, severity, op);
        }
        return written;
    }

    /**
     * QTY：PMC 关联工单完工数量超过计划数量（超产偏差）。
     * 阈值：超产比例 ≥{@value #QTY_HIGH_RATIO_PCT}% HIGH，否则 MEDIUM。
     */
    private int scanQtyDeviation(String op, Map<String, PmcMonitorAlert> openIndex)
    {
        int written = 0;
        for (Map<String, Object> row : sourceMapper.selectQtyDeviationOrderRows())
        {
            long orderId = asLong(row.get("bizId"));
            BigDecimal plan = asDecimal(row.get("planQty"));
            BigDecimal completed = asDecimal(row.get("completedQty"));
            BigDecimal over = asDecimal(row.get("overQty"));
            BigDecimal ratio = plan.compareTo(BigDecimal.ZERO) > 0
                    ? over.divide(plan, 4, RoundingMode.HALF_UP) : BigDecimal.ONE;
            String severity = ratio.compareTo(QTY_HIGH_RATIO) >= 0 ? SEV_HIGH : SEV_MEDIUM;
            String title = "工单超产 " + plain(over) + "，偏差 " + plain(ratio.multiply(BigDecimal.valueOf(100))) + "%";
            String content = "工单 " + asStr(row.get("bizNo")) + " 计划 " + plain(plan) + "，已完工 "
                    + plain(completed) + "，超出 " + plain(over) + "（产品 "
                    + asStr(row.get("materialCode")) + " " + asStr(row.get("materialName")) + "）";
            written += upsertAlert(openIndex, TYPE_QTY, BIZ_PRODUCTION_ORDER, orderId,
                    asStr(row.get("bizNo")), asLong(row.get("materialId")),
                    asStr(row.get("materialCode")), asStr(row.get("materialName")),
                    title, content, severity, op);
        }
        return written;
    }

    /**
     * 去重写入：键命中 OPEN → 摘要变化才 refresh；命中 ACKED → 不动；未命中 → 发号新增。
     * 返回本次写入行数（新增计 1、刷新计 1、跳过计 0）。
     */
    private int upsertAlert(Map<String, PmcMonitorAlert> openIndex, String alertType, String bizType,
            long bizId, String bizNo, Long materialId, String materialCode, String materialName,
            String title, String content, String severity, String op)
    {
        if (bizId <= 0)
        {
            return 0;
        }
        String key = alertKey(alertType, bizType, bizId);
        PmcMonitorAlert exist = openIndex.get(key);
        if (exist != null)
        {
            if (!ALERT_OPEN.equals(exist.getAlertStatus()))
            {
                // ACKED：去重且不自动关闭/改写，留给处理人
                return 0;
            }
            boolean changed = !content.equals(StringUtils.nvl(exist.getAlertContent(), ""))
                    || !title.equals(StringUtils.nvl(exist.getAlertTitle(), ""))
                    || !severity.equals(exist.getSeverity());
            if (!changed)
            {
                return 0;
            }
            return monitorMapper.refreshAlertDigest(exist.getId(), cut(title, TITLE_LIMIT),
                    cut(content, CONTENT_LIMIT), severity, op);
        }
        PmcMonitorAlert alert = new PmcMonitorAlert();
        alert.setId(IdWorker.getId());
        alert.setAlertNo(businessCodeService.generate(RULE_ALERT));
        alert.setAlertType(alertType);
        alert.setSeverity(severity);
        alert.setBizType(bizType);
        alert.setBizId(bizId);
        alert.setBizNo(bizNo);
        alert.setMaterialId(materialId != null && materialId > 0 ? materialId : null);
        alert.setMaterialCode(materialCode);
        alert.setMaterialName(materialName);
        alert.setAlertTitle(cut(title, TITLE_LIMIT));
        alert.setAlertContent(cut(content, CONTENT_LIMIT));
        alert.setAlertStatus(ALERT_OPEN);
        alert.setDelFlag("0");
        alert.setCreateBy(op);
        alert.setUpdateBy(op);
        monitorMapper.insertAlert(alert);
        openIndex.put(key, alert);
        return 1;
    }

    // ---------------------------------------------------------------- 工具

    /** 预警业务去重键：与 uk 无关，纯服务层内存索引口径 (类型|对象类型|对象ID) */
    private static String alertKey(String alertType, String bizType, Long bizId)
    {
        return alertType + "|" + bizType + "|" + bizId;
    }

    private PmcMonitorAlert requireAlert(Long id)
    {
        PmcMonitorAlert alert = id == null ? null : monitorMapper.selectAlertById(id);
        if (alert == null)
        {
            throw new ServiceException("预警不存在或已删除");
        }
        return alert;
    }

    private static PmcMonitorAlertVO toVo(PmcMonitorAlert a)
    {
        PmcMonitorAlertVO vo = new PmcMonitorAlertVO();
        vo.setId(a.getId());
        vo.setAlertNo(a.getAlertNo());
        vo.setAlertType(a.getAlertType());
        vo.setSeverity(a.getSeverity());
        vo.setBizType(a.getBizType());
        vo.setBizId(a.getBizId());
        vo.setBizNo(a.getBizNo());
        vo.setMaterialId(a.getMaterialId());
        vo.setMaterialCode(a.getMaterialCode());
        vo.setMaterialName(a.getMaterialName());
        vo.setAlertTitle(a.getAlertTitle());
        vo.setAlertContent(a.getAlertContent());
        vo.setAlertStatus(a.getAlertStatus());
        vo.setAckBy(a.getAckBy());
        vo.setAckTime(a.getAckTime());
        vo.setCloseBy(a.getCloseBy());
        vo.setCloseTime(a.getCloseTime());
        vo.setHandleRemark(a.getHandleRemark());
        vo.setCreateBy(a.getCreateBy());
        vo.setGmtCreate(a.getGmtCreate());
        vo.setUpdateBy(a.getUpdateBy());
        vo.setGmtModified(a.getGmtModified());
        return vo;
    }

    private static int nullSafe(Integer v)
    {
        return v == null ? 0 : v;
    }

    private static BigDecimal nullSafe(BigDecimal v)
    {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static BigDecimal scale6(BigDecimal v)
    {
        return nullSafe(v).setScale(QTY_SCALE, RoundingMode.HALF_UP);
    }

    private static String plain(BigDecimal v)
    {
        return nullSafe(v).stripTrailingZeros().toPlainString();
    }

    private static long asLong(Object v)
    {
        return v instanceof Number n ? n.longValue() : 0L;
    }

    private static BigDecimal asDecimal(Object v)
    {
        if (v instanceof BigDecimal b)
        {
            return b;
        }
        return v instanceof Number n ? BigDecimal.valueOf(n.doubleValue()) : BigDecimal.ZERO;
    }

    private static String asStr(Object v)
    {
        return v == null ? "" : String.valueOf(v);
    }

    private static String cut(String v, int limit)
    {
        if (v == null)
        {
            return null;
        }
        return v.length() <= limit ? v : v.substring(0, limit);
    }
}
