package com.bory.pmc.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.pmc.domain.PmcMpsLine;
import com.bory.pmc.domain.PmcMpsPlan;
import com.bory.pmc.domain.PmcSchedulePlan;
import com.bory.pmc.domain.PmcScheduleTask;
import com.bory.pmc.domain.vo.PmcCalendarVO;
import com.bory.pmc.domain.vo.PmcSchedulePlanVO;
import com.bory.pmc.domain.vo.PmcScheduleTaskVO;
import com.bory.pmc.domain.vo.PmcWorkshopLoadVO;
import com.bory.pmc.mapper.PmcScheduleCalendarMapper;
import com.bory.pmc.mapper.PmcSchedulePlanMapper;
import com.bory.pmc.mapper.PmcScheduleSourceMapper;
import com.bory.pmc.mapper.PmcScheduleTaskMapper;
import com.bory.pmc.service.IPmcScheduleService;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.service.IProductionOrderService;
import com.bory.mes.production.service.IWorkCenterService;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * PMC 生产排程服务实现
 * <p>
 * 排程算法口径（与表注释/设计定稿一致）：
 * <ol>
 * <li>行来源：计划挂 MPS 来源时取 pmc_mps_line 中 line_status=APPROVED、plan_qty>0 且未被本计划
 * 占用的行；独立排程（mpsPlanId 为空）按入参手工行铺任务。</li>
 * <li>车间选择：物料历史生产工单（不含作废）命中数最高的 workshop_site_id → 入参默认车间；
 * 两者都拿不到（或车间在窗口内无可排日历产能）时列入「未排程原因」，不中断整体。
 * 车间下拉虽以 site.primary_usage='PRODUCTION' 为准，但排程入参车间只校验站点存在且未删除——
 * 现网 PRODUCTION 主数据缺失，若强校验 usage 整个功能不可用，usage 约束由主数据侧收口。</li>
 * <li>工期：从窗口起点逐日消耗车间日历产能（day_type 非 WORK 或 capacity=0 跳过；
 * 未维护日按「标准工作日、产能优先取该车间启用工作中心主档标准产能合计、未配置时退回
 * 该车间 WORK 日均值」兜底，见 PmcScheduleCalendar 注释与 Q089），
 * 首个消耗日为 plan_start_date、消耗完为 plan_end_date；窗口末仍排不完 → 未排程（产能不足）。</li>
 * <li>序号：任务按 优先级(1最高)→需求交期 顺序落位，同车间同日按落位次序 10 步进编号；
 * 优先级取 pegging 需求单 MIN(priority)，无关联默认 5。</li>
 * <li>幂等：重排前物理清理本计划 PENDING/CANCELLED 未建单任务并复位其 MPS 行 SCHEDULED→APPROVED；
 * 存在 ORDERED 及以后（或已建单）任务时直接拒绝，绝不覆盖。</li>
 * <li>状态回写：排成功的行置 pmc_mps_line.line_status=SCHEDULED（本切片对该字段的唯一写入点，
 * 且只写自己本次排过的行，带 fromStatus 条件更新）。</li>
 * <li>建单：复用 {@code IProductionOrderService.createMo}，该方法内部强制 moStatus=DRAFT 且只 insert
 * 不下达（下达是独立方法 releaseMo，本类绝不调用），故工单停在草稿，锁料时机交计划员决定。</li>
 * </ol>
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class PmcScheduleServiceImpl implements IPmcScheduleService
{
    /** 编码中心规则：排程计划号（SCH-YYYYMM-XXXXX） */
    private static final String RULE_SCHEDULE_PLAN = "PMC_SCHEDULE_PLAN";

    /** 计划状态 */
    private static final String PLAN_DRAFT = "DRAFT";
    private static final String PLAN_PUBLISHED = "PUBLISHED";

    /** 任务状态 */
    private static final String TASK_PENDING = "PENDING";
    private static final String TASK_ORDERED = "ORDERED";
    private static final String TASK_CANCELLED = "CANCELLED";

    /** 不可被自动排程覆盖的任务状态（已建单及以后） */
    private static final List<String> TASK_BLOCKED_STATUSES = List.of("ORDERED", "RELEASED", "IN_PROGRESS", "COMPLETED");

    /** MPS 行状态（APPROVED→SCHEDULED 由本切片写入，见类注释第 6 条） */
    private static final String MPS_LINE_APPROVED = "APPROVED";
    private static final String MPS_LINE_SCHEDULED = "SCHEDULED";

    /** 行号/序号步进 */
    private static final int STEP = 10;

    /** 优先级缺省值（1-9，1 最高） */
    private static final int DEFAULT_PRIORITY = 5;

    /** 分片大小（批量 IN / 批量写入） */
    private static final int CHUNK_SIZE = 500;

    /** 负荷/日历区间上限（天） */
    private static final int MAX_RANGE_DAYS = 366;

    private static final BigDecimal ZERO_QTY = BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);

    @Autowired
    private PmcSchedulePlanMapper planMapper;

    @Autowired
    private PmcScheduleTaskMapper taskMapper;

    @Autowired
    private PmcScheduleCalendarMapper calendarMapper;

    @Autowired
    private PmcScheduleSourceMapper sourceMapper;

    @Autowired
    private IProductionOrderService productionOrderService;

    /** 工作中心主档读取（Q089）：日历未维护日的兜底产能优先取车间启用工作中心的标准产能合计 */
    @Autowired(required = false)
    private IWorkCenterService workCenterService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    // ------------------------------------------------------------------ 计划 CRUD

    @Override
    public IPage<PmcSchedulePlanVO> selectPlanPage(Page<PmcSchedulePlan> page, PmcSchedulePlan query)
    {
        PmcSchedulePlan q = query == null ? new PmcSchedulePlan() : query;
        LambdaQueryWrapper<PmcSchedulePlan> wrapper = new LambdaQueryWrapper<PmcSchedulePlan>()
                .like(StringUtils.hasText(q.getPlanNo()), PmcSchedulePlan::getPlanNo, q.getPlanNo())
                .like(StringUtils.hasText(q.getPlanName()), PmcSchedulePlan::getPlanName, q.getPlanName())
                .eq(StringUtils.hasText(q.getStatus()), PmcSchedulePlan::getStatus, q.getStatus())
                .eq(q.getMpsPlanId() != null, PmcSchedulePlan::getMpsPlanId, q.getMpsPlanId())
                .orderByDesc(PmcSchedulePlan::getId);
        Page<PmcSchedulePlan> pageResult = planMapper.selectPage(page, wrapper);
        List<PmcSchedulePlanVO> vos = pageResult.getRecords().stream().map(PmcSchedulePlanVO::of).collect(Collectors.toList());
        if (!vos.isEmpty())
        {
            List<Long> planIds = vos.stream().map(PmcSchedulePlanVO::getId).toList();
            Map<Long, PmcScheduleTaskVO.PlanTaskCount> counts = new HashMap<>();
            for (List<Long> chunk : partition(planIds, CHUNK_SIZE))
            {
                for (PmcScheduleTaskVO.PlanTaskCount row : taskMapper.selectTaskCountByPlanIds(chunk))
                {
                    counts.put(row.getPlanId(), row);
                }
            }
            Map<Long, String> mpsPlanNos = loadMpsPlanNos(vos.stream().map(PmcSchedulePlanVO::getMpsPlanId)
                    .filter(Objects::nonNull).distinct().toList());
            for (PmcSchedulePlanVO vo : vos)
            {
                PmcScheduleTaskVO.PlanTaskCount c = counts.get(vo.getId());
                vo.setTaskCount(c == null ? 0 : c.getTaskCount());
                vo.setOrderedCount(c == null ? 0 : c.getOrderedCount());
                if (vo.getMpsPlanId() != null)
                {
                    vo.setMpsPlanNo(mpsPlanNos.get(vo.getMpsPlanId()));
                }
            }
        }
        Page<PmcSchedulePlanVO> voPage = new Page<>(pageResult.getCurrent(), pageResult.getSize(), pageResult.getTotal());
        voPage.setRecords(vos);
        return voPage;
    }

    @Override
    public PmcSchedulePlanVO selectPlanById(Long id)
    {
        PmcSchedulePlan plan = requirePlan(id);
        PmcSchedulePlanVO vo = PmcSchedulePlanVO.of(plan);
        if (plan.getMpsPlanId() != null)
        {
            vo.setMpsPlanNo(loadMpsPlanNos(List.of(plan.getMpsPlanId())).get(plan.getMpsPlanId()));
        }
        List<PmcScheduleTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<PmcScheduleTask>()
                .eq(PmcScheduleTask::getPlanId, id)
                .orderByAsc(PmcScheduleTask::getLineNo));
        vo.setTasks(tasks.stream().map(PmcScheduleTaskVO::of).collect(Collectors.toList()));
        vo.setTaskCount((int) tasks.stream().filter(t -> !TASK_CANCELLED.equals(t.getTaskStatus())).count());
        vo.setOrderedCount((int) tasks.stream().filter(t -> t.getProductionOrderId() != null).count());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PmcSchedulePlan createPlan(PmcSchedulePlan plan, String operator)
    {
        if (plan == null)
        {
            throw new ServiceException("排程计划信息不能为空");
        }
        if (!StringUtils.hasText(plan.getPlanName()))
        {
            throw new ServiceException("排程计划名称不能为空");
        }
        validateHorizon(plan.getHorizonStart(), plan.getHorizonEnd());
        if (plan.getMpsPlanId() != null && loadMpsPlanNos(List.of(plan.getMpsPlanId())).isEmpty())
        {
            throw new ServiceException("来源 MPS 计划不存在或已删除");
        }
        PmcSchedulePlan entity = new PmcSchedulePlan();
        entity.setPlanNo(businessCodeService.generate(RULE_SCHEDULE_PLAN));
        entity.setPlanName(plan.getPlanName().trim());
        entity.setMpsPlanId(plan.getMpsPlanId());
        entity.setHorizonStart(plan.getHorizonStart());
        entity.setHorizonEnd(plan.getHorizonEnd());
        entity.setStatus(PLAN_DRAFT);
        entity.setRemark(plan.getRemark());
        entity.setDelFlag("0");
        entity.setCreateBy(operator);
        entity.setUpdateBy(operator);
        try
        {
            planMapper.insert(entity);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("排程计划号冲突，请刷新后重试");
        }
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePlan(PmcSchedulePlan plan, String operator)
    {
        if (plan == null || plan.getId() == null)
        {
            throw new ServiceException("排程计划ID不能为空");
        }
        PmcSchedulePlan current = requirePlan(plan.getId());
        requireDraft(current);
        LocalDate start = plan.getHorizonStart() != null ? plan.getHorizonStart() : current.getHorizonStart();
        LocalDate end = plan.getHorizonEnd() != null ? plan.getHorizonEnd() : current.getHorizonEnd();
        validateHorizon(start, end);
        if (plan.getMpsPlanId() != null && !Objects.equals(plan.getMpsPlanId(), current.getMpsPlanId()))
        {
            Long taskCount = taskMapper.selectCount(new LambdaQueryWrapper<PmcScheduleTask>()
                    .eq(PmcScheduleTask::getPlanId, current.getId()));
            if (taskCount != null && taskCount > 0)
            {
                throw new ServiceException("计划已生成排程任务，不能改来源 MPS 计划，请新建排程计划");
            }
            if (loadMpsPlanNos(List.of(plan.getMpsPlanId())).isEmpty())
            {
                throw new ServiceException("来源 MPS 计划不存在或已删除");
            }
        }
        PmcSchedulePlan entity = new PmcSchedulePlan();
        entity.setId(current.getId());
        entity.setPlanName(StringUtils.hasText(plan.getPlanName()) ? plan.getPlanName().trim() : current.getPlanName());
        entity.setMpsPlanId(plan.getMpsPlanId() != null ? plan.getMpsPlanId() : current.getMpsPlanId());
        entity.setHorizonStart(start);
        entity.setHorizonEnd(end);
        entity.setRemark(plan.getRemark());
        entity.setUpdateBy(operator);
        planMapper.updateById(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deletePlans(Long[] ids, String operator)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的排程计划");
        }
        for (Long id : ids)
        {
            PmcSchedulePlan plan = requirePlan(id);
            if (PLAN_PUBLISHED.equals(plan.getStatus()))
            {
                throw new ServiceException("计划【" + plan.getPlanNo() + "】已发布，不能删除，请走变更流程");
            }
            Long ordered = taskMapper.selectCount(new LambdaQueryWrapper<PmcScheduleTask>()
                    .eq(PmcScheduleTask::getPlanId, id)
                    .isNotNull(PmcScheduleTask::getProductionOrderId));
            if (ordered != null && ordered > 0)
            {
                throw new ServiceException("计划【" + plan.getPlanNo() + "】存在已建单任务，不能删除");
            }
        }
        // 先物理清理同计划历史逻辑删除任务（uk_pmc_schedule_task 含 del_flag，复用行号会撞键），再连带逻辑删除
        taskMapper.purgeDeletedTasksByPlanIds(List.of(ids));
        planMapper.purgeDeletedPlanKeys(List.of(ids));
        planMapper.deleteByIds(List.of(ids));
        taskMapper.delete(new LambdaQueryWrapper<PmcScheduleTask>().in(PmcScheduleTask::getPlanId, List.of(ids)));
    }

    // ------------------------------------------------------------------ 自动排程

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AutoScheduleResult autoSchedule(Long planId, AutoScheduleRequest request, String operator)
    {
        // 计划头行锁（当前读）：并发自动排程串行化，后到者在锁释放后看到前者重建的任务与占用，
        // 杜绝同一计划 purge/重建互踩产生重复任务
        PmcSchedulePlan plan = requirePlanForUpdate(planId);
        requireDraft(plan);
        AutoScheduleRequest req = request == null ? new AutoScheduleRequest() : request;

        // 幂等护栏：已建单/已下达任务不可被自动排程覆盖，遇到直接拒绝
        Long blocked = taskMapper.selectCount(new LambdaQueryWrapper<PmcScheduleTask>()
                .eq(PmcScheduleTask::getPlanId, planId)
                .and(w -> w.in(PmcScheduleTask::getTaskStatus, TASK_BLOCKED_STATUSES)
                        .or().isNotNull(PmcScheduleTask::getProductionOrderId)));
        if (blocked != null && blocked > 0)
        {
            throw new ServiceException("计划【" + plan.getPlanNo() + "】已存在建单/下达后的排程任务，自动排程不允许覆盖，请新建计划或先处理已有任务");
        }

        // 清理旧 PENDING/CANCELLED 任务并复位其 MPS 行（SCHEDULED→APPROVED），保证重复排程可重入
        List<Long> resetIds = taskMapper.selectRerunnableMpsLineIds(planId);
        taskMapper.purgeRerunnableTasks(planId);
        updateMpsLineStatusChunked(resetIds, MPS_LINE_SCHEDULED, MPS_LINE_APPROVED, operator);
        Set<Long> occupied = new LinkedHashSet<>(taskMapper.selectOccupiedMpsLineIds(planId));

        LocalDate windowStart = req.getDateStart() != null && req.getDateStart().isAfter(plan.getHorizonStart())
                ? req.getDateStart() : plan.getHorizonStart();
        LocalDate windowEnd = req.getDateEnd() != null && req.getDateEnd().isBefore(plan.getHorizonEnd())
                ? req.getDateEnd() : plan.getHorizonEnd();
        if (windowStart.isAfter(windowEnd))
        {
            throw new ServiceException("排程窗口开始不能晚于结束（且需落在计划展望期内）");
        }

        List<ScheduleLine> lines = collectLines(plan, req, occupied);
        AutoScheduleResult result = new AutoScheduleResult();
        if (lines.isEmpty())
        {
            return result;
        }

        // 落位顺序：优先级升序（1 最高）→ 需求交期 → 行号
        lines.sort(Comparator.comparing((ScheduleLine l) -> l.priority)
                .thenComparing(l -> l.requiredDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(l -> l.lineNo, Comparator.nullsLast(Comparator.naturalOrder())));

        Map<Long, PmcCalendarVO.WorkshopOption> siteCache = new HashMap<>();
        Map<Long, NavigableMap<LocalDate, BigDecimal>> poolCache = new HashMap<>();
        Map<String, Integer> seqCounters = new HashMap<>();
        Long defaultSiteId = req.getDefaultWorkshopSiteId();
        if (defaultSiteId != null)
        {
            siteCache.putAll(loadSites(List.of(defaultSiteId)));
            if (!siteCache.containsKey(defaultSiteId))
            {
                throw new ServiceException("默认车间不存在或已删除：" + defaultSiteId);
            }
        }

        int lineNo = STEP;
        List<PmcScheduleTask> toInsert = new ArrayList<>();
        List<Long> scheduledMpsLineIds = new ArrayList<>();
        for (ScheduleLine line : lines)
        {
            if (line.missingMaterial)
            {
                result.getRejectedLines().add(reject(line, "物料不存在或已删除"));
                continue;
            }
            if (line.qty.signum() <= 0)
            {
                result.getRejectedLines().add(reject(line, "排程数量必须大于 0"));
                continue;
            }
            Long siteId = resolveWorkshop(line, defaultSiteId, poolCache, siteCache, windowStart, windowEnd);
            if (siteId == null)
            {
                result.getRejectedLines().add(reject(line, "无可用车间：物料无历史工单车间且默认车间未配置或无日历产能"));
                continue;
            }
            NavigableMap<LocalDate, BigDecimal> pool = poolCache.get(siteId);
            Placement place = place(line.qty, windowStart, windowEnd, pool);
            if (place == null)
            {
                result.getRejectedLines().add(reject(line, "展望期内车间产能不足，无法排完数量 " + plainQty(line.qty)));
                continue;
            }
            String seqKey = siteId + "|" + place.start;
            int seq = seqCounters.merge(seqKey, STEP, Integer::sum);
            PmcScheduleTask task = new PmcScheduleTask();
            task.setId(IdWorker.getId());
            task.setPlanId(planId);
            task.setLineNo(lineNo);
            task.setMpsLineId(line.mpsLineId);
            task.setMaterialId(line.materialId);
            task.setMaterialCode(line.materialCode);
            task.setMaterialName(line.materialName);
            task.setSpecModel(line.specModel);
            task.setBaseUnitId(line.baseUnitId);
            task.setBaseUom(line.baseUom);
            task.setScheduleQty(line.qty);
            PmcCalendarVO.WorkshopOption site = siteCache.get(siteId);
            task.setWorkshopSiteId(siteId);
            if (site != null)
            {
                task.setWorkshopSiteCode(site.getSiteCode());
                task.setWorkshopSiteName(site.getSiteName());
            }
            task.setPlanStartDate(place.start);
            task.setPlanEndDate(place.end);
            task.setSequenceNo(seq);
            task.setPriority(line.priority);
            task.setTaskStatus(TASK_PENDING);
            task.setRemark(line.remark);
            task.setDelFlag("0");
            task.setCreateBy(operator);
            task.setUpdateBy(operator);
            toInsert.add(task);
            if (line.mpsLineId != null)
            {
                scheduledMpsLineIds.add(line.mpsLineId);
            }
            lineNo += STEP;
        }
        for (PmcScheduleTask task : toInsert)
        {
            taskMapper.insert(task);
        }
        // 唯一的 pmc_mps_line 写入点：只回写本计划本次排上的行（带 fromStatus 校验）
        updateMpsLineStatusChunked(scheduledMpsLineIds, MPS_LINE_APPROVED, MPS_LINE_SCHEDULED, operator);
        result.setScheduledCount(toInsert.size());
        return result;
    }

    /** 行来源：MPS 已审核行 或 独立排程手工行，统一成 ScheduleLine */
    private List<ScheduleLine> collectLines(PmcSchedulePlan plan, AutoScheduleRequest req, Set<Long> occupied)
    {
        List<ScheduleLine> lines = new ArrayList<>();
        if (plan.getMpsPlanId() != null)
        {
            List<PmcMpsLine> mpsLines = sourceMapper.selectApprovedMpsLines(plan.getMpsPlanId(), null);
            mpsLines = mpsLines.stream().filter(l -> !occupied.contains(l.getId())).toList();
            if (mpsLines.isEmpty())
            {
                return lines;
            }
            Map<Long, Integer> priorities = new HashMap<>();
            for (List<Long> chunk : partition(mpsLines.stream().map(PmcMpsLine::getId).toList(), CHUNK_SIZE))
            {
                for (PmcScheduleTaskVO.MpsLinePriority row : sourceMapper.selectDemandPriorityByMpsLineIds(chunk))
                {
                    priorities.put(row.getMpsLineId(), row.getPriority());
                }
            }
            Map<Long, Long> historySite = loadMaterialBestWorkshops(mpsLines.stream()
                    .map(PmcMpsLine::getMaterialId).filter(Objects::nonNull).distinct().toList());
            for (PmcMpsLine ml : mpsLines)
            {
                ScheduleLine line = new ScheduleLine();
                line.mpsLineId = ml.getId();
                line.lineNo = ml.getLineNo();
                line.materialId = ml.getMaterialId();
                line.materialCode = ml.getMaterialCode();
                line.materialName = ml.getMaterialName();
                line.specModel = ml.getSpecModel();
                line.baseUnitId = ml.getBaseUnitId();
                line.baseUom = ml.getBaseUom();
                line.qty = scale6(ml.getPlanQty());
                line.priority = clampPriority(priorities.get(ml.getId()));
                line.requiredDate = ml.getRequiredDate();
                line.historyWorkshopSiteId = historySite.get(ml.getMaterialId());
                line.remark = "自动排程：MPS 计划行 " + ml.getLineNo();
                lines.add(line);
            }
        }
        else
        {
            if (req.getManualLines() == null || req.getManualLines().isEmpty())
            {
                throw new ServiceException("独立排程计划请提交手工排程行（materialLines）");
            }
            List<Long> materialIds = req.getManualLines().stream().map(ManualLine::getMaterialId)
                    .filter(Objects::nonNull).distinct().toList();
            Map<Long, PmcScheduleTaskVO.MaterialSnapshot> snapshots = new HashMap<>();
            for (List<Long> chunk : partition(materialIds, CHUNK_SIZE))
            {
                for (PmcScheduleTaskVO.MaterialSnapshot snap : sourceMapper.selectMaterialSnapshots(chunk))
                {
                    snapshots.put(snap.getMaterialId(), snap);
                }
            }
            Map<Long, Long> historySite = loadMaterialBestWorkshops(materialIds);
            int seq = 0;
            for (ManualLine ml : req.getManualLines())
            {
                seq++;
                ScheduleLine line = new ScheduleLine();
                line.lineNo = seq * STEP;
                line.materialId = ml.getMaterialId();
                line.qty = scale6(ml.getScheduleQty());
                line.priority = clampPriority(ml.getPriority());
                line.historyWorkshopSiteId = ml.getWorkshopSiteId() != null ? ml.getWorkshopSiteId()
                        : historySite.get(ml.getMaterialId());
                line.fixedWorkshopSiteId = ml.getWorkshopSiteId();
                line.remark = "自动排程：独立排程手工行";
                PmcScheduleTaskVO.MaterialSnapshot snap = ml.getMaterialId() == null ? null : snapshots.get(ml.getMaterialId());
                if (snap == null)
                {
                    line.missingMaterial = true;
                }
                else
                {
                    line.materialCode = snap.getMaterialCode();
                    line.materialName = snap.getMaterialName();
                    line.specModel = snap.getSpecModel();
                    line.baseUnitId = snap.getBaseUnitId();
                    line.baseUom = snap.getBaseUom();
                }
                lines.add(line);
            }
        }
        return lines;
    }

    /** 物料→历史最常用车间（命中数最高；并列取车间ID小者，保证确定性） */
    private Map<Long, Long> loadMaterialBestWorkshops(List<Long> materialIds)
    {
        Map<Long, Map<Long, Integer>> hits = new HashMap<>();
        for (List<Long> chunk : partition(materialIds, CHUNK_SIZE))
        {
            for (PmcScheduleTaskVO.MaterialWorkshopHit row : sourceMapper.selectMaterialWorkshopHits(chunk))
            {
                hits.computeIfAbsent(row.getMaterialId(), k -> new HashMap<>())
                        .merge(row.getWorkshopSiteId(), row.getHitCount(), Integer::sum);
            }
        }
        Map<Long, Long> best = new HashMap<>();
        hits.forEach((materialId, sites) -> {
            Long siteId = sites.entrySet().stream()
                    .sorted(Comparator.<Map.Entry<Long, Integer>>comparingInt(Map.Entry::getValue).reversed()
                            .thenComparing(Map.Entry::getKey))
                    .map(Map.Entry::getKey).findFirst().orElse(null);
            if (siteId != null)
            {
                best.put(materialId, siteId);
            }
        });
        return best;
    }

    /** 车间解析：行指定车间 → 历史最常用（需有可排产能）→ 默认车间；均不可用返回 null */
    private Long resolveWorkshop(ScheduleLine line, Long defaultSiteId,
            Map<Long, NavigableMap<LocalDate, BigDecimal>> poolCache, Map<Long, PmcCalendarVO.WorkshopOption> siteCache,
            LocalDate windowStart, LocalDate windowEnd)
    {
        if (line.missingMaterial || line.qty.signum() <= 0)
        {
            return null;
        }
        if (line.fixedWorkshopSiteId != null && capacity(line.fixedWorkshopSiteId, poolCache, siteCache, windowStart, windowEnd) != null)
        {
            return line.fixedWorkshopSiteId;
        }
        if (line.historyWorkshopSiteId != null && line.historyWorkshopSiteId.equals(defaultSiteId)
                && capacity(defaultSiteId, poolCache, siteCache, windowStart, windowEnd) != null)
        {
            return defaultSiteId;
        }
        if (line.historyWorkshopSiteId != null && !line.historyWorkshopSiteId.equals(defaultSiteId)
                && capacity(line.historyWorkshopSiteId, poolCache, siteCache, windowStart, windowEnd) != null)
        {
            return line.historyWorkshopSiteId;
        }
        if (defaultSiteId != null && capacity(defaultSiteId, poolCache, siteCache, windowStart, windowEnd) != null)
        {
            return defaultSiteId;
        }
        return null;
    }

    /** 取车间可排产能池（缓存；无日历或全窗口无 WORK 产能返回 null 表示该车间不可用） */
    private NavigableMap<LocalDate, BigDecimal> capacity(Long siteId,
            Map<Long, NavigableMap<LocalDate, BigDecimal>> poolCache, Map<Long, PmcCalendarVO.WorkshopOption> siteCache,
            LocalDate windowStart, LocalDate windowEnd)
    {
        if (siteId == null)
        {
            return null;
        }
        if (poolCache.containsKey(siteId))
        {
            NavigableMap<LocalDate, BigDecimal> pool = poolCache.get(siteId);
            return pool == null ? null : pool;
        }
        NavigableMap<LocalDate, BigDecimal> pool = buildCapacityPool(siteId, windowStart, windowEnd);
        poolCache.put(siteId, pool);
        if (pool != null && !siteCache.containsKey(siteId))
        {
            siteCache.putAll(loadSites(List.of(siteId)));
        }
        return pool;
    }

    /**
     * 日历产能池：day_type=WORK 且 capacity>0 的日期入池（同天多班次求和）；
     * 有维护记录但未覆盖的日期按「标准工作日 + 兜底产能」填充：兜底产能优先取该车间
     * 启用工作中心主档的标准日产能合计（Q089 产能读取），主档未配置时退回该车间 WORK 日均值；
     * 区间内一条聚合查询，无任何 WORK 产能返回 null（车间不可排）。
     * 包内可见以便单测直接验证兜底产能口径（Q089）。
     */
    NavigableMap<LocalDate, BigDecimal> buildCapacityPool(Long siteId, LocalDate windowStart, LocalDate windowEnd)
    {
        List<PmcCalendarVO.DayCapacity> rows =
                calendarMapper.selectWorkCapacityBySiteDates(List.of(siteId), windowStart, windowEnd);
        if (rows.isEmpty())
        {
            return null;
        }
        Map<LocalDate, BigDecimal> declared = new HashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        int workDays = 0;
        for (PmcCalendarVO.DayCapacity row : rows)
        {
            declared.put(row.getCalendarDate(), row.getWorkQty());
            if (row.getWorkQty() != null && row.getWorkQty().signum() > 0)
            {
                total = total.add(row.getWorkQty());
                workDays++;
            }
        }
        if (workDays == 0)
        {
            return null;
        }
        BigDecimal avg = total.divide(BigDecimal.valueOf(workDays), 6, RoundingMode.HALF_UP);
        // Q089：工作中心主档标准产能合计优先作为未维护日的兜底产能（主档缺失/未配置退回均值）
        BigDecimal fallback = avg;
        if (workCenterService != null)
        {
            BigDecimal wcStd = workCenterService.selectEnabledStdCapacity(siteId);
            if (wcStd != null && wcStd.signum() > 0)
            {
                fallback = wcStd;
            }
        }
        BigDecimal dayFallback = fallback;
        NavigableMap<LocalDate, BigDecimal> pool = new TreeMap<>();
        for (LocalDate d = windowStart; !d.isAfter(windowEnd); d = d.plusDays(1))
        {
            BigDecimal cap = declared.getOrDefault(d, dayFallback);
            if (cap != null && cap.signum() > 0)
            {
                pool.put(d, cap);
            }
        }
        return pool.isEmpty() ? null : pool;
    }

    /**
     * 逐日消耗产能铺一行：返回首个/末个消耗日；窗口内排不完返回 null。
     * pool 会被就地扣减（跨行共享产能）。
     */
    private Placement place(BigDecimal qty, LocalDate from, LocalDate windowEnd, NavigableMap<LocalDate, BigDecimal> pool)
    {
        BigDecimal remaining = qty;
        LocalDate cursor = from;
        LocalDate start = null;
        LocalDate end = null;
        while (remaining.signum() > 0)
        {
            LocalDate day = pool.ceilingKey(cursor);
            if (day == null || day.isAfter(windowEnd))
            {
                return null;
            }
            BigDecimal cap = pool.get(day);
            if (cap == null || cap.signum() <= 0)
            {
                cursor = day.plusDays(1);
                continue;
            }
            BigDecimal take = remaining.compareTo(cap) <= 0 ? remaining : cap;
            pool.put(day, cap.subtract(take));
            if (start == null)
            {
                start = day;
            }
            end = day;
            remaining = remaining.subtract(take);
            if (remaining.signum() > 0 && take.compareTo(cap) == 0)
            {
                cursor = day.plusDays(1);
            }
        }
        return start == null ? null : new Placement(start, end);
    }

    // ------------------------------------------------------------------ 负荷矩阵

    @Override
    public List<PmcWorkshopLoadVO> selectPlanLoad(Long planId)
    {
        PmcSchedulePlan plan = requirePlan(planId);
        LocalDate begin = plan.getHorizonStart();
        LocalDate end = plan.getHorizonEnd();
        if (ChronoUnit.DAYS.between(begin, end) + 1 > MAX_RANGE_DAYS)
        {
            throw new ServiceException("计划展望期超过 " + MAX_RANGE_DAYS + " 天，无法生成负荷矩阵");
        }

        // 车间集合 = 本计划任务车间 ∪ 窗口内维护过日历的车间 ∪ PRODUCTION 主数据车间
        Set<Long> siteIds = new LinkedHashSet<>();
        for (PmcScheduleTask t : taskMapper.selectList(new LambdaQueryWrapper<PmcScheduleTask>()
                .select(PmcScheduleTask::getWorkshopSiteId)
                .eq(PmcScheduleTask::getPlanId, planId)
                .ne(PmcScheduleTask::getTaskStatus, TASK_CANCELLED)))
        {
            if (t.getWorkshopSiteId() != null)
            {
                siteIds.add(t.getWorkshopSiteId());
            }
        }
        // 产能一次聚合取全窗口（不限车间，再按 siteIds 过滤使用）
        List<PmcCalendarVO.DayCapacity> capRows = calendarMapper.selectWorkCapacityBySiteDates(null, begin, end);
        for (PmcCalendarVO.DayCapacity row : capRows)
        {
            siteIds.add(row.getSiteId());
        }
        sourceMapper.selectProductionSites().forEach(s -> siteIds.add(s.getSiteId()));

        Map<Long, Map<LocalDate, PmcCalendarVO.DayCapacity>> capBySite = new HashMap<>();
        for (PmcCalendarVO.DayCapacity row : capRows)
        {
            capBySite.computeIfAbsent(row.getSiteId(), k -> new HashMap<>()).put(row.getCalendarDate(), row);
        }

        Map<String, PmcScheduleTaskVO.DailyLoadRow> loadByCell = new HashMap<>();
        List<Long> siteList = new ArrayList<>(siteIds);
        for (List<Long> chunk : partition(siteList, CHUNK_SIZE))
        {
            for (PmcScheduleTaskVO.DailyLoadRow row : taskMapper.selectWorkshopDailyLoad(begin, end, chunk))
            {
                loadByCell.put(row.getSiteId() + "|" + row.getLoadDate(), row);
            }
        }
        Map<Long, PmcCalendarVO.WorkshopOption> sites = siteIds.isEmpty()
                ? Map.of() : loadSites(new ArrayList<>(siteIds));

        List<PmcWorkshopLoadVO> result = new ArrayList<>();
        List<Long> orderedSites = new ArrayList<>(siteIds);
        orderedSites.sort(Comparator.comparing(id -> {
            PmcCalendarVO.WorkshopOption s = sites.get(id);
            return s == null || s.getSiteCode() == null ? String.valueOf(id) : s.getSiteCode();
        }));
        for (Long siteId : orderedSites)
        {
            Map<LocalDate, PmcCalendarVO.DayCapacity> dayRows = capBySite.getOrDefault(siteId, Map.of());
            BigDecimal avg = avgWorkCapacity(dayRows);
            PmcCalendarVO.WorkshopOption site = sites.get(siteId);
            for (LocalDate d = begin; !d.isAfter(end); d = d.plusDays(1))
            {
                PmcScheduleTaskVO.DailyLoadRow load = loadByCell.get(siteId + "|" + d);
                BigDecimal taskQty = load == null || load.getTaskQty() == null ? ZERO_QTY
                        : scale6(load.getTaskQty());
                PmcWorkshopLoadVO vo = new PmcWorkshopLoadVO();
                vo.setSiteId(siteId);
                if (site != null)
                {
                    vo.setSiteCode(site.getSiteCode());
                    vo.setSiteName(site.getSiteName());
                }
                vo.setLoadDate(d);
                vo.setTaskQty(taskQty);
                vo.setTaskCount(load == null ? 0 : load.getTaskCount());
                PmcCalendarVO.DayCapacity day = dayRows.get(d);
                if (dayRows.isEmpty())
                {
                    vo.setCapacityQty(null);
                    vo.setCapacityEstimated(0);
                }
                else if (day == null)
                {
                    vo.setCapacityQty(avg == null ? null : scale6(avg));
                    vo.setCapacityEstimated(1);
                }
                else
                {
                    vo.setCapacityQty(scale6(day.getWorkQty()));
                    vo.setCapacityEstimated(0);
                }
                vo.setLevel(judgeLevel(taskQty, vo.getCapacityQty()));
                result.add(vo);
            }
        }
        return result;
    }

    /** 三档判定：超产 OVER / 满负荷 FULL / 空闲 FREE；产能未知（无日历）时按 FREE 展示、有任务记 OVER */
    private String judgeLevel(BigDecimal taskQty, BigDecimal capacityQty)
    {
        if (capacityQty == null)
        {
            return taskQty.signum() > 0 ? "OVER" : "FREE";
        }
        int cmp = taskQty.compareTo(capacityQty);
        if (cmp > 0)
        {
            return "OVER";
        }
        if (cmp == 0)
        {
            return capacityQty.signum() > 0 ? "FULL" : "FREE";
        }
        return "FREE";
    }

    private BigDecimal avgWorkCapacity(Map<LocalDate, PmcCalendarVO.DayCapacity> dayRows)
    {
        BigDecimal total = BigDecimal.ZERO;
        int days = 0;
        for (PmcCalendarVO.DayCapacity row : dayRows.values())
        {
            if (row.getWorkQty() != null && row.getWorkQty().signum() > 0)
            {
                total = total.add(row.getWorkQty());
                days++;
            }
        }
        return days == 0 ? null : total.divide(BigDecimal.valueOf(days), 6, RoundingMode.HALF_UP);
    }

    // ------------------------------------------------------------------ 任务手工调整

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTask(PmcScheduleTask task, String operator)
    {
        if (task == null || task.getId() == null)
        {
            throw new ServiceException("排程任务ID不能为空");
        }
        PmcScheduleTask current = requireTask(task.getId());
        if (!TASK_PENDING.equals(current.getTaskStatus()))
        {
            throw new ServiceException("仅待建单（PENDING）任务可修改，任务【" + current.getId() + "】当前状态 " + current.getTaskStatus());
        }
        PmcSchedulePlan plan = requirePlan(current.getPlanId());
        requireDraft(plan);

        PmcScheduleTask entity = new PmcScheduleTask();
        entity.setId(current.getId());
        entity.setPriority(task.getPriority() != null ? clampPriority(task.getPriority()) : current.getPriority());

        boolean layoutChanged = false;
        Long siteId = current.getWorkshopSiteId();
        if (task.getWorkshopSiteId() != null && !task.getWorkshopSiteId().equals(current.getWorkshopSiteId()))
        {
            PmcCalendarVO.WorkshopOption site = loadSites(List.of(task.getWorkshopSiteId())).get(task.getWorkshopSiteId());
            if (site == null)
            {
                throw new ServiceException("目标车间不存在或已删除：" + task.getWorkshopSiteId());
            }
            siteId = site.getSiteId();
            entity.setWorkshopSiteId(siteId);
            entity.setWorkshopSiteCode(site.getSiteCode());
            entity.setWorkshopSiteName(site.getSiteName());
            layoutChanged = true;
        }
        BigDecimal qty = task.getScheduleQty() != null ? scale6(task.getScheduleQty()) : scale6(current.getScheduleQty());
        if (qty.signum() <= 0)
        {
            throw new ServiceException("排程数量必须大于 0");
        }
        if (qty.compareTo(scale6(current.getScheduleQty())) != 0)
        {
            entity.setScheduleQty(qty);
            layoutChanged = true;
        }
        LocalDate start = task.getPlanStartDate() != null ? task.getPlanStartDate() : current.getPlanStartDate();
        if (start.isBefore(plan.getHorizonStart()) || start.isAfter(plan.getHorizonEnd()))
        {
            throw new ServiceException("计划开工日期必须落在计划展望期内");
        }
        if (!start.equals(current.getPlanStartDate()))
        {
            layoutChanged = true;
        }

        if (layoutChanged)
        {
            // 重算工期：该车间日历产能扣掉其它任务占用后，从新开工日逐日消耗
            NavigableMap<LocalDate, BigDecimal> pool = buildCapacityPool(siteId, start, plan.getHorizonEnd());
            if (pool == null)
            {
                throw new ServiceException("目标车间在剩余展望期内无可排日历产能，请先维护工作日历");
            }
            subtractOccupancy(pool, siteId, start, plan.getHorizonEnd(), current.getId());
            Placement placed = place(qty, start, plan.getHorizonEnd(), pool);
            if (placed == null)
            {
                throw new ServiceException("车间日历产能在计划展望期内无法排完数量 " + plainQty(qty) + "，请调整数量/开工日或换车间");
            }
            entity.setPlanStartDate(placed.start);
            entity.setPlanEndDate(placed.end);
            if (task.getSequenceNo() != null && task.getSequenceNo() > 0)
            {
                entity.setSequenceNo(task.getSequenceNo());
            }
            else
            {
                // 同日序号取现有最大值 +10（不含自身）
                Integer maxSeq = 0;
                for (PmcScheduleTask sibling : taskMapper.selectList(new LambdaQueryWrapper<PmcScheduleTask>()
                        .eq(PmcScheduleTask::getWorkshopSiteId, siteId)
                        .eq(PmcScheduleTask::getPlanStartDate, placed.start)
                        .ne(PmcScheduleTask::getTaskStatus, TASK_CANCELLED)
                        .ne(PmcScheduleTask::getId, current.getId())))
                {
                    if (sibling.getSequenceNo() != null && sibling.getSequenceNo() > maxSeq)
                    {
                        maxSeq = sibling.getSequenceNo();
                    }
                }
                entity.setSequenceNo(maxSeq + STEP);
            }
        }
        entity.setRemark(task.getRemark());
        entity.setUpdateBy(operator);
        taskMapper.updateById(entity);
    }

    /** 从产能池扣减同车间其它有效任务（排除本任务）的均摊占用 */
    private void subtractOccupancy(NavigableMap<LocalDate, BigDecimal> pool, Long siteId, LocalDate begin,
            LocalDate end, Long excludeTaskId)
    {
        List<PmcScheduleTask> others = taskMapper.selectList(new LambdaQueryWrapper<PmcScheduleTask>()
                .eq(PmcScheduleTask::getWorkshopSiteId, siteId)
                .ne(PmcScheduleTask::getTaskStatus, TASK_CANCELLED)
                .ne(PmcScheduleTask::getId, excludeTaskId)
                .le(PmcScheduleTask::getPlanStartDate, end)
                .ge(PmcScheduleTask::getPlanEndDate, begin));
        for (PmcScheduleTask other : others)
        {
            if (other.getPlanStartDate() == null || other.getPlanEndDate() == null)
            {
                continue;
            }
            long days = ChronoUnit.DAYS.between(other.getPlanStartDate(), other.getPlanEndDate()) + 1;
            if (days <= 0)
            {
                days = 1;
            }
            BigDecimal perDay = scale6(other.getScheduleQty()).divide(BigDecimal.valueOf(days), 6, RoundingMode.HALF_UP);
            LocalDate from = other.getPlanStartDate().isBefore(begin) ? begin : other.getPlanStartDate();
            LocalDate to = other.getPlanEndDate().isAfter(end) ? end : other.getPlanEndDate();
            for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1))
            {
                BigDecimal cap = pool.get(d);
                if (cap != null)
                {
                    pool.put(d, cap.subtract(perDay).max(BigDecimal.ZERO));
                }
            }
        }
        pool.entrySet().removeIf(e -> e.getValue().signum() <= 0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteTasks(Long[] ids, String operator)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的排程任务");
        }
        List<PmcScheduleTask> tasks = new ArrayList<>();
        for (List<Long> chunk : partition(List.of(ids), CHUNK_SIZE))
        {
            tasks.addAll(taskMapper.selectBatchIds(chunk));
        }
        for (PmcScheduleTask task : tasks)
        {
            if (task.getProductionOrderId() != null)
            {
                throw new ServiceException("任务已建生产工单【" + task.getProductionOrderNo() + "】，不能删除");
            }
        }
        if (tasks.isEmpty())
        {
            throw new ServiceException("排程任务不存在或已删除");
        }
        taskMapper.purgeDeletedTaskKeys(tasks.stream().map(PmcScheduleTask::getId).toList());
        return taskMapper.deleteByIds(tasks.stream().map(PmcScheduleTask::getId).toList());
    }

    // ------------------------------------------------------------------ 发布与建单

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publishPlan(Long planId, String operator)
    {
        // 与自动排程同一计划头行锁：草稿→发布不得与并发重排交错，后到者拿锁后按最新状态判定
        PmcSchedulePlan plan = requirePlanForUpdate(planId);
        requireDraft(plan);
        List<PmcScheduleTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<PmcScheduleTask>()
                .eq(PmcScheduleTask::getPlanId, planId)
                .ne(PmcScheduleTask::getTaskStatus, TASK_CANCELLED));
        if (tasks.isEmpty())
        {
            throw new ServiceException("计划下没有有效排程任务，不能发布");
        }
        List<String> outOfRange = new ArrayList<>();
        for (PmcScheduleTask task : tasks)
        {
            if (task.getPlanStartDate().isBefore(plan.getHorizonStart()) || task.getPlanEndDate().isAfter(plan.getHorizonEnd()))
            {
                outOfRange.add("行" + task.getLineNo());
            }
        }
        if (!outOfRange.isEmpty())
        {
            throw new ServiceException("存在计划日期越出展望期的任务：" + String.join("、", outOfRange) + "，请先调整后再发布");
        }
        PmcSchedulePlan entity = new PmcSchedulePlan();
        entity.setId(planId);
        entity.setStatus(PLAN_PUBLISHED);
        entity.setPublishedBy(operator);
        entity.setPublishedTime(LocalDateTime.now());
        entity.setUpdateBy(operator);
        planMapper.updateById(entity);
    }

    /**
     * 建单：逐任务调用 {@code IProductionOrderService.createMo}。该方法只落 DRAFT 工单
     * （内部强制 moStatus=DRAFT、清运行字段，下达是独立的 releaseMo，本切片绝不调用），
     * 任一任务失败异常上抛、整批随事务回滚。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public CreateOrderResult createOrders(Long planId, List<Long> taskIds, String operator)
    {
        PmcSchedulePlan plan = requirePlan(planId);
        if (!PLAN_PUBLISHED.equals(plan.getStatus()))
        {
            throw new ServiceException("计划【" + plan.getPlanNo() + "】尚未发布，不能建生产工单");
        }
        LambdaQueryWrapper<PmcScheduleTask> wrapper = new LambdaQueryWrapper<PmcScheduleTask>()
                .eq(PmcScheduleTask::getPlanId, planId)
                .eq(PmcScheduleTask::getTaskStatus, TASK_PENDING)
                .isNull(PmcScheduleTask::getProductionOrderId);
        if (taskIds != null && !taskIds.isEmpty())
        {
            wrapper.in(PmcScheduleTask::getId, taskIds);
        }
        List<PmcScheduleTask> tasks = taskMapper.selectList(wrapper);
        if (tasks.isEmpty())
        {
            throw new ServiceException("没有可建单的待建单任务（需 PENDING 且未建工单）");
        }
        CreateOrderResult result = new CreateOrderResult();
        for (PmcScheduleTask task : tasks)
        {
            ProductionOrder mo = new ProductionOrder();
            mo.setProductId(task.getMaterialId());
            mo.setPlanQty(task.getScheduleQty());
            mo.setPlanStartDate(task.getPlanStartDate());
            mo.setPlanEndDate(task.getPlanEndDate());
            mo.setPriority(task.getPriority());
            mo.setWorkshopSiteId(task.getWorkshopSiteId());
            mo.setRemark("排程计划 " + plan.getPlanNo() + " 建单（排程任务行 " + task.getLineNo() + "）");
            // createMo 强制 DRAFT：只建草稿，何时下达（releaseMo 锁库存）由计划员决定
            Long moId = productionOrderService.createMo(mo, operator);
            PmcScheduleTask claim = new PmcScheduleTask();
            claim.setId(task.getId());
            claim.setProductionOrderId(moId);
            claim.setProductionOrderNo(mo.getMoNo());
            claim.setTaskStatus(TASK_ORDERED);
            claim.setUpdateBy(operator);
            // 建单抢占（当前读）：WHERE 命中 PENDING 且未建单才落 ORDERED；
            // 并发下后到者影响行数为 0，抛错回滚本事务内刚建的工单，杜绝同一排程任务双生 MO
            int claimed = taskMapper.update(claim, new LambdaUpdateWrapper<PmcScheduleTask>()
                    .eq(PmcScheduleTask::getId, task.getId())
                    .eq(PmcScheduleTask::getTaskStatus, TASK_PENDING)
                    .isNull(PmcScheduleTask::getProductionOrderId));
            if (claimed == 0)
            {
                throw new ServiceException("排程任务行" + task.getLineNo() + "已被他人建单，请刷新后重试");
            }
            result.getMoNos().add(mo.getMoNo());
        }
        result.setCreatedCount(result.getMoNos().size());
        return result;
    }

    // ------------------------------------------------------------------ 公共私有

    private void updateMpsLineStatusChunked(List<Long> mpsLineIds, String from, String to, String operator)
    {
        if (mpsLineIds == null || mpsLineIds.isEmpty())
        {
            return;
        }
        for (List<Long> chunk : partition(mpsLineIds, CHUNK_SIZE))
        {
            taskMapper.updateMpsLineStatus(chunk, from, to, operator);
        }
    }

    private Map<Long, String> loadMpsPlanNos(List<Long> ids)
    {
        if (ids == null || ids.isEmpty())
        {
            return Map.of();
        }
        Map<Long, String> nos = new HashMap<>();
        for (List<Long> chunk : partition(ids, CHUNK_SIZE))
        {
            for (PmcMpsPlan p : sourceMapper.selectMpsPlansByIds(chunk))
            {
                nos.put(p.getId(), p.getPlanNo());
            }
        }
        return nos;
    }

    private Map<Long, PmcCalendarVO.WorkshopOption> loadSites(List<Long> siteIds)
    {
        List<PmcCalendarVO.WorkshopOption> all = new ArrayList<>();
        for (List<Long> chunk : partition(siteIds, CHUNK_SIZE))
        {
            all.addAll(sourceMapper.selectSitesByIds(chunk));
        }
        return all.stream().collect(Collectors.toMap(PmcCalendarVO.WorkshopOption::getSiteId, Function.identity(), (a, b) -> a));
    }

    private PmcSchedulePlan requirePlan(Long id)
    {
        PmcSchedulePlan plan = id == null ? null : planMapper.selectById(id);
        if (plan == null)
        {
            throw new ServiceException("排程计划不存在或已删除");
        }
        return plan;
    }

    /**
     * 计划级写操作（自动排程/发布）专用：锁计划头后再读当前状态，跑在同一计划上的并发写串行化
     */
    private PmcSchedulePlan requirePlanForUpdate(Long id)
    {
        PmcSchedulePlan plan = id == null ? null : planMapper.selectByIdForUpdate(id);
        if (plan == null)
        {
            throw new ServiceException("排程计划不存在或已删除");
        }
        return plan;
    }

    private PmcScheduleTask requireTask(Long id)
    {
        PmcScheduleTask task = id == null ? null : taskMapper.selectById(id);
        if (task == null)
        {
            throw new ServiceException("排程任务不存在或已删除");
        }
        return task;
    }

    private void requireDraft(PmcSchedulePlan plan)
    {
        if (!PLAN_DRAFT.equals(plan.getStatus()))
        {
            throw new ServiceException("计划【" + plan.getPlanNo() + "】非草稿状态，不允许修改排程，请走变更流程");
        }
    }

    private void validateHorizon(LocalDate start, LocalDate end)
    {
        if (start == null || end == null)
        {
            throw new ServiceException("排程展望期起止不能为空");
        }
        if (start.isAfter(end))
        {
            throw new ServiceException("展望期开始不能晚于结束");
        }
        if (ChronoUnit.DAYS.between(start, end) + 1 > MAX_RANGE_DAYS)
        {
            throw new ServiceException("排程展望期不能超过 " + MAX_RANGE_DAYS + " 天");
        }
    }

    private static Integer clampPriority(Integer priority)
    {
        if (priority == null)
        {
            return DEFAULT_PRIORITY;
        }
        return Math.max(1, Math.min(9, priority));
    }

    private static BigDecimal scale6(BigDecimal value)
    {
        return value == null ? ZERO_QTY : value.setScale(6, RoundingMode.HALF_UP);
    }

    /** 展示用：去掉多余的 0 尾数 */
    private static String plainQty(BigDecimal value)
    {
        return value == null ? "0" : value.stripTrailingZeros().toPlainString();
    }

    private static RejectedLine reject(ScheduleLine line, String reason)
    {
        RejectedLine r = new RejectedLine();
        r.setMpsLineId(line.mpsLineId);
        r.setMaterialId(line.materialId);
        r.setMaterialCode(line.materialCode);
        r.setReason(reason);
        return r;
    }

    private static <T> List<List<T>> partition(List<T> list, int size)
    {
        List<List<T>> parts = new ArrayList<>();
        if (list == null)
        {
            return parts;
        }
        for (int i = 0; i < list.size(); i += size)
        {
            parts.add(list.subList(i, Math.min(i + size, list.size())));
        }
        return parts;
    }

    /** 落位中间态：一行待排任务（MPS 行或手工行统一形态） */
    private static final class ScheduleLine
    {
        private Long mpsLineId;
        private Integer lineNo;
        private Long materialId;
        private String materialCode;
        private String materialName;
        private String specModel;
        private Long baseUnitId;
        private String baseUom;
        private BigDecimal qty = ZERO_QTY;
        private int priority = DEFAULT_PRIORITY;
        private LocalDate requiredDate;
        private Long historyWorkshopSiteId;
        private Long fixedWorkshopSiteId;
        private boolean missingMaterial;
        private String remark;
    }

    /** 排程落位结果（首末消耗日） */
    private static final class Placement
    {
        private final LocalDate start;
        private final LocalDate end;

        private Placement(LocalDate start, LocalDate end)
        {
            this.start = start;
            this.end = end;
        }
    }
}
