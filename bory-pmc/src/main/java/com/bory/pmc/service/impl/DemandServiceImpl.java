package com.bory.pmc.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.pmc.domain.Demand;
import com.bory.pmc.domain.DemandLine;
import com.bory.pmc.domain.dto.DemandSaveRequest;
import com.bory.pmc.domain.dto.SalesLineQuery;
import com.bory.pmc.domain.vo.DemandLineVO;
import com.bory.pmc.domain.vo.DemandVO;
import com.bory.pmc.domain.vo.ProjectOptionVO;
import com.bory.pmc.domain.vo.SalesOrderLineVO;
import com.bory.pmc.mapper.DemandLineMapper;
import com.bory.pmc.mapper.DemandMapper;
import com.bory.pmc.mapper.DemandSourceMapper;
import com.bory.pmc.service.IDemandService;
import com.bory.system.service.IBusinessCodeService;
import com.bory.system.service.IDeleteLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * PMC 需求池服务实现
 * <p>
 * 口径说明：
 * 1) 单据头 required_date 恒等于行最早需求日期，由服务重算，前端传值一律丢弃——
 *    列表按交期筛选/排序依赖这个口径，若允许手填会与行漂移。
 * 2) PLANNING/PLANNED 归 MPS 侧写，本类只推进 DRAFT→OPEN→CLOSED 与删除；
 *    关闭/删除前反查 pmc_mps_demand_rel，有引用即拒绝，把「绕过计划变更」的口子堵在服务层。
 * 3) 物料快照不信前端：手工行经 MaterialInfoFiller 按 materialId 回查主数据，
 *    销售行经 selectSalesOrderLinesByIds 二次取数（净待交付量以库为准）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class DemandServiceImpl implements IDemandService
{
    /** 编码中心规则：需求单号（DEM-YYYYMM-XXXXX） */
    private static final String RULE_DEMAND = "PMC_DEMAND";

    /** 来源类型（字典 erp_pmc_demand_source） */
    private static final String SOURCE_SALES_ORDER = "SALES_ORDER";
    private static final String SOURCE_PROJECT = "PROJECT";
    private static final String SOURCE_MANUAL = "MANUAL";
    private static final String SOURCE_FORECAST = "FORECAST";

    /** 单据状态（字典 erp_pmc_demand_status） */
    private static final String STATUS_DRAFT = "DRAFT";
    private static final String STATUS_OPEN = "OPEN";
    private static final String STATUS_CLOSED = "CLOSED";
    private static final String STATUS_CANCELLED = "CANCELLED";

    /** 行状态（字典 erp_pmc_demand_line_status），本切片只在新建行时写 OPEN */
    private static final String LINE_STATUS_OPEN = "OPEN";
    private static final String LINE_STATUS_CLOSED = "CLOSED";

    /** 默认优先级（1-9，1最高；5为常规） */
    private static final int DEFAULT_PRIORITY = 5;

    /** 行号步进：留出行内插空间（与全库单据行 10 步进惯例一致） */
    private static final int LINE_NO_STEP = 10;

    /** 批量 IN 每批上限 */
    private static final int IN_BATCH = 500;

    /** 备注列宽（remark varchar(500)） */
    private static final int REMARK_LIMIT = 500;

    @Autowired
    private DemandMapper demandMapper;

    @Autowired
    private DemandLineMapper demandLineMapper;

    @Autowired
    private DemandSourceMapper demandSourceMapper;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private IDeleteLogService deleteLogService;

    @Override
    public IPage<DemandVO> selectDemandPage(Page<Demand> page, String demandNo, String sourceType,
            String status, Integer priority, LocalDate requiredFrom, LocalDate requiredTo)
    {
        LambdaQueryWrapper<Demand> wrapper = new LambdaQueryWrapper<Demand>()
                .like(StringUtils.hasText(demandNo), Demand::getDemandNo, demandNo == null ? null : demandNo.trim())
                .eq(StringUtils.hasText(sourceType), Demand::getSourceType, sourceType)
                .eq(StringUtils.hasText(status), Demand::getStatus, status)
                .eq(priority != null, Demand::getPriority, priority)
                .ge(requiredFrom != null, Demand::getRequiredDate, requiredFrom)
                .le(requiredTo != null, Demand::getRequiredDate, requiredTo)
                // 排序口径：状态优先（待计划的排前面由字典顺序决定）、再按交期、再按优先级
                .orderByAsc(Demand::getStatus)
                .orderByAsc(Demand::getRequiredDate)
                .orderByAsc(Demand::getPriority);
        IPage<Demand> pageResult = demandMapper.selectPage(page, wrapper);
        Page<DemandVO> voPage = new Page<>(pageResult.getCurrent(), pageResult.getSize(), pageResult.getTotal());
        voPage.setRecords(toVoList(pageResult.getRecords()));
        return voPage;
    }

    @Override
    public DemandVO selectDemandById(Long id)
    {
        Demand demand = requireDemand(id);
        DemandVO vo = toVo(demand);
        List<DemandLine> lines = demandLineMapper.selectList(new LambdaQueryWrapper<DemandLine>()
                .eq(DemandLine::getDemandId, demand.getId())
                .orderByAsc(DemandLine::getLineNo));
        vo.setLines(lines.stream().map(DemandServiceImpl::toLineVo).collect(Collectors.toList()));
        vo.setLineCount(lines.size());
        vo.setTotalQty(lines.stream().map(DemandLine::getDemandQty)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createDemand(DemandSaveRequest request, String operator)
    {
        if (request == null)
        {
            throw new ServiceException("需求单信息不能为空");
        }
        String sourceType = normalizeSourceType(request.getSourceType());
        if (SOURCE_SALES_ORDER.equals(sourceType))
        {
            // 销售来源的物料/数量/交期必须以库内销售订单行为准，手工建 SALES_ORDER 单会绕过二次取数
            throw new ServiceException("销售订单来源的需求请使用导入功能创建");
        }
        Long projectDocId = validateProjectSource(sourceType, request.getSourceDocId());
        int priority = validatePriority(request.getPriority());
        List<DemandSaveRequest.Line> lines = requireLines(request.getLines());

        Demand demand = new Demand();
        demand.setDemandNo(businessCodeService.generate(RULE_DEMAND));
        demand.setSourceType(sourceType);
        demand.setSourceDocId(projectDocId);
        if (projectDocId != null)
        {
            // 项目号/日期快照从项目下拉同源取，不接收前端字符串
            ProjectOptionVO project = findProject(projectDocId);
            demand.setSourceDocNo(project.getProjectNo());
        }
        demand.setPriority(priority);
        demand.setRemark(validateRemark(request.getRemark()));
        demand.setRequiredDate(earliestRequiredDate(lines));
        demand.setStatus(STATUS_DRAFT);
        demand.setDelFlag("0");
        demand.setCreateBy(operator);
        demand.setUpdateBy(operator);
        demandMapper.insert(demand);

        insertLines(demand.getId(), lines, operator);
        return demand.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateDemand(DemandSaveRequest request, String operator)
    {
        if (request == null || request.getId() == null)
        {
            throw new ServiceException("需求单ID不能为空");
        }
        Demand current = requireDemand(request.getId());
        if (STATUS_CLOSED.equals(current.getStatus()) || STATUS_CANCELLED.equals(current.getStatus()))
        {
            throw new ServiceException("需求单【" + current.getDemandNo() + "】已关闭或取消，不能修改");
        }
        if (!STATUS_DRAFT.equals(current.getStatus()) && !STATUS_OPEN.equals(current.getStatus()))
        {
            // PLANNING/PLANNED 的改动会破坏 MPS 侧 pegging 一致性，只能走计划变更
            throw new ServiceException("需求单【" + current.getDemandNo() + "】已进入计划，请通过计划变更处理");
        }
        int priority = validatePriority(request.getPriority());

        LambdaUpdateWrapper<Demand> patch = new LambdaUpdateWrapper<Demand>()
                .eq(Demand::getId, current.getId())
                .set(Demand::getPriority, priority)
                .set(Demand::getRemark, validateRemark(request.getRemark()))
                .set(Demand::getUpdateBy, operator);

        if (SOURCE_SALES_ORDER.equals(current.getSourceType()))
        {
            // 销售来源的行与数量以导入时的销售订单为准，改行=重导，头字段可改
            demandMapper.update(null, patch);
            return;
        }

        List<DemandSaveRequest.Line> lines = requireLines(request.getLines());
        // 行替换前守卫：已有 MPS 分配引用的行不许被整体删换（DRAFT 不可能有，OPEN 可能部分被占）
        List<Long> lineIds = selectLineIds(current.getId());
        if (!lineIds.isEmpty() && !findRelBoundLineIds(lineIds).isEmpty())
        {
            throw new ServiceException("需求单【" + current.getDemandNo() + "】已有明细行进入计划，请通过计划变更处理");
        }
        demandMapper.update(null, patch.set(Demand::getRequiredDate, earliestRequiredDate(lines)));
        // 全删重插而非逐行 upsert：行号由服务端按 10 步进重排，逐行 diff 无法稳定映射旧行
        demandLineMapper.purgeDeletedLineKeys(List.of(current.getId()));
        demandLineMapper.delete(new LambdaQueryWrapper<DemandLine>()
                .eq(DemandLine::getDemandId, current.getId()));
        insertLines(current.getId(), lines, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitDemand(Long id, String operator)
    {
        Demand demand = requireDemand(id);
        if (!STATUS_DRAFT.equals(demand.getStatus()))
        {
            throw new ServiceException("仅草稿状态的需求单可提交，当前状态：" + demand.getStatus());
        }
        demandMapper.update(null, new LambdaUpdateWrapper<Demand>()
                .eq(Demand::getId, id)
                .set(Demand::getStatus, STATUS_OPEN)
                .set(Demand::getUpdateBy, operator));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closeDemand(Long id, String operator)
    {
        Demand demand = requireDemand(id);
        if (STATUS_CLOSED.equals(demand.getStatus()))
        {
            throw new ServiceException("需求单【" + demand.getDemandNo() + "】已是关闭状态");
        }
        if (STATUS_CANCELLED.equals(demand.getStatus()))
        {
            throw new ServiceException("需求单【" + demand.getDemandNo() + "】已取消，无需关闭");
        }
        List<Long> lineIds = selectLineIds(id);
        List<Long> bound = findRelBoundLineIds(lineIds);
        if (!bound.isEmpty())
        {
            // 有 pegging 引用还关闭，会让 MPS 计划的来源需求凭空消失，数量对不上账
            throw new ServiceException("需求单【" + demand.getDemandNo() + "】有 " + bound.size()
                    + " 行已被主生产计划分配，请走计划变更后再关闭");
        }
        demandMapper.update(null, new LambdaUpdateWrapper<Demand>()
                .eq(Demand::getId, id)
                .set(Demand::getStatus, STATUS_CLOSED)
                .set(Demand::getUpdateBy, operator));
        // 头行状态一起置 CLOSED（幂等覆盖，防历史行漂移）
        demandLineMapper.update(null, new LambdaUpdateWrapper<DemandLine>()
                .eq(DemandLine::getDemandId, id)
                .set(DemandLine::getLineStatus, LINE_STATUS_CLOSED)
                .set(DemandLine::getUpdateBy, operator));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteDemands(Long[] ids, String operator)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的需求单");
        }
        for (Long id : ids)
        {
            Demand demand = requireDemand(id);
            if (!STATUS_DRAFT.equals(demand.getStatus()))
            {
                throw new ServiceException("需求单【" + demand.getDemandNo() + "】不是草稿，不能删除");
            }
            List<Long> lineIds = selectLineIds(id);
            if (!findRelBoundLineIds(lineIds).isEmpty())
            {
                throw new ServiceException("需求单【" + demand.getDemandNo() + "】的明细行已被计划引用，不能删除");
            }
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("id", demand.getId());
            snapshot.put("demandNo", demand.getDemandNo());
            snapshot.put("sourceType", demand.getSourceType());
            snapshot.put("sourceDocNo", demand.getSourceDocNo());
            snapshot.put("priority", demand.getPriority());
            snapshot.put("status", demand.getStatus());
            deleteLogService.record("PMC", "DEMAND", demand.getId(), demand.getDemandNo(),
                    snapshot, null, operator);
            // @TableLogic：头行同为逻辑删，保留追溯（demandNo 上有唯一约束语义，物理删会撞号）
            // 删除前先清理同键历史删除行，避免「删除→重建→再删除」撞 uk_pmc_demand(_line)
            demandLineMapper.purgeDeletedLineKeys(List.of(id));
            demandMapper.purgeDeletedDemandKeys(List.of(id));
            demandLineMapper.delete(new LambdaQueryWrapper<DemandLine>()
                    .eq(DemandLine::getDemandId, id));
            demandMapper.deleteById(id);
        }
    }

    @Override
    public IPage<SalesOrderLineVO> selectImportableSalesLines(Page<SalesOrderLineVO> page,
            SalesLineQuery query)
    {
        return demandSourceMapper.selectImportableSalesOrderLines(page, query);
    }

    @Override
    public List<ProjectOptionVO> selectProjectOptions(String keyword)
    {
        return demandSourceMapper.selectProjectOptions(keyword);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DemandVO.ImportResult importFromSalesLines(List<Long> lineIds, Integer priority, String remark,
            String operator)
    {
        if (lineIds == null || lineIds.isEmpty())
        {
            throw new ServiceException("请选择要导入的销售订单行");
        }
        List<Long> distinctIds = new ArrayList<>(new LinkedHashSet<>(lineIds));
        int normalizedPriority = validatePriority(priority);

        // 二次取数：净待交付量/物料快照/交期全部以库为准，且顺带完成「订单已生效、行未关闭」复核
        Map<Long, SalesOrderLineVO> lineById = new LinkedHashMap<>();
        for (List<Long> batch : partition(distinctIds, IN_BATCH))
        {
            for (SalesOrderLineVO soLine : demandSourceMapper.selectSalesOrderLinesByIds(batch))
            {
                lineById.put(soLine.getLineId(), soLine);
            }
        }
        List<Long> missing = distinctIds.stream().filter(id -> !lineById.containsKey(id)).toList();
        if (!missing.isEmpty())
        {
            throw new ServiceException("有 " + missing.size() + " 条销售订单行不存在或已不满足导入条件（订单状态/行状态变化），请刷新后重试");
        }

        // 去重：同一 source_line_id 只允许存在于未删除的需求明细行一次（@TableLogic 已过滤 del_flag=2）
        Set<Long> imported = new LinkedHashSet<>();
        List<Long> allLineIds = new ArrayList<>(lineById.keySet());
        for (List<Long> batch : partition(allLineIds, IN_BATCH))
        {
            List<DemandLine> exists = demandLineMapper.selectList(new LambdaQueryWrapper<DemandLine>()
                    .select(DemandLine::getSourceLineId)
                    .in(DemandLine::getSourceLineId, batch));
            exists.stream().map(DemandLine::getSourceLineId).filter(Objects::nonNull)
                    .forEach(imported::add);
        }

        // 按销售订单分组：一订单一需求单；组内按行号排序保证行号稳定可复现
        Map<Long, List<SalesOrderLineVO>> byOrder = new LinkedHashMap<>();
        int skipped = 0;
        for (SalesOrderLineVO soLine : lineById.values())
        {
            if (imported.contains(soLine.getLineId()))
            {
                skipped++;
                continue;
            }
            if (soLine.getRequiredDate() == null)
            {
                throw new ServiceException("销售订单【" + soLine.getOrderNo() + "】行 " + soLine.getLineNo()
                        + " 缺少交付日期，无法生成需求交期");
            }
            byOrder.computeIfAbsent(soLine.getOrderId(), k -> new ArrayList<>()).add(soLine);
        }

        DemandVO.ImportResult result = new DemandVO.ImportResult();
        result.setSkippedLineCount(skipped);
        int docCount = 0;
        int lineCount = 0;
        for (List<SalesOrderLineVO> orderLines : byOrder.values())
        {
            orderLines.sort(Comparator.comparing(SalesOrderLineVO::getLineNo,
                    Comparator.nullsLast(Comparator.naturalOrder())));
            SalesOrderLineVO head = orderLines.get(0);

            Demand demand = new Demand();
            demand.setDemandNo(businessCodeService.generate(RULE_DEMAND));
            demand.setSourceType(SOURCE_SALES_ORDER);
            demand.setSourceDocId(head.getOrderId());
            demand.setSourceDocNo(head.getOrderNo());
            demand.setSourceDocDate(head.getOrderDate());
            demand.setPriority(normalizedPriority);
            demand.setRemark(validateRemark(remark));
            demand.setRequiredDate(orderLines.stream().map(SalesOrderLineVO::getRequiredDate)
                    .min(Comparator.<LocalDate>naturalOrder()).orElse(null));
            demand.setStatus(STATUS_DRAFT);
            demand.setDelFlag("0");
            demand.setCreateBy(operator);
            demand.setUpdateBy(operator);
            demandMapper.insert(demand);

            int lineNo = LINE_NO_STEP;
            for (SalesOrderLineVO soLine : orderLines)
            {
                DemandLine line = new DemandLine();
                line.setDemandId(demand.getId());
                line.setLineNo(lineNo);
                line.setSourceLineId(soLine.getLineId());
                line.setMaterialId(soLine.getMaterialId());
                line.setMaterialCode(soLine.getMaterialCode());
                line.setMaterialName(soLine.getMaterialName());
                line.setSpecModel(soLine.getSpecModel());
                line.setBaseUnitId(soLine.getBaseUnitId());
                line.setBaseUom(soLine.getBaseUom());
                // 数量口径 = order_qty - delivered_qty（SQL 已算好 netQty）：
                // 已交付部分无计划义务，reserved_qty 不扣减（预占属库存侧）
                line.setDemandQty(soLine.getNetQty());
                line.setRequiredDate(soLine.getRequiredDate());
                line.setLineStatus(LINE_STATUS_OPEN);
                line.setDelFlag("0");
                line.setCreateBy(operator);
                line.setUpdateBy(operator);
                demandLineMapper.insert(line);
                lineNo += LINE_NO_STEP;
                lineCount++;
            }
            docCount++;
        }
        result.setDocCount(docCount);
        result.setLineCount(lineCount);
        return result;
    }

    /** 需求单实体转 VO（不含行与统计） */
    private DemandVO toVo(Demand demand)
    {
        DemandVO vo = new DemandVO();
        vo.setId(demand.getId());
        vo.setDemandNo(demand.getDemandNo());
        vo.setSourceType(demand.getSourceType());
        vo.setSourceDocId(demand.getSourceDocId());
        vo.setSourceDocNo(demand.getSourceDocNo());
        vo.setSourceDocDate(demand.getSourceDocDate());
        vo.setPriority(demand.getPriority());
        vo.setRequiredDate(demand.getRequiredDate());
        vo.setStatus(demand.getStatus());
        vo.setRemark(demand.getRemark());
        vo.setCreateBy(demand.getCreateBy());
        vo.setGmtCreate(demand.getGmtCreate());
        vo.setUpdateBy(demand.getUpdateBy());
        vo.setGmtModified(demand.getGmtModified());
        return vo;
    }

    /**
     * 列表批量转 VO：明细行数/数量合计用一次 GROUP BY 聚合回填（照 MrpPlanServiceImpl.toVoList 思路），
     * 分页页大小再大也只发 1+N/500 条聚合查询，不是每单一次。
     */
    private List<DemandVO> toVoList(List<Demand> demands)
    {
        List<DemandVO> result = new ArrayList<>();
        if (demands == null || demands.isEmpty())
        {
            return result;
        }
        List<Long> ids = demands.stream().map(Demand::getId).collect(Collectors.toList());
        Map<Long, BigDecimal[]> statsById = new LinkedHashMap<>();
        for (List<Long> batch : partition(ids, IN_BATCH))
        {
            List<Map<String, Object>> rows = demandLineMapper.selectMaps(new QueryWrapper<DemandLine>()
                    // 别名用驼峰：selectMaps 的 key 就是列标签，不随 mapUnderscoreToCamelCase 转换
                    .select("demand_id as demandId", "count(1) as lineCount", "sum(demand_qty) as totalQty")
                    .in("demand_id", batch)
                    .groupBy("demand_id"));
            for (Map<String, Object> row : rows)
            {
                Long demandId = toLong(row.get("demandId"));
                if (demandId == null)
                {
                    continue;
                }
                Long lineCount = toLong(row.get("lineCount"));
                BigDecimal totalQty = toDecimal(row.get("totalQty"));
                statsById.put(demandId,
                        new BigDecimal[] { BigDecimal.valueOf(lineCount == null ? 0L : lineCount), totalQty });
            }
        }
        for (Demand demand : demands)
        {
            DemandVO vo = toVo(demand);
            BigDecimal[] stats = statsById.get(demand.getId());
            // 无明细补 0，页面不用区分 null
            vo.setLineCount(stats == null ? 0 : stats[0].intValue());
            vo.setTotalQty(stats == null ? BigDecimal.ZERO : stats[1]);
            result.add(vo);
        }
        return result;
    }

    private static DemandLineVO toLineVo(DemandLine line)
    {
        DemandLineVO vo = new DemandLineVO();
        vo.setId(line.getId());
        vo.setDemandId(line.getDemandId());
        vo.setLineNo(line.getLineNo());
        vo.setSourceLineId(line.getSourceLineId());
        vo.setMaterialId(line.getMaterialId());
        vo.setMaterialCode(line.getMaterialCode());
        vo.setMaterialName(line.getMaterialName());
        vo.setSpecModel(line.getSpecModel());
        vo.setBaseUnitId(line.getBaseUnitId());
        vo.setBaseUom(line.getBaseUom());
        vo.setDemandQty(line.getDemandQty());
        vo.setRequiredDate(line.getRequiredDate());
        vo.setLineStatus(line.getLineStatus());
        vo.setRemark(line.getRemark());
        vo.setGmtCreate(line.getGmtCreate());
        return vo;
    }

    /** 手工/项目/预测行入库：行号服务端 10 步进重排，物料快照按主数据回查 */
    private void insertLines(Long demandId, List<DemandSaveRequest.Line> lines, String operator)
    {
        Map<Long, Material> materialById = loadMaterials(lines);
        int lineNo = LINE_NO_STEP;
        for (DemandSaveRequest.Line reqLine : lines)
        {
            Material material = materialById.get(reqLine.getMaterialId());
            if (material == null)
            {
                throw new ServiceException("物料不存在或已删除，物料ID：" + reqLine.getMaterialId());
            }
            if (reqLine.getDemandQty() == null || reqLine.getDemandQty().compareTo(BigDecimal.ZERO) <= 0)
            {
                throw new ServiceException("需求数量必须大于 0（物料 " + material.getMaterialCode() + "）");
            }
            if (reqLine.getRequiredDate() == null)
            {
                throw new ServiceException("需求交期不能为空（物料 " + material.getMaterialCode() + "）");
            }
            DemandLine line = new DemandLine();
            line.setDemandId(demandId);
            line.setLineNo(lineNo);
            line.setMaterialId(material.getId());
            line.setMaterialCode(material.getMaterialCode());
            line.setMaterialName(material.getMaterialName());
            line.setSpecModel(material.getSpecModel());
            line.setBaseUnitId(material.getBaseUnitId());
            line.setBaseUom(material.getBaseUnitName());
            line.setDemandQty(reqLine.getDemandQty());
            line.setRequiredDate(reqLine.getRequiredDate());
            // 行状态只在建行走 OPEN，其后 PARTIAL/PLANNED 由 MPS 分配服务单点维护（DDL 注释口径）
            line.setLineStatus(LINE_STATUS_OPEN);
            line.setRemark(validateRemark(reqLine.getRemark()));
            line.setDelFlag("0");
            line.setCreateBy(operator);
            line.setUpdateBy(operator);
            demandLineMapper.insert(line);
            lineNo += LINE_NO_STEP;
        }
    }

    /** 一次批量取物料（每批 500），避免逐行回查 */
    private Map<Long, Material> loadMaterials(List<DemandSaveRequest.Line> lines)
    {
        List<Long> materialIds = lines.stream().map(DemandSaveRequest.Line::getMaterialId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (materialIds.isEmpty())
        {
            return Collections.emptyMap();
        }
        Map<Long, Material> merged = new LinkedHashMap<>();
        for (List<Long> batch : partition(materialIds, IN_BATCH))
        {
            merged.putAll(materialInfoFiller.loadMaterials(batch));
        }
        return merged;
    }

    private String normalizeSourceType(String sourceType)
    {
        String value = sourceType == null ? "" : sourceType.trim().toUpperCase();
        if (!SOURCE_PROJECT.equals(value) && !SOURCE_MANUAL.equals(value) && !SOURCE_FORECAST.equals(value)
                && !SOURCE_SALES_ORDER.equals(value))
        {
            throw new ServiceException("需求来源只能是 SALES_ORDER/PROJECT/MANUAL/FORECAST");
        }
        return value;
    }

    /** PROJECT 必须挂真实项目（库里 pm_project_requirement 无物料无数量，物料行由计划员录入） */
    private Long validateProjectSource(String sourceType, Long sourceDocId)
    {
        if (SOURCE_PROJECT.equals(sourceType) && sourceDocId == null)
        {
            throw new ServiceException("项目来源必须选择关联项目");
        }
        return SOURCE_PROJECT.equals(sourceType) ? sourceDocId : null;
    }

    private ProjectOptionVO findProject(Long projectId)
    {
        // 项目下拉与校验同源（DemandSourceMapper），项目表量级可控，全量取一次按ID匹配
        return demandSourceMapper.selectProjectOptions(null).stream()
                .filter(p -> projectId.equals(p.getId()))
                .findFirst()
                .orElseThrow(() -> new ServiceException("关联项目不存在或已删除"));
    }

    private int validatePriority(Integer priority)
    {
        if (priority == null)
        {
            return DEFAULT_PRIORITY;
        }
        if (priority < 1 || priority > 9)
        {
            throw new ServiceException("需求优先级必须在 1-9 之间（1 最高）");
        }
        return priority;
    }

    private List<DemandSaveRequest.Line> requireLines(List<DemandSaveRequest.Line> lines)
    {
        if (lines == null || lines.isEmpty())
        {
            throw new ServiceException("需求明细行不能为空");
        }
        for (DemandSaveRequest.Line line : lines)
        {
            if (line == null || line.getMaterialId() == null)
            {
                throw new ServiceException("明细行物料不能为空");
            }
        }
        return lines;
    }

    private String validateRemark(String remark)
    {
        if (remark != null && remark.length() > REMARK_LIMIT)
        {
            throw new ServiceException("备注不能超过 " + REMARK_LIMIT + " 个字符");
        }
        return remark;
    }

    /** 头交期 = 行最早需求日期（口径由服务定死，前端传值不进库） */
    private LocalDate earliestRequiredDate(List<DemandSaveRequest.Line> lines)
    {
        return lines.stream().map(DemandSaveRequest.Line::getRequiredDate)
                .filter(Objects::nonNull)
                .min(Comparator.<LocalDate>naturalOrder())
                .orElseThrow(() -> new ServiceException("需求交期不能为空"));
    }

    private List<Long> selectLineIds(Long demandId)
    {
        return demandLineMapper.selectList(new LambdaQueryWrapper<DemandLine>()
                        .select(DemandLine::getId)
                        .eq(DemandLine::getDemandId, demandId))
                .stream().map(DemandLine::getId).collect(Collectors.toList());
    }

    /** 反查已被 MPS 分配的明细行（每批 500 一次 IN，不逐行 count） */
    private List<Long> findRelBoundLineIds(List<Long> lineIds)
    {
        if (lineIds == null || lineIds.isEmpty())
        {
            return Collections.emptyList();
        }
        List<Long> bound = new ArrayList<>();
        for (List<Long> batch : partition(lineIds, IN_BATCH))
        {
            bound.addAll(demandLineMapper.selectRelBoundLineIds(batch));
        }
        return bound;
    }

    private Demand requireDemand(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("需求单ID不能为空");
        }
        Demand demand = demandMapper.selectById(id);
        if (demand == null)
        {
            throw new ServiceException("需求单不存在或已删除");
        }
        return demand;
    }

    /** 批量 IN 分片（每批上限 500，全库惯例） */
    private static <T> List<List<T>> partition(List<T> list, int batch)
    {
        List<List<T>> result = new ArrayList<>();
        for (int i = 0; i < list.size(); i += batch)
        {
            result.add(list.subList(i, Math.min(i + batch, list.size())));
        }
        return result;
    }

    private static Long toLong(Object value)
    {
        return value instanceof Number number ? number.longValue() : null;
    }

    private static BigDecimal toDecimal(Object value)
    {
        if (value instanceof BigDecimal decimal)
        {
            return decimal;
        }
        return value instanceof Number number ? BigDecimal.valueOf(number.doubleValue()) : BigDecimal.ZERO;
    }
}
