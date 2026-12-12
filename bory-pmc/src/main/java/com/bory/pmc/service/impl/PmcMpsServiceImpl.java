package com.bory.pmc.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.pmc.domain.PmcDemand;
import com.bory.pmc.domain.PmcDemandLine;
import com.bory.pmc.domain.PmcMpsDemandRel;
import com.bory.pmc.domain.PmcMpsLine;
import com.bory.pmc.domain.PmcMpsPlan;
import com.bory.pmc.domain.vo.PmcMpsCalcResultVO;
import com.bory.pmc.domain.vo.PmcMpsLineVO;
import com.bory.pmc.domain.vo.PmcMpsPlanVO;
import com.bory.pmc.mapper.PmcMpsDemandRelMapper;
import com.bory.pmc.mapper.PmcMpsLineMapper;
import com.bory.pmc.mapper.PmcMpsPlanMapper;
import com.bory.pmc.mapper.PmcScheduleTaskMapper;
import com.bory.pmc.service.IPmcMpsService;
import com.bory.pmc.service.engine.PmcSupplyPool;
import com.bory.pmc.service.engine.PmcSupplyPoolBuilder;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * PMC 主生产计划服务实现：计划 CRUD + 期间化净需求运算 + pegging 回写。
 * <p>
 * <b>运算口径</b>（为什么这样定）：
 * <ol>
 * <li><b>期间桶</b>：毛需求按需求交期落在哪个期间就计入哪一期，不做「按交期精确到日」的运算——
 * MPS 是产销平衡层，粒度到周/月即可，逐日排产属排程切片。首期起点回退到自然边界（周一/月首）、
 * 末期收尾裁剪到展望期末，保证同一计划内所有物料共用一套期间边界，跨物料可比。</li>
 * <li><b>桶净需求 = max(毛需求 − 可用供应, 0)，且晚到的供应不算满足本期</b>：
 * 供应池 {@code allocate(materialId, gross, periodEnd)} 只吃「到货日 ≤ 期末」的量，
 * 期末之后才到的货留给下一期。这一句是 MPS 与齐套共用的口径（见 PmcSupplyPool），
 * 若放开成「总量够就行」，MPS 会显示无净需求而齐套说缺料。</li>
 * <li><b>有状态扣减、期间升序</b>：同一物料的供应按期间时间升序依次吃掉，
 * 前一期间占用的量不会再次满足后一期间，避免「一期吃两遍」把净需求算低。</li>
 * <li><b>幂等</b>：装载供应池时 excludePlanId 传本计划，使本计划旧行的计划量不会被当成供应扣掉；
 * 写新行前先物理删除本计划 DRAFT 行及其 rel，所以同一计划重复运算结果只由
 * 「当前需求池 + 当前供应」决定，与运算次数无关。</li>
 * <li><b>只读不写 MRP</b>：运算不产生 mrp_* 行、库存流水、采购申请、工单。</li>
 * </ol>
 * </p>
 * <p>
 * <b>pmc_demand_line.line_status 的唯一写入口</b>是本类（经
 * {@code PmcMpsDemandRelMapper#updateDemandLineStatus} 与 {@code #resetDemandLineStatus}）：
 * OPEN → PARTIAL/PLANNED 按「该需求行在所有 MPS 计划里的挂钩量合计 vs 需求量」判定，与 DDL 中
 * 「已排产量 = SUM(pmc_mps_demand_rel.allocated_qty)」同口径。需求切片只写 OPEN（建行）
 * 与 CLOSED（人工关闭），运算路径的 SQL 带 {@code line_status='OPEN'} 守卫，
 * 既不覆盖 CLOSED，也不会在重算时把 PLANNED 降级回 PARTIAL；
 * 取消计划（cancel）是唯一允许回落的入口，按删除挂钩后的剩余量把 PLANNED/PARTIAL 落回
 * OPEN/PARTIAL，SQL 守卫 {@code line_status <> 'CLOSED'} 保证人工关闭行永不被改写。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class PmcMpsServiceImpl implements IPmcMpsService
{
    /** 编码中心规则：MPS 计划号（MPS-YYYYMM-XXXXX） */
    private static final String RULE_PLAN = "PMC_MPS_PLAN";

    /** 计划名称列宽（pmc_mps_plan.plan_name varchar(128)） */
    private static final int PLAN_NAME_LIMIT = 128;

    /** 取消原因列宽（pmc_mps_plan.cancel_reason varchar(255)，见 Q093 迁移脚本） */
    private static final int CANCEL_REASON_LIMIT = 255;

    /** IN 查询/批量写每批条数（与供应池、MRP 同值） */
    private static final int IN_BATCH = 500;

    /** MPS 行号步进 */
    private static final int LINE_NO_STEP = 10;

    /** 期间类型：按周（周一起始） */
    private static final String PERIOD_WEEK = "WEEK";

    /** 期间类型：按月（月首起始，字典默认值） */
    private static final String PERIOD_MONTH = "MONTH";

    /** 计划状态（字典 erp_pmc_mps_plan_status）：
     * DRAFT→APPROVED（approve）→RELEASED（release）→CLOSED（close）；
     * DRAFT/APPROVED/RELEASED 可 CANCELLED（cancel），字典 5 态全部有消费方 */
    private static final String PLAN_DRAFT = "DRAFT";

    private static final String PLAN_APPROVED = "APPROVED";

    private static final String PLAN_RELEASED = "RELEASED";

    private static final String PLAN_CLOSED = "CLOSED";

    private static final String PLAN_CANCELLED = "CANCELLED";

    /** MPS 行状态（字典 erp_pmc_mps_line_status） */
    private static final String LINE_DRAFT = "DRAFT";

    private static final String LINE_APPROVED = "APPROVED";

    private static final String LINE_SCHEDULED = "SCHEDULED";

    private static final String LINE_ORDERED = "ORDERED";

    private static final String LINE_CLOSED = "CLOSED";

    /** 需求行状态（字典 erp_pmc_demand_line_status） */
    private static final String DEMAND_LINE_OPEN = "OPEN";

    private static final String DEMAND_LINE_PARTIAL = "PARTIAL";

    private static final String DEMAND_LINE_PLANNED = "PLANNED";

    /** 需求头未填优先级时的兜底值（pmc_demand.priority 默认 5，1 最高） */
    private static final int DEFAULT_PRIORITY = 5;

    @Autowired
    private PmcMpsPlanMapper planMapper;

    @Autowired
    private PmcMpsLineMapper lineMapper;

    @Autowired
    private PmcMpsDemandRelMapper relMapper;

    /** 关闭/取消校验要读排程任务的「未建单」事实（同模块只增一条只读 SQL，见 PmcScheduleTaskMapper） */
    @Autowired
    private PmcScheduleTaskMapper taskMapper;

    @Autowired
    private PmcSupplyPoolBuilder poolBuilder;

    /** 编码中心必须跨 bean 注入调用：同类内部 this 调用不过 Spring 代理，REQUIRES_NEW 取号会静默失效 */
    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<PmcMpsPlanVO> selectPlanPage(Page<PmcMpsPlan> page, PmcMpsPlan query)
    {
        PmcMpsPlan q = query == null ? new PmcMpsPlan() : query;
        LambdaQueryWrapper<PmcMpsPlan> wrapper = new LambdaQueryWrapper<PmcMpsPlan>()
                .like(StringUtils.hasText(q.getPlanNo()), PmcMpsPlan::getPlanNo, q.getPlanNo())
                .like(StringUtils.hasText(q.getPlanName()), PmcMpsPlan::getPlanName, q.getPlanName())
                .eq(StringUtils.hasText(q.getStatus()), PmcMpsPlan::getStatus, q.getStatus())
                .orderByDesc(PmcMpsPlan::getId);
        IPage<PmcMpsPlan> pageResult = planMapper.selectPage(page, wrapper);
        Page<PmcMpsPlanVO> voPage = new Page<>(pageResult.getCurrent(), pageResult.getSize(), pageResult.getTotal());
        voPage.setRecords(toVoList(pageResult.getRecords()));
        return voPage;
    }

    @Override
    public PmcMpsPlanVO selectPlanById(Long id)
    {
        return toVoList(List.of(requirePlan(id))).get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PmcMpsPlan createPlan(PmcMpsPlan plan, String operator)
    {
        if (plan == null)
        {
            throw new ServiceException("MPS 计划信息不能为空");
        }
        validatePlanName(plan.getPlanName());
        String periodType = normalizePeriodType(plan.getPeriodType());
        validateHorizon(plan.getHorizonStart(), plan.getHorizonEnd());

        PmcMpsPlan entity = new PmcMpsPlan();
        entity.setPlanNo(businessCodeService.generate(RULE_PLAN));
        entity.setPlanName(plan.getPlanName().trim());
        entity.setPeriodType(periodType);
        entity.setHorizonStart(plan.getHorizonStart());
        entity.setHorizonEnd(plan.getHorizonEnd());
        // 状态恒为 DRAFT：审核是独立动作（approve），新建即 APPROVED 会绕过净需求运算直接产生承诺供应
        entity.setStatus(PLAN_DRAFT);
        entity.setRemark(plan.getRemark());
        entity.setDelFlag("0");
        entity.setCreateBy(operator);
        entity.setUpdateBy(operator);
        planMapper.insert(entity);
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePlan(PmcMpsPlan plan, String operator)
    {
        if (plan == null || plan.getId() == null)
        {
            throw new ServiceException("MPS 计划ID不能为空");
        }
        PmcMpsPlan current = requirePlan(plan.getId());
        requireDraft(current);
        validatePlanName(plan.getPlanName());
        String periodType = normalizePeriodType(plan.getPeriodType());
        validateHorizon(plan.getHorizonStart(), plan.getHorizonEnd());
        // 计划号（发号即定）与状态（走 approve）不接受入参，改期间口径后必须重算，
        // 否则已有行的期间边界与计划头不一致，排程会按错的期间取量
        PmcMpsPlan patch = new PmcMpsPlan();
        patch.setUpdateBy(operator);
        planMapper.update(patch, new LambdaUpdateWrapper<PmcMpsPlan>()
                .eq(PmcMpsPlan::getId, current.getId())
                .set(PmcMpsPlan::getPlanName, plan.getPlanName().trim())
                .set(PmcMpsPlan::getPeriodType, periodType)
                .set(PmcMpsPlan::getHorizonStart, plan.getHorizonStart())
                .set(PmcMpsPlan::getHorizonEnd, plan.getHorizonEnd())
                .set(PmcMpsPlan::getRemark, plan.getRemark()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deletePlans(Long[] ids, String operator)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的 MPS 计划");
        }
        for (Long id : ids)
        {
            PmcMpsPlan plan = requirePlan(id);
            requireDraft(plan);
            List<Long> blocked = listLineIds(id, LINE_SCHEDULED, LINE_ORDERED);
            if (!blocked.isEmpty())
            {
                throw new ServiceException("MPS 计划【" + plan.getPlanNo() + "】已有 " + blocked.size()
                        + " 行进入排程或建单，不能删除，请先通过计划变更单处理");
            }
            // rel 无 del_flag，整批物理删；行也物理删（uk 含 del_flag，见 PmcMpsLineMapper#deleteByPlanIds）
            deleteRels(listLineIds(id));
            lineMapper.deleteByPlanIds(List.of(id), null);
            // 行与 rel 已物理清理；头表删除前再清同计划号的历史删除行，避免 uk_pmc_mps_plan_no 1062
            planMapper.purgeDeletedPlanKeys(List.of(id));
            planMapper.deleteById(id);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PmcMpsCalcResultVO calc(Long planId, String operator)
    {
        PmcMpsPlan plan = requirePlan(planId);
        validateHorizon(plan.getHorizonStart(), plan.getHorizonEnd());
        String periodType = normalizePeriodType(plan.getPeriodType());

        // —— 重算门禁：只有 DRAFT 计划、且没有进入执行态的行才允许覆盖式重算 ——
        if (!PLAN_DRAFT.equals(plan.getStatus()))
        {
            throw new ServiceException("MPS 计划【" + plan.getPlanNo() + "】已审核或已下达，不能重算；"
                    + "计划量调整请走计划变更单，否则会覆盖已承诺给排程的期间口径");
        }
        List<Long> lockedLineIds = listLineIds(planId, LINE_SCHEDULED, LINE_ORDERED);
        if (!lockedLineIds.isEmpty())
        {
            throw new ServiceException("MPS 计划【" + plan.getPlanNo() + "】已有 " + lockedLineIds.size()
                    + " 行进入排程或建单，不能重算，请先做计划变更");
        }

        // —— 旧 DRAFT 行与其 rel 先清（幂等的第一步：rel 删干净，覆盖量才不会把上一轮的计划量算进来）——
        List<Long> oldLineIds = listLineIds(planId, LINE_DRAFT);
        deleteRels(oldLineIds);
        int replaced = oldLineIds.isEmpty() ? 0 : lineMapper.deleteByPlanIds(List.of(planId), LINE_DRAFT);

        // —— a. 需求池取数（坏行跳过并计数）——
        List<PmcDemandLine> rawLines = lineMapper.selectCalcDemandLines(plan.getHorizonStart(), plan.getHorizonEnd());
        Map<Long, List<PmcDemandLine>> byMaterial = new LinkedHashMap<>();
        int skipped = 0;
        for (PmcDemandLine line : rawLines)
        {
            if (line.getMaterialId() == null || line.getRequiredDate() == null
                    || line.getDemandQty() == null || line.getDemandQty().signum() <= 0)
            {
                skipped++;
                continue;
            }
            byMaterial.computeIfAbsent(line.getMaterialId(), k -> new ArrayList<>()).add(line);
        }

        // —— b. 期间切分 ——
        List<Period> periods = splitPeriods(periodType, plan.getHorizonStart(), plan.getHorizonEnd());

        PmcMpsCalcResultVO result = new PmcMpsCalcResultVO();
        result.setPlanId(plan.getId());
        result.setPlanNo(plan.getPlanNo());
        result.setPeriodType(periodType);
        result.setHorizonStart(plan.getHorizonStart());
        result.setHorizonEnd(plan.getHorizonEnd());
        result.setPeriodCount(periods.size());
        result.setReplacedLineCount(replaced);
        result.setSkippedDemandLineCount(skipped);

        if (byMaterial.isEmpty())
        {
            result.setMaterialCount(0);
            result.setLineCount(0);
            result.setDemandLineCount(0);
            result.setPeggingCount(0);
            result.setLineStatusUpdatedCount(0);
            result.setGrossDemandQtyTotal(ZERO6);
            result.setSupplyQtyTotal(ZERO6);
            result.setNetQtyTotal(ZERO6);
            result.setPlanQtyTotal(ZERO6);
            return result;
        }

        Map<Long, PmcDemand> headerById = loadDemandHeaders(byMaterial);
        // 候选需求行的既有挂钩量（本计划的 rel 已删，剩下的都是其它计划的），用于 pegging 不超配
        List<Long> demandLineIds = byMaterial.values().stream().flatMap(List::stream)
                .map(PmcDemandLine::getId).filter(Objects::nonNull).toList();
        Map<Long, BigDecimal> coveredQty = loadCoveredQty(demandLineIds);

        // —— c. 共享供应池（excludePlanId = 本计划，保证重算不把自身计划量当供应扣掉）——
        PmcSupplyPool pool = poolBuilder.load(byMaterial.keySet(), planId);

        // —— d. 逐物料 × 逐期间（时间升序）桶净需求 ——
        Comparator<PmcDemandLine> peggingOrder = peggingComparator(headerById);
        Map<Long, PmcDemandLine> touchedOpenLines = new LinkedHashMap<>();
        int lineNo = LINE_NO_STEP;
        int generated = 0;
        int pegging = 0;
        BigDecimal grossTotal = ZERO6;
        BigDecimal supplyTotal = ZERO6;
        BigDecimal netTotal = ZERO6;
        BigDecimal planTotal = ZERO6;
        for (Map.Entry<Long, List<PmcDemandLine>> entry : orderedMaterials(byMaterial))
        {
            List<PmcDemandLine> materialLines = entry.getValue();
            materialLines.sort(peggingOrder);
            Long materialId = entry.getKey();
            for (Period period : periods)
            {
                List<PmcDemandLine> bucket = new ArrayList<>();
                BigDecimal gross = BigDecimal.ZERO;
                for (PmcDemandLine line : materialLines)
                {
                    LocalDate due = line.getRequiredDate();
                    if (!due.isBefore(period.start()) && !due.isAfter(period.end()))
                    {
                        bucket.add(line);
                        gross = gross.add(line.getDemandQty());
                    }
                }
                gross = scale6(gross);
                if (bucket.isEmpty() || gross.signum() <= 0)
                {
                    // 毛需求为 0 的期间必然净需求为 0，不生成行（否则行表被空期间灌满）
                    continue;
                }
                PmcSupplyPool.Allocation allocation = pool.allocate(materialId, gross, period.end());
                BigDecimal supply = scale6(allocation.allocatedQty());
                BigDecimal net = scale6(allocation.shortageQty());
                if (net.signum() < 0)
                {
                    net = ZERO6;
                }
                // 物料快照与 required_date 取本期间内最早需求日的那一行：
                // 快照列要求行内自洽（编码/名称/单位同源），最早交期即本期间的交付压力起点
                PmcDemandLine anchor = bucket.get(0);
                for (PmcDemandLine line : bucket)
                {
                    if (line.getRequiredDate().isBefore(anchor.getRequiredDate()))
                    {
                        anchor = line;
                    }
                }
                PmcMpsLine mpsLine = new PmcMpsLine();
                mpsLine.setPlanId(planId);
                mpsLine.setLineNo(lineNo);
                lineNo += LINE_NO_STEP;
                mpsLine.setMaterialId(materialId);
                mpsLine.setMaterialCode(anchor.getMaterialCode());
                mpsLine.setMaterialName(anchor.getMaterialName());
                mpsLine.setSpecModel(anchor.getSpecModel());
                mpsLine.setBaseUnitId(anchor.getBaseUnitId());
                mpsLine.setBaseUom(anchor.getBaseUom());
                mpsLine.setPeriodStart(period.start());
                mpsLine.setPeriodEnd(period.end());
                mpsLine.setGrossDemandQty(gross);
                mpsLine.setSupplyQty(supply);
                mpsLine.setNetQty(net);
                // plan_qty 默认 = 净需求；计划员可在行编辑里上调（如凑整批、提前铺货）
                mpsLine.setPlanQty(net);
                mpsLine.setRequiredDate(anchor.getRequiredDate());
                mpsLine.setLineStatus(LINE_DRAFT);
                mpsLine.setDelFlag("0");
                mpsLine.setCreateBy(operator);
                mpsLine.setUpdateBy(operator);
                lineMapper.insert(mpsLine);
                generated++;
                pegging += pegLine(mpsLine, bucket, coveredQty, peggingOrder, touchedOpenLines, operator);

                grossTotal = grossTotal.add(gross);
                supplyTotal = supplyTotal.add(supply);
                netTotal = netTotal.add(net);
                planTotal = planTotal.add(net);
            }
        }

        // —— e. 需求行状态回写（OPEN → PARTIAL/PLANNED，本类是 line_status 的唯一业务写入口）——
        int updated = refreshDemandLineStatus(touchedOpenLines, coveredQty, operator);

        result.setMaterialCount(byMaterial.size());
        result.setLineCount(generated);
        result.setDemandLineCount(rawLines.size() - skipped);
        result.setPeggingCount(pegging);
        result.setLineStatusUpdatedCount(updated);
        result.setGrossDemandQtyTotal(scale6(grossTotal));
        result.setSupplyQtyTotal(scale6(supplyTotal));
        result.setNetQtyTotal(scale6(netTotal));
        result.setPlanQtyTotal(scale6(planTotal));
        return result;
    }

    @Override
    public List<PmcMpsLineVO> selectLinesByPlan(Long planId)
    {
        PmcMpsPlan plan = requirePlan(planId);
        List<PmcMpsLine> lines = lineMapper.selectList(new LambdaQueryWrapper<PmcMpsLine>()
                .eq(PmcMpsLine::getPlanId, plan.getId())
                .orderByAsc(PmcMpsLine::getLineNo)
                .orderByAsc(PmcMpsLine::getPeriodStart));
        if (lines.isEmpty())
        {
            return new ArrayList<>();
        }
        List<Long> lineIds = lines.stream().map(PmcMpsLine::getId).filter(Objects::nonNull).toList();
        // 三次批量查询回填 pegging：rel → 需求行 → 需求头，固定 3 轮 IN，不随行数放大
        List<PmcMpsDemandRel> rels = new ArrayList<>();
        for (List<Long> batch : partition(lineIds))
        {
            rels.addAll(relMapper.selectList(new LambdaQueryWrapper<PmcMpsDemandRel>()
                    .in(PmcMpsDemandRel::getMpsLineId, batch)));
        }
        List<Long> demandLineIds = rels.stream().map(PmcMpsDemandRel::getDemandLineId)
                .filter(Objects::nonNull).distinct().toList();
        Map<Long, PmcDemandLine> demandLineById = new LinkedHashMap<>();
        Set<Long> demandIdSet = new LinkedHashSet<>();
        for (List<Long> batch : partition(demandLineIds))
        {
            for (PmcDemandLine dl : lineMapper.selectDemandLinesByIds(batch))
            {
                demandLineById.put(dl.getId(), dl);
                if (dl.getDemandId() != null)
                {
                    demandIdSet.add(dl.getDemandId());
                }
            }
        }
        Map<Long, PmcDemand> headerById = new LinkedHashMap<>();
        for (List<Long> batch : partition(new ArrayList<>(demandIdSet)))
        {
            for (PmcDemand d : lineMapper.selectDemandHeadersByIds(batch))
            {
                headerById.put(d.getId(), d);
            }
        }
        Comparator<PmcDemandLine> peggingOrder = peggingComparator(headerById);
        Map<Long, List<PmcMpsDemandRel>> relsByMpsLine = new LinkedHashMap<>();
        for (PmcMpsDemandRel rel : rels)
        {
            relsByMpsLine.computeIfAbsent(rel.getMpsLineId(), k -> new ArrayList<>()).add(rel);
        }
        List<PmcMpsLineVO> vos = new ArrayList<>();
        for (PmcMpsLine line : lines)
        {
            PmcMpsLineVO vo = new PmcMpsLineVO();
            copyLine(line, vo);
            List<PmcMpsDemandRel> own = relsByMpsLine.getOrDefault(line.getId(), List.of());
            List<PmcDemandLine> pegged = own.stream()
                    .map(rel -> demandLineById.get(rel.getDemandLineId()))
                    .filter(Objects::nonNull)
                    .sorted(peggingOrder)
                    .toList();
            vo.setDemandLineCount(pegged.size());
            Set<String> demandNos = new LinkedHashSet<>();
            for (PmcDemandLine dl : pegged)
            {
                PmcDemand head = dl.getDemandId() == null ? null : headerById.get(dl.getDemandId());
                if (head != null && StringUtils.hasText(head.getDemandNo()))
                {
                    demandNos.add(head.getDemandNo());
                }
            }
            vo.setDemandNos(new ArrayList<>(demandNos));
            vos.add(vo);
        }
        return vos;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateLine(PmcMpsLine line, String operator)
    {
        if (line == null || line.getId() == null)
        {
            throw new ServiceException("MPS 明细行ID不能为空");
        }
        PmcMpsLine current = lineMapper.selectById(line.getId());
        if (current == null)
        {
            throw new ServiceException("MPS 明细行不存在或已删除");
        }
        if (!LINE_DRAFT.equals(current.getLineStatus()))
        {
            throw new ServiceException("MPS 行号 " + current.getLineNo() + " 状态为 " + current.getLineStatus()
                    + "，只有草稿行可改；已审核行请走计划变更单");
        }
        if (line.getPlanQty() == null && line.getRemark() == null)
        {
            throw new ServiceException("计划数量与备注至少填一项");
        }
        LambdaUpdateWrapper<PmcMpsLine> wrapper = new LambdaUpdateWrapper<PmcMpsLine>()
                .eq(PmcMpsLine::getId, current.getId());
        if (line.getPlanQty() != null)
        {
            if (line.getPlanQty().signum() < 0)
            {
                throw new ServiceException("计划生产数量不能为负数");
            }
            wrapper.set(PmcMpsLine::getPlanQty, scale6(line.getPlanQty()));
        }
        if (line.getRemark() != null)
        {
            wrapper.set(PmcMpsLine::getRemark, line.getRemark());
        }
        PmcMpsLine patch = new PmcMpsLine();
        patch.setUpdateBy(operator);
        lineMapper.update(patch, wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long planId, String operator)
    {
        PmcMpsPlan plan = requirePlan(planId);
        if (!PLAN_DRAFT.equals(plan.getStatus()))
        {
            throw new ServiceException("MPS 计划【" + plan.getPlanNo() + "】当前状态为 " + plan.getStatus()
                    + "，只有草稿计划可审核");
        }
        Long lineCount = lineMapper.selectCount(new LambdaQueryWrapper<PmcMpsLine>()
                .eq(PmcMpsLine::getPlanId, planId));
        if (lineCount == null || lineCount == 0L)
        {
            throw new ServiceException("MPS 计划【" + plan.getPlanNo() + "】尚无明细行，请先执行净需求运算");
        }
        Long positive = lineMapper.selectCount(new LambdaQueryWrapper<PmcMpsLine>()
                .eq(PmcMpsLine::getPlanId, planId)
                .gt(PmcMpsLine::getPlanQty, BigDecimal.ZERO));
        if (positive == null || positive == 0L)
        {
            throw new ServiceException("MPS 计划【" + plan.getPlanNo() + "】所有行的计划数量均为 0"
                    + "（供应已覆盖全部需求），无生产任务可承诺，不需要审核");
        }
        // 头与行状态同步推进：下游排程按行状态过滤，只改头会留下「已审核计划 + 草稿行」的半态
        LocalDateTime now = LocalDateTime.now();
        PmcMpsPlan patch = new PmcMpsPlan();
        patch.setUpdateBy(operator);
        planMapper.update(patch, new LambdaUpdateWrapper<PmcMpsPlan>()
                .eq(PmcMpsPlan::getId, planId)
                .eq(PmcMpsPlan::getStatus, PLAN_DRAFT)
                .set(PmcMpsPlan::getStatus, PLAN_APPROVED)
                .set(PmcMpsPlan::getApprovedBy, operator)
                .set(PmcMpsPlan::getApprovedTime, now));
        PmcMpsLine linePatch = new PmcMpsLine();
        linePatch.setUpdateBy(operator);
        lineMapper.update(linePatch, new LambdaUpdateWrapper<PmcMpsLine>()
                .eq(PmcMpsLine::getPlanId, planId)
                .eq(PmcMpsLine::getLineStatus, LINE_DRAFT)
                .set(PmcMpsLine::getLineStatus, LINE_APPROVED));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void release(Long planId, String operator)
    {
        PmcMpsPlan plan = requirePlan(planId);
        if (!PLAN_APPROVED.equals(plan.getStatus()))
        {
            throw new ServiceException("MPS 计划【" + plan.getPlanNo() + "】当前状态为 " + plan.getStatus()
                    + "，只有已审核计划可下达（草稿先审核，已下达/已关闭/已取消计划不可重复下达）");
        }
        Long positive = lineMapper.selectCount(new LambdaQueryWrapper<PmcMpsLine>()
                .eq(PmcMpsLine::getPlanId, planId)
                .gt(PmcMpsLine::getPlanQty, BigDecimal.ZERO));
        if (positive == null || positive == 0L)
        {
            throw new ServiceException("MPS 计划【" + plan.getPlanNo() + "】所有行计划数量均为 0，无执行义务，不需要下达");
        }
        // 行状态不动：排程切片按行 APPROVED 取数（见 PmcScheduleSourceMapper#selectApprovedMpsLines），
        // 下达只是计划头进入执行期的确认动作，改行状态会把已审核计划从排程输入里抹掉
        LocalDateTime now = LocalDateTime.now();
        PmcMpsPlan patch = new PmcMpsPlan();
        patch.setUpdateBy(operator);
        planMapper.update(patch, new LambdaUpdateWrapper<PmcMpsPlan>()
                .eq(PmcMpsPlan::getId, planId)
                .eq(PmcMpsPlan::getStatus, PLAN_APPROVED)
                .set(PmcMpsPlan::getStatus, PLAN_RELEASED)
                .set(PmcMpsPlan::getReleasedBy, operator)
                .set(PmcMpsPlan::getReleasedTime, now));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long planId, String operator)
    {
        PmcMpsPlan plan = requirePlan(planId);
        if (!PLAN_RELEASED.equals(plan.getStatus()))
        {
            throw new ServiceException("MPS 计划【" + plan.getPlanNo() + "】当前状态为 " + plan.getStatus()
                    + "，只有已下达计划可关闭（未下达即终止请走取消）");
        }
        // —— 关闭前校验「未建单行 / 排程任务」：计划层关闭即执行期结束，
        //    还欠着排产义务（已审核未排、已排未建单的行，或挂在行上的未建单任务）不允许关门，
        //    否则需求覆盖量与在途工单失去计划侧的追溯锚点 ——
        List<PmcMpsLine> lines = lineMapper.selectList(new LambdaQueryWrapper<PmcMpsLine>()
                .eq(PmcMpsLine::getPlanId, planId));
        List<String> pendingNos = new ArrayList<>();
        for (PmcMpsLine line : lines)
        {
            boolean unhandled = (LINE_APPROVED.equals(line.getLineStatus()) && scale6(line.getPlanQty()).signum() > 0)
                    || LINE_SCHEDULED.equals(line.getLineStatus());
            if (unhandled)
            {
                pendingNos.add(String.valueOf(line.getLineNo()));
            }
        }
        if (!pendingNos.isEmpty())
        {
            throw new ServiceException("MPS 计划【" + plan.getPlanNo() + "】仍有 " + pendingNos.size()
                    + " 行未建单（行号 " + String.join(",", pendingNos) + "），请完成排程建单或走计划变更后再关闭");
        }
        List<Long> lineIds = lines.stream().map(PmcMpsLine::getId).filter(Objects::nonNull).toList();
        long unordered = countUnorderedTasks(lineIds);
        if (unordered > 0)
        {
            throw new ServiceException("MPS 计划【" + plan.getPlanNo() + "】仍有 " + unordered
                    + " 个未建单的排程任务，请先建单或取消任务后再关闭");
        }
        LocalDateTime now = LocalDateTime.now();
        // 零量残留行（供应已覆盖、planQty=0 的 APPROVED 行）永远等不到建单，随关闭一并置 CLOSED 终结；
        // ORDERED 行保留原状态，工单侧事实由 production_order_id 追溯
        PmcMpsLine linePatch = new PmcMpsLine();
        linePatch.setUpdateBy(operator);
        lineMapper.update(linePatch, new LambdaUpdateWrapper<PmcMpsLine>()
                .eq(PmcMpsLine::getPlanId, planId)
                .eq(PmcMpsLine::getLineStatus, LINE_APPROVED)
                .and(w -> w.isNull(PmcMpsLine::getPlanQty).or().le(PmcMpsLine::getPlanQty, BigDecimal.ZERO))
                .set(PmcMpsLine::getLineStatus, LINE_CLOSED));
        PmcMpsPlan patch = new PmcMpsPlan();
        patch.setUpdateBy(operator);
        planMapper.update(patch, new LambdaUpdateWrapper<PmcMpsPlan>()
                .eq(PmcMpsPlan::getId, planId)
                .eq(PmcMpsPlan::getStatus, PLAN_RELEASED)
                .set(PmcMpsPlan::getStatus, PLAN_CLOSED)
                .set(PmcMpsPlan::getClosedBy, operator)
                .set(PmcMpsPlan::getClosedTime, now));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long planId, String reason, String operator)
    {
        PmcMpsPlan plan = requirePlan(planId);
        if (PLAN_CANCELLED.equals(plan.getStatus()))
        {
            throw new ServiceException("MPS 计划【" + plan.getPlanNo() + "】已是取消状态");
        }
        if (PLAN_CLOSED.equals(plan.getStatus()))
        {
            throw new ServiceException("MPS 计划【" + plan.getPlanNo() + "】已关闭，不能再取消");
        }
        // 与删除同守卫：已进排程/建单的行带着下游承诺，取消会制造无主任务/工单，必须先行处理
        List<Long> blocked = listLineIds(planId, LINE_SCHEDULED, LINE_ORDERED);
        if (!blocked.isEmpty())
        {
            throw new ServiceException("MPS 计划【" + plan.getPlanNo() + "】已有 " + blocked.size()
                    + " 行进入排程或建单，不能取消，请先通过计划变更单处理");
        }
        String cancelReason = normalizeCancelReason(reason);
        List<Long> lineIds = listLineIds(planId);
        // —— pegging 释放：先把本计划行的挂钩关系采集下来再物理删除，
        //    受影响需求行按「删除后的剩余挂钩量」回落 PLANNED/PARTIAL → PARTIAL/OPEN ——
        List<PmcMpsDemandRel> rels = new ArrayList<>();
        for (List<Long> batch : partition(lineIds))
        {
            rels.addAll(relMapper.selectList(new LambdaQueryWrapper<PmcMpsDemandRel>()
                    .in(PmcMpsDemandRel::getMpsLineId, batch)));
        }
        deleteRels(lineIds);
        releaseDemandLines(rels, operator);
        PmcMpsLine linePatch = new PmcMpsLine();
        linePatch.setUpdateBy(operator);
        lineMapper.update(linePatch, new LambdaUpdateWrapper<PmcMpsLine>()
                .eq(PmcMpsLine::getPlanId, planId)
                .in(PmcMpsLine::getLineStatus, List.of(LINE_DRAFT, LINE_APPROVED))
                .set(PmcMpsLine::getLineStatus, LINE_CLOSED));
        LocalDateTime now = LocalDateTime.now();
        PmcMpsPlan patch = new PmcMpsPlan();
        patch.setUpdateBy(operator);
        planMapper.update(patch, new LambdaUpdateWrapper<PmcMpsPlan>()
                .eq(PmcMpsPlan::getId, planId)
                .in(PmcMpsPlan::getStatus, List.of(PLAN_DRAFT, PLAN_APPROVED, PLAN_RELEASED))
                .set(PmcMpsPlan::getStatus, PLAN_CANCELLED)
                .set(PmcMpsPlan::getCancelledBy, operator)
                .set(PmcMpsPlan::getCancelledTime, now)
                .set(PmcMpsPlan::getCancelReason, cancelReason));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PmcMpsPlan split(Long planId, SplitRequest request, String operator)
    {
        PmcMpsPlan source = requirePlan(planId);
        requireDraft(source);
        if (request == null || request.getLineIds() == null || request.getLineIds().isEmpty())
        {
            throw new ServiceException("请选择要拆分的 MPS 明细行");
        }
        List<Long> lineIds = request.getLineIds().stream().filter(Objects::nonNull).distinct().toList();
        if (lineIds.isEmpty())
        {
            throw new ServiceException("请选择要拆分的 MPS 明细行");
        }
        List<PmcMpsLine> moving = new ArrayList<>();
        for (List<Long> batch : partition(lineIds))
        {
            moving.addAll(lineMapper.selectList(new LambdaQueryWrapper<PmcMpsLine>()
                    .in(PmcMpsLine::getId, batch)));
        }
        if (moving.size() != lineIds.size())
        {
            throw new ServiceException("部分 MPS 行不存在或已删除，请刷新后重试");
        }
        for (PmcMpsLine line : moving)
        {
            if (!planId.equals(line.getPlanId()))
            {
                throw new ServiceException("MPS 行号 " + line.getLineNo() + " 不属于计划【"
                        + source.getPlanNo() + "】，不能拆分");
            }
            if (!LINE_DRAFT.equals(line.getLineStatus()))
            {
                throw new ServiceException("MPS 行号 " + line.getLineNo() + " 状态为 " + line.getLineStatus()
                        + "，只有草稿行可拆分；已审核行请走计划变更单");
            }
        }
        String planName = StringUtils.hasText(request.getPlanName())
                ? request.getPlanName().trim()
                : source.getPlanName() + "-拆分";
        validatePlanName(planName);

        // 新计划期间口径一律沿用源计划：换期间边界等于重新运算，就不是「行迁移」而是「重做计划」了
        PmcMpsPlan created = new PmcMpsPlan();
        created.setPlanNo(businessCodeService.generate(RULE_PLAN));
        created.setPlanName(planName);
        created.setPeriodType(source.getPeriodType());
        created.setHorizonStart(source.getHorizonStart());
        created.setHorizonEnd(source.getHorizonEnd());
        created.setStatus(PLAN_DRAFT);
        created.setRemark(StringUtils.hasText(request.getRemark())
                ? request.getRemark()
                : "由 " + source.getPlanNo() + " 拆分而来");
        created.setDelFlag("0");
        created.setCreateBy(operator);
        created.setUpdateBy(operator);
        planMapper.insert(created);

        // 行号在新计划内按「期间起点 → 原行号」重排（10 步进），pegging 关系按行ID挂，无需迁移
        moving.sort(Comparator.comparing(PmcMpsLine::getPeriodStart)
                .thenComparing(l -> l.getLineNo() == null ? 0 : l.getLineNo())
                .thenComparing(PmcMpsLine::getId));
        int lineNo = LINE_NO_STEP;
        for (PmcMpsLine line : moving)
        {
            PmcMpsLine patch = new PmcMpsLine();
            patch.setUpdateBy(operator);
            int updated = lineMapper.update(patch, new LambdaUpdateWrapper<PmcMpsLine>()
                    .eq(PmcMpsLine::getId, line.getId())
                    .eq(PmcMpsLine::getPlanId, planId)
                    .eq(PmcMpsLine::getLineStatus, LINE_DRAFT)
                    .set(PmcMpsLine::getPlanId, created.getId())
                    .set(PmcMpsLine::getLineNo, lineNo));
            if (updated == 0)
            {
                throw new ServiceException("MPS 行并发变更，拆分已回滚，请重试");
            }
            lineNo += LINE_NO_STEP;
        }
        return created;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void merge(Long targetPlanId, MergeRequest request, String operator)
    {
        PmcMpsPlan target = requirePlan(targetPlanId);
        requireDraft(target);
        if (request == null || request.getSourcePlanIds() == null || request.getSourcePlanIds().isEmpty())
        {
            throw new ServiceException("请选择要合并的来源 MPS 计划");
        }
        List<Long> sourceIds = request.getSourcePlanIds().stream()
                .filter(Objects::nonNull)
                .filter(id -> !id.equals(targetPlanId))
                .distinct()
                .toList();
        if (sourceIds.isEmpty())
        {
            throw new ServiceException("来源计划不能为空且不能与目标计划相同");
        }
        List<PmcMpsPlan> sources = new ArrayList<>();
        for (Long id : sourceIds)
        {
            PmcMpsPlan source = requirePlan(id);
            requireDraft(source);
            // 期间边界不同口径（WEEK vs MONTH、展望期错位）合并在语义上是错的，保守拒绝
            if (!Objects.equals(normalizePeriodType(source.getPeriodType()), normalizePeriodType(target.getPeriodType()))
                    || !Objects.equals(source.getHorizonStart(), target.getHorizonStart())
                    || !Objects.equals(source.getHorizonEnd(), target.getHorizonEnd()))
            {
                throw new ServiceException("来源计划【" + source.getPlanNo()
                        + "】的期间类型/展望期与目标计划不一致，不能合并（请先用修改计划对齐口径）");
            }
            sources.add(source);
        }
        List<PmcMpsLine> targetLines = lineMapper.selectList(new LambdaQueryWrapper<PmcMpsLine>()
                .eq(PmcMpsLine::getPlanId, targetPlanId));
        Set<String> occupiedKeys = new LinkedHashSet<>();
        int maxNo = 0;
        for (PmcMpsLine line : targetLines)
        {
            occupiedKeys.add(periodKey(line));
            maxNo = Math.max(maxNo, line.getLineNo() == null ? 0 : line.getLineNo());
        }
        List<PmcMpsLine> moving = new ArrayList<>();
        for (List<Long> batch : partition(sourceIds))
        {
            moving.addAll(lineMapper.selectList(new LambdaQueryWrapper<PmcMpsLine>()
                    .in(PmcMpsLine::getPlanId, batch)));
        }
        if (moving.isEmpty())
        {
            throw new ServiceException("来源计划均无明细行，请先运算或直接在目标计划上运算");
        }
        for (PmcMpsLine line : moving)
        {
            if (!LINE_DRAFT.equals(line.getLineStatus()))
            {
                throw new ServiceException("来源计划存在状态为 " + line.getLineStatus() + " 的行（行号 "
                        + line.getLineNo() + "），只有草稿行可合并");
            }
            if (!occupiedKeys.add(periodKey(line)))
            {
                throw new ServiceException("目标计划已存在同物料同期间的行（物料 " + line.getMaterialCode()
                        + "，期间 " + line.getPeriodStart() + "），同行合并口径待定，请先手工调整后再合并");
            }
        }
        // 行号续排：按「来源计划 → 期间起点 → 原行号」稳定排序后从目标计划最大行号续 10 步进
        moving.sort(Comparator.comparing(PmcMpsLine::getPlanId)
                .thenComparing(PmcMpsLine::getPeriodStart)
                .thenComparing(l -> l.getLineNo() == null ? 0 : l.getLineNo())
                .thenComparing(PmcMpsLine::getId));
        int lineNo = maxNo + LINE_NO_STEP;
        for (PmcMpsLine line : moving)
        {
            PmcMpsLine patch = new PmcMpsLine();
            patch.setUpdateBy(operator);
            int updated = lineMapper.update(patch, new LambdaUpdateWrapper<PmcMpsLine>()
                    .eq(PmcMpsLine::getId, line.getId())
                    .eq(PmcMpsLine::getPlanId, line.getPlanId())
                    .eq(PmcMpsLine::getLineStatus, LINE_DRAFT)
                    .set(PmcMpsLine::getPlanId, targetPlanId)
                    .set(PmcMpsLine::getLineNo, lineNo));
            if (updated == 0)
            {
                throw new ServiceException("MPS 行并发变更，合并已回滚，请重试");
            }
            lineNo += LINE_NO_STEP;
        }
        // 来源计划已被迁空，按删除计划的同口径清键后逻辑删（plan_no 全局唯一，防重建撞 uk）
        for (PmcMpsPlan source : sources)
        {
            planMapper.purgeDeletedPlanKeys(List.of(source.getId()));
            planMapper.deleteById(source.getId());
        }
    }

    // ---------------------------------------------------------------- 运算内部

    /** 一个计划期间（闭区间） */
    private record Period(LocalDate start, LocalDate end)
    {
    }

    /**
     * 期间切分。
     * <p>
     * 边界口径：
     * <ul>
     * <li>WEEK 以周一为界：首期起点回退到 horizon_start 所在周的周一，
     * 否则「周三开始的展望期」会把一个自然周劈成两半，同一批需求在两期被重复计入毛需求；</li>
     * <li>MONTH 以月首为界，同理回退到 1 号；</li>
     * <li>首期起点与末期终点裁剪到展望期内（不回退到边界之外），
     * 保证不会把展望期外的需求算进计划；</li>
     * <li>步进一律用 plusDays(7) / plusMonths(1)，跨年、跨闰月由 LocalDate 处理，
     * 不做「周序号/月序号」算术，避免 12 月→1 月这类边界特判。</li>
     * </ul>
     * 期间数上限由展望期长度决定（按周一年 53 期），无终止风险。
     */
    private List<Period> splitPeriods(String periodType, LocalDate horizonStart, LocalDate horizonEnd)
    {
        boolean weekly = PERIOD_WEEK.equals(periodType);
        List<Period> periods = new ArrayList<>();
        LocalDate cursor = weekly ? startOfWeek(horizonStart) : horizonStart.withDayOfMonth(1);
        while (!cursor.isAfter(horizonEnd))
        {
            LocalDate naturalEnd = weekly ? cursor.plusDays(6) : cursor.plusMonths(1).minusDays(1);
            LocalDate start = cursor.isBefore(horizonStart) ? horizonStart : cursor;
            LocalDate end = naturalEnd.isAfter(horizonEnd) ? horizonEnd : naturalEnd;
            periods.add(new Period(start, end));
            cursor = weekly ? cursor.plusDays(7) : cursor.plusMonths(1);
        }
        return periods;
    }

    /** 所在周的周一（ISO 周口径，与 WEEK 期间边界一致） */
    private static LocalDate startOfWeek(LocalDate date)
    {
        return date.minusDays(date.getDayOfWeek().getValue() - 1L);
    }

    /**
     * 物料运算顺序：按物料编码（快照列）升序，编码为空回落物料ID。
     * 只影响行号的可读性，不影响数量口径——期间扣减的先后是在同一物料内部按时间发生的。
     */
    private List<Map.Entry<Long, List<PmcDemandLine>>> orderedMaterials(Map<Long, List<PmcDemandLine>> byMaterial)
    {
        List<Map.Entry<Long, List<PmcDemandLine>>> entries = new ArrayList<>(byMaterial.entrySet());
        entries.sort(Comparator.comparing((Map.Entry<Long, List<PmcDemandLine>> e) -> materialKey(e.getKey(), e.getValue())));
        return entries;
    }

    private static String materialKey(Long materialId, List<PmcDemandLine> lines)
    {
        for (PmcDemandLine line : lines)
        {
            if (StringUtils.hasText(line.getMaterialCode()))
            {
                return line.getMaterialCode();
            }
        }
        return String.format("ZZZ%019d", materialId == null ? 0L : materialId);
    }

    /**
     * pegging 排序：需求优先级升序 → 需求日期升序 → 需求单号 → 行号。
     * 优先级是需求头属性（1 最高，未填按默认 5），供应紧张时先保高优先级订单，
     * 这是计划量分配与齐套模拟一致的前提。
     */
    private Comparator<PmcDemandLine> peggingComparator(Map<Long, PmcDemand> headerById)
    {
        return (a, b) -> compareForPegging(a, b, headerById);
    }

    private int compareForPegging(PmcDemandLine a, PmcDemandLine b, Map<Long, PmcDemand> headerById)
    {
        int byPriority = Integer.compare(priorityOf(headerById, a), priorityOf(headerById, b));
        if (byPriority != 0)
        {
            return byPriority;
        }
        int byDate = a.getRequiredDate().compareTo(b.getRequiredDate());
        if (byDate != 0)
        {
            return byDate;
        }
        int byDemandNo = demandNoOf(headerById, a).compareTo(demandNoOf(headerById, b));
        if (byDemandNo != 0)
        {
            return byDemandNo;
        }
        int byLineNo = Integer.compare(a.getLineNo() == null ? 0 : a.getLineNo(), b.getLineNo() == null ? 0 : b.getLineNo());
        if (byLineNo != 0)
        {
            return byLineNo;
        }
        return Long.compare(a.getId() == null ? 0L : a.getId(), b.getId() == null ? 0L : b.getId());
    }

    private int priorityOf(Map<Long, PmcDemand> headerById, PmcDemandLine line)
    {
        PmcDemand head = line.getDemandId() == null ? null : headerById.get(line.getDemandId());
        Integer priority = head == null ? null : head.getPriority();
        return priority == null ? DEFAULT_PRIORITY : priority;
    }

    private String demandNoOf(Map<Long, PmcDemand> headerById, PmcDemandLine line)
    {
        PmcDemand head = line.getDemandId() == null ? null : headerById.get(line.getDemandId());
        String no = head == null ? null : head.getDemandNo();
        return no == null ? String.valueOf(line.getId()) : no;
    }

    /**
     * 把一条 MPS 行的计划量按 pegging 顺序分配给本期间的需求行，写 pmc_mps_demand_rel。
     * <p>
     * 只对「本期间的毛需求行」挂钩：净需求是按期间桶算出来的，挂钩范围与运算范围必须一致，
     * 否则会出现「上一期的缺口由下一期的计划量填补」这种跨期错觉，交付跟踪就会误判。
     * 每条需求行的可分配上限是「需求量 − 已挂钩量」（含其它计划已占量），因此不会超配，
     * coveredQty 边分配边累加，供随后的状态判定使用。
     * </p>
     *
     * @return 本次写入的关系行数
     */
    private int pegLine(PmcMpsLine mpsLine, List<PmcDemandLine> bucket, Map<Long, BigDecimal> coveredQty,
            Comparator<PmcDemandLine> peggingOrder, Map<Long, PmcDemandLine> touchedOpenLines, String operator)
    {
        BigDecimal left = scale6(mpsLine.getPlanQty());
        if (left.signum() <= 0)
        {
            return 0;
        }
        List<PmcDemandLine> ordered = new ArrayList<>(bucket);
        ordered.sort(peggingOrder);
        int count = 0;
        for (PmcDemandLine demandLine : ordered)
        {
            if (left.signum() <= 0)
            {
                break;
            }
            BigDecimal already = scale6(coveredQty.get(demandLine.getId()));
            BigDecimal capacity = scale6(demandLine.getDemandQty()).subtract(already);
            if (capacity.signum() <= 0)
            {
                continue;
            }
            BigDecimal take = capacity.min(left);
            PmcMpsDemandRel rel = new PmcMpsDemandRel();
            rel.setMpsLineId(mpsLine.getId());
            rel.setDemandLineId(demandLine.getId());
            rel.setAllocatedQty(scale6(take));
            // 关系表无 del_flag、实体不继承 BaseEntity，审计列没有填充方，必须手写
            rel.setCreateBy(operator);
            rel.setCreateTime(LocalDateTime.now());
            rel.setUpdateBy(operator);
            rel.setUpdateTime(LocalDateTime.now());
            relMapper.insert(rel);
            coveredQty.put(demandLine.getId(), already.add(take));
            if (DEMAND_LINE_OPEN.equals(demandLine.getLineStatus()))
            {
                touchedOpenLines.put(demandLine.getId(), demandLine);
            }
            left = left.subtract(take);
            count++;
        }
        return count;
    }

    /**
     * 需求行状态回写：挂钩量合计 ≥ 需求量 → PLANNED，0 &lt; 合计 &lt; 需求量 → PARTIAL。
     * 只处理本轮新挂钩且当前仍是 OPEN 的行，按目标状态分组批量更新（每批 500）。
     *
     * @return 实际更新的行数
     */
    private int refreshDemandLineStatus(Map<Long, PmcDemandLine> touchedOpenLines, Map<Long, BigDecimal> coveredQty,
            String operator)
    {
        if (touchedOpenLines.isEmpty())
        {
            return 0;
        }
        List<Long> plannedIds = new ArrayList<>();
        List<Long> partialIds = new ArrayList<>();
        for (PmcDemandLine line : touchedOpenLines.values())
        {
            BigDecimal covered = scale6(coveredQty.get(line.getId()));
            if (covered.compareTo(scale6(line.getDemandQty())) >= 0)
            {
                plannedIds.add(line.getId());
            }
            else
            {
                partialIds.add(line.getId());
            }
        }
        int updated = 0;
        updated += updateDemandLineStatus(plannedIds, DEMAND_LINE_PLANNED, operator);
        updated += updateDemandLineStatus(partialIds, DEMAND_LINE_PARTIAL, operator);
        return updated;
    }

    private int updateDemandLineStatus(List<Long> lineIds, String targetStatus, String operator)
    {
        int updated = 0;
        for (List<Long> batch : partition(lineIds))
        {
            updated += relMapper.updateDemandLineStatus(batch, targetStatus, operator);
        }
        return updated;
    }

    private Map<Long, PmcDemand> loadDemandHeaders(Map<Long, List<PmcDemandLine>> byMaterial)
    {
        List<Long> demandIds = byMaterial.values().stream().flatMap(List::stream)
                .map(PmcDemandLine::getDemandId).filter(Objects::nonNull).distinct().toList();
        Map<Long, PmcDemand> byId = new LinkedHashMap<>();
        for (List<Long> batch : partition(demandIds))
        {
            for (PmcDemand head : lineMapper.selectDemandHeadersByIds(batch))
            {
                byId.put(head.getId(), head);
            }
        }
        return byId;
    }

    private Map<Long, BigDecimal> loadCoveredQty(List<Long> demandLineIds)
    {
        Map<Long, BigDecimal> covered = new LinkedHashMap<>();
        for (List<Long> batch : partition(demandLineIds))
        {
            for (PmcMpsDemandRel sum : relMapper.sumAllocatedQtyByDemandLineIds(batch))
            {
                covered.put(sum.getDemandLineId(), scale6(sum.getAllocatedQty()));
            }
        }
        return covered;
    }

    // ---------------------------------------------------------------- 通用辅助

    private PmcMpsPlan requirePlan(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("MPS 计划ID不能为空");
        }
        PmcMpsPlan plan = planMapper.selectById(id);
        if (plan == null)
        {
            throw new ServiceException("MPS 计划不存在或已删除");
        }
        return plan;
    }

    private void requireDraft(PmcMpsPlan plan)
    {
        if (!PLAN_DRAFT.equals(plan.getStatus()))
        {
            throw new ServiceException("MPS 计划【" + plan.getPlanNo() + "】状态为 " + plan.getStatus()
                    + "，只有草稿计划允许此操作");
        }
    }

    private void validatePlanName(String planName)
    {
        if (!StringUtils.hasText(planName))
        {
            throw new ServiceException("计划名称不能为空");
        }
        if (planName.trim().length() > PLAN_NAME_LIMIT)
        {
            throw new ServiceException("计划名称不能超过 " + PLAN_NAME_LIMIT + " 个字符");
        }
    }

    /** 期间类型：入参为空取字典默认 MONTH；非法值直接拒绝，避免切出错误的期间边界 */
    private String normalizePeriodType(String periodType)
    {
        String value = StringUtils.hasText(periodType) ? periodType.trim().toUpperCase() : PERIOD_MONTH;
        if (!PERIOD_WEEK.equals(value) && !PERIOD_MONTH.equals(value))
        {
            throw new ServiceException("计划期间类型只能是 WEEK 或 MONTH");
        }
        return value;
    }

    private void validateHorizon(LocalDate start, LocalDate end)
    {
        if (start == null || end == null)
        {
            throw new ServiceException("展望期开始与结束日期不能为空");
        }
        if (end.isBefore(start))
        {
            throw new ServiceException("展望期结束日期不能早于开始日期");
        }
    }

    /** 取本计划指定状态的行ID；statuses 为空表示不限状态 */
    private List<Long> listLineIds(Long planId, String... statuses)
    {
        LambdaQueryWrapper<PmcMpsLine> wrapper = new LambdaQueryWrapper<PmcMpsLine>()
                .select(PmcMpsLine::getId)
                .eq(PmcMpsLine::getPlanId, planId);
        if (statuses != null && statuses.length > 0)
        {
            wrapper.in(PmcMpsLine::getLineStatus, List.of(statuses));
        }
        return lineMapper.selectList(wrapper).stream().map(PmcMpsLine::getId).filter(Objects::nonNull).toList();
    }

    /** 挂在这些 MPS 行上、未建单且未取消的排程任务数（每批 500，行ID为空直接 0） */
    private long countUnorderedTasks(List<Long> mpsLineIds)
    {
        long total = 0;
        for (List<Long> batch : partition(mpsLineIds))
        {
            total += taskMapper.countUnorderedTasksByMpsLineIds(batch);
        }
        return total;
    }

    /**
     * 取消时的 pegging 释放回写：rel 已物理删除，按「剩余挂钩量 vs 需求量」把受影响需求行
     * 从 PLANNED/PARTIAL 回落（0 → OPEN，不足 → PARTIAL，仍足 → PLANNED 不变但一并校准）。
     * 只碰非 CLOSED 需求行（SQL 守卫），与需求切片的人工关闭互不越权。
     */
    private void releaseDemandLines(List<PmcMpsDemandRel> rels, String operator)
    {
        if (rels.isEmpty())
        {
            return;
        }
        List<Long> demandLineIds = rels.stream().map(PmcMpsDemandRel::getDemandLineId)
                .filter(Objects::nonNull).distinct().toList();
        Map<Long, BigDecimal> remaining = loadCoveredQty(demandLineIds);
        List<Long> openIds = new ArrayList<>();
        List<Long> partialIds = new ArrayList<>();
        List<Long> plannedIds = new ArrayList<>();
        for (List<Long> batch : partition(demandLineIds))
        {
            for (PmcDemandLine line : lineMapper.selectDemandLinesByIds(batch))
            {
                if (!DEMAND_LINE_PARTIAL.equals(line.getLineStatus())
                        && !DEMAND_LINE_PLANNED.equals(line.getLineStatus()))
                {
                    // OPEN（本轮未覆盖到位）/ PLANNING / CLOSED 等状态不由本回落逻辑触碰
                    continue;
                }
                BigDecimal covered = scale6(remaining.get(line.getId()));
                if (covered.signum() <= 0)
                {
                    openIds.add(line.getId());
                }
                else if (line.getDemandQty() != null && covered.compareTo(scale6(line.getDemandQty())) < 0)
                {
                    partialIds.add(line.getId());
                }
                else
                {
                    plannedIds.add(line.getId());
                }
            }
        }
        for (List<Long> batch : partition(openIds))
        {
            relMapper.resetDemandLineStatus(batch, DEMAND_LINE_OPEN, operator);
        }
        for (List<Long> batch : partition(partialIds))
        {
            relMapper.resetDemandLineStatus(batch, DEMAND_LINE_PARTIAL, operator);
        }
        for (List<Long> batch : partition(plannedIds))
        {
            relMapper.resetDemandLineStatus(batch, DEMAND_LINE_PLANNED, operator);
        }
    }

    /** 取消原因：允许为空；超长直接拒绝而不是截断，避免静默丢审计信息 */
    private static String normalizeCancelReason(String reason)
    {
        if (!StringUtils.hasText(reason))
        {
            return null;
        }
        String trimmed = reason.trim();
        if (trimmed.length() > CANCEL_REASON_LIMIT)
        {
            throw new ServiceException("取消原因不能超过 " + CANCEL_REASON_LIMIT + " 个字符");
        }
        return trimmed;
    }

    /** 行唯一性判定键（与 uk_pmc_mps_line 的「计划 + 物料 + 期间」口径一致），拆分/合并冲突检测用 */
    private static String periodKey(PmcMpsLine line)
    {
        return line.getMaterialId() + "|" + line.getPeriodStart() + "|" + line.getPeriodEnd();
    }

    /**
     * 按 MPS 行ID整批物理删除 pegging 关系（每批 500）。
     * rel 表无 del_flag：关系随所属行作废，重算/删计划都必须物理清干净，
     * 否则残留关系会让需求行的「已排产量 = SUM(allocated_qty)」虚高。
     */
    private void deleteRels(List<Long> mpsLineIds)
    {
        for (List<Long> batch : partition(mpsLineIds))
        {
            relMapper.delete(new LambdaQueryWrapper<PmcMpsDemandRel>()
                    .in(PmcMpsDemandRel::getMpsLineId, batch));
        }
    }

    private List<PmcMpsPlanVO> toVoList(List<PmcMpsPlan> plans)
    {
        List<PmcMpsPlanVO> vos = new ArrayList<>();
        if (plans == null || plans.isEmpty())
        {
            return vos;
        }
        List<Long> planIds = plans.stream().map(PmcMpsPlan::getId).filter(Objects::nonNull).distinct().toList();
        Map<Long, PmcMpsPlanVO> statsById = new LinkedHashMap<>();
        for (List<Long> batch : partition(planIds))
        {
            for (PmcMpsPlanVO stat : lineMapper.selectPlanStats(batch))
            {
                statsById.put(stat.getId(), stat);
            }
        }
        for (PmcMpsPlan plan : plans)
        {
            PmcMpsPlanVO vo = new PmcMpsPlanVO();
            vo.setId(plan.getId());
            vo.setPlanNo(plan.getPlanNo());
            vo.setPlanName(plan.getPlanName());
            vo.setPeriodType(plan.getPeriodType());
            vo.setHorizonStart(plan.getHorizonStart());
            vo.setHorizonEnd(plan.getHorizonEnd());
            vo.setStatus(plan.getStatus());
            vo.setApprovedBy(plan.getApprovedBy());
            vo.setApprovedTime(plan.getApprovedTime());
            vo.setReleasedBy(plan.getReleasedBy());
            vo.setReleasedTime(plan.getReleasedTime());
            vo.setClosedBy(plan.getClosedBy());
            vo.setClosedTime(plan.getClosedTime());
            vo.setCancelledBy(plan.getCancelledBy());
            vo.setCancelledTime(plan.getCancelledTime());
            vo.setCancelReason(plan.getCancelReason());
            vo.setRemark(plan.getRemark());
            vo.setCreateBy(plan.getCreateBy());
            vo.setGmtCreate(plan.getGmtCreate());
            vo.setUpdateBy(plan.getUpdateBy());
            vo.setGmtModified(plan.getGmtModified());
            PmcMpsPlanVO stat = statsById.get(plan.getId());
            vo.setLineCount(stat == null ? 0 : stat.getLineCount());
            vo.setPeriodCount(stat == null ? 0 : stat.getPeriodCount());
            vo.setGrossDemandQtyTotal(stat == null ? ZERO6 : scale6(stat.getGrossDemandQtyTotal()));
            vo.setSupplyQtyTotal(stat == null ? ZERO6 : scale6(stat.getSupplyQtyTotal()));
            vo.setNetQtyTotal(stat == null ? ZERO6 : scale6(stat.getNetQtyTotal()));
            vo.setPlanQtyTotal(stat == null ? ZERO6 : scale6(stat.getPlanQtyTotal()));
            vos.add(vo);
        }
        return vos;
    }

    /** 实体 → VO 同名字段搬运（VO 继承实体，逐字段赋值而不是 BeanUtils，避免 delFlag 之类噪声字段被静默复制错） */
    private void copyLine(PmcMpsLine from, PmcMpsLineVO to)
    {
        to.setId(from.getId());
        to.setPlanId(from.getPlanId());
        to.setLineNo(from.getLineNo());
        to.setMaterialId(from.getMaterialId());
        to.setMaterialCode(from.getMaterialCode());
        to.setMaterialName(from.getMaterialName());
        to.setSpecModel(from.getSpecModel());
        to.setBaseUnitId(from.getBaseUnitId());
        to.setBaseUom(from.getBaseUom());
        to.setPeriodStart(from.getPeriodStart());
        to.setPeriodEnd(from.getPeriodEnd());
        to.setGrossDemandQty(from.getGrossDemandQty());
        to.setSupplyQty(from.getSupplyQty());
        to.setNetQty(from.getNetQty());
        to.setPlanQty(from.getPlanQty());
        to.setRequiredDate(from.getRequiredDate());
        to.setLineStatus(from.getLineStatus());
        to.setRemark(from.getRemark());
        to.setCreateBy(from.getCreateBy());
        to.setGmtCreate(from.getGmtCreate());
        to.setUpdateBy(from.getUpdateBy());
        to.setGmtModified(from.getGmtModified());
    }

    private static <T> List<List<T>> partition(List<T> ids)
    {
        List<List<T>> batches = new ArrayList<>();
        if (ids == null || ids.isEmpty())
        {
            return batches;
        }
        for (int i = 0; i < ids.size(); i += IN_BATCH)
        {
            batches.add(ids.subList(i, Math.min(i + IN_BATCH, ids.size())));
        }
        return batches;
    }

    private static final BigDecimal ZERO6 = BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);

    /** 数量统一 scale 6 半进位（与 MrpSupplyCollector / 供应池一致，否则合计与行值对不上） */
    private static BigDecimal scale6(BigDecimal qty)
    {
        return qty == null ? ZERO6 : qty.setScale(6, RoundingMode.HALF_UP);
    }
}
