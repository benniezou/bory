package com.bory.mes.production.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.MrpPlanRun;
import com.bory.mes.production.domain.MrpProductionSuggestion;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionOrderMrpRel;
import com.bory.mes.production.domain.dto.MrpPushRequest;
import com.bory.mes.production.domain.vo.MrpPushResultVO;
import com.bory.mes.production.mapper.MrpPlanRunMapper;
import com.bory.mes.production.mapper.MrpProductionSuggestionMapper;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.mapper.ProductionOrderMrpRelMapper;
import com.bory.mes.production.service.IMrpProductionSuggestionService;
import com.bory.mes.production.service.IProductionOrderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * MRP 生产建议服务实现
 * <p>
 * 下推合单口径：物料 + BOM 层级 + 需求周桶（7 天）+ 父工单 相同的建议并为一张工单，
 * 计划量取建议量合计，完工日取组内最晚需求日，开工日取最早需求日减提前期。
 * 同组建议可能来自多张根工单，车间取组内首个有车间的根工单快照。
 * 建单强制草稿，是否立即下达由 autoRelease 控制，避免未经计划员复核就锁定库存。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
@Service
public class MrpProductionSuggestionServiceImpl implements IMrpProductionSuggestionService
{
    /** 建议状态（字典 erp_mrp_status） */
    private static final String MPS_OPEN = "OPEN";

    private static final String MPS_CONVERTED = "CONVERTED";

    private static final String MPS_IGNORED = "IGNORED";

    /** 工单来源类型（字典 erp_mo_source_type） */
    private static final String SOURCE_MRP_SUGGESTION = "MRP_SUGGESTION";

    /** 工单类型（字典 erp_mo_type） */
    private static final String MO_TYPE_STANDARD = "STANDARD";

    private static final String MO_DRAFT = "DRAFT";

    private static final String MO_RELEASED = "RELEASED";

    /** 计划冻结期未锁定 */
    private static final int FENCE_UNLOCKED = 0;

    private static final int DEFAULT_PRIORITY = 5;

    private static final int DEFAULT_LEAD_TIME_DAYS = 1;

    private static final int QTY_SCALE = 6;

    private static final BigDecimal ZERO_QTY = BigDecimal.ZERO.setScale(QTY_SCALE);

    /** 备注里最多罗列的建议号条数 */
    private static final int REMARK_SUGGESTION_LIMIT = 8;

    @Autowired
    private MrpProductionSuggestionMapper suggestionMapper;

    @Autowired
    private ProductionOrderMrpRelMapper relMapper;

    @Autowired
    private ProductionOrderMapper orderMapper;

    @Autowired
    private MrpPlanRunMapper runMapper;

    @Autowired
    private IProductionOrderService productionOrderService;

    @Override
    public IPage<MrpProductionSuggestion> selectSuggestionPage(Page<MrpProductionSuggestion> page,
            MrpProductionSuggestion query)
    {
        MrpProductionSuggestion q = query == null ? new MrpProductionSuggestion() : query;
        LambdaQueryWrapper<MrpProductionSuggestion> wrapper = new LambdaQueryWrapper<MrpProductionSuggestion>()
                .like(StringUtils.hasText(q.getSuggestionNo()), MrpProductionSuggestion::getSuggestionNo,
                        q.getSuggestionNo())
                .eq(StringUtils.hasText(q.getStatus()), MrpProductionSuggestion::getStatus, q.getStatus())
                .like(StringUtils.hasText(q.getMaterialCode()), MrpProductionSuggestion::getMaterialCode,
                        q.getMaterialCode())
                .like(StringUtils.hasText(q.getMaterialName()), MrpProductionSuggestion::getMaterialName,
                        q.getMaterialName())
                .eq(q.getMaterialId() != null, MrpProductionSuggestion::getMaterialId, q.getMaterialId())
                .eq(q.getPlanRunId() != null, MrpProductionSuggestion::getPlanRunId, q.getPlanRunId())
                .eq(q.getBomLevel() != null, MrpProductionSuggestion::getBomLevel, q.getBomLevel())
                .like(StringUtils.hasText(q.getRootMoNo()), MrpProductionSuggestion::getRootMoNo, q.getRootMoNo())
                .orderByAsc(MrpProductionSuggestion::getRequiredDate)
                .orderByAsc(MrpProductionSuggestion::getBomLevel)
                .orderByDesc(MrpProductionSuggestion::getId);
        return suggestionMapper.selectPage(page, wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ignoreSuggestion(Long id, String operator)
    {
        if (id == null)
        {
            throw new ServiceException("生产建议ID不能为空");
        }
        MrpProductionSuggestion suggestion = suggestionMapper.selectByIdForUpdate(id);
        if (suggestion == null)
        {
            throw new ServiceException("生产建议不存在或已删除");
        }
        if (!MPS_OPEN.equals(suggestion.getStatus()))
        {
            throw new ServiceException("建议【" + suggestion.getSuggestionNo() + "】当前状态不允许忽略");
        }
        MrpProductionSuggestion update = new MrpProductionSuggestion();
        update.setId(id);
        update.setStatus(MPS_IGNORED);
        update.setUpdateBy(operator);
        suggestionMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MrpPushResultVO pushToWorkOrders(MrpPushRequest request, String operator)
    {
        if (request == null || request.getSuggestionIds() == null || request.getSuggestionIds().isEmpty())
        {
            throw new ServiceException("请至少选择一条生产建议");
        }
        // 去重并按 id 升序锁行，锁顺序固定可避免并发下推交叉死锁
        List<Long> ids = request.getSuggestionIds().stream().filter(Objects::nonNull).distinct().sorted().toList();
        if (ids.isEmpty())
        {
            throw new ServiceException("请至少选择一条生产建议");
        }
        List<MrpProductionSuggestion> rows = suggestionMapper.selectByIdsForUpdate(ids);
        if (rows.size() != ids.size())
        {
            throw new ServiceException("部分生产建议不存在或已删除，请刷新后重试");
        }
        for (MrpProductionSuggestion row : rows)
        {
            if (!MPS_OPEN.equals(row.getStatus()))
            {
                throw new ServiceException("建议【" + row.getSuggestionNo() + "】当前状态为 " + row.getStatus()
                        + "，不能下推");
            }
            if (orderMapper.selectByMrpSuggestionId(row.getId()) != null
                    || relMapper.countBySuggestionId(row.getId()) > 0)
            {
                throw new ServiceException("建议【" + row.getSuggestionNo() + "】已下推过工单，请刷新后重试");
            }
        }

        // BOM 层级升序建单：父级组先落库并写 rel，子级组建单前再按父建议解析父工单，同批下推也能挂接
        rows.sort(Comparator.comparing(PrdRow::levelOf).thenComparing(MrpProductionSuggestion::getId));
        Map<Long, ProductionOrder> rootById = loadRootOrders(rows);
        Map<Long, String> runNoById = loadRunNos(rows);

        Map<String, PushGroup> groups = new LinkedHashMap<>();
        for (MrpProductionSuggestion row : rows)
        {
            Long parentSuggestionId = row.getParentSuggestionId();
            // 分组键用父建议 ID 而非已解析工单：父建议可能在本批稍后才建单，提前解析必然为空
            String key = row.getMaterialId() + "|" + PrdRow.levelOf(row) + "|" + weekBucket(row.getRequiredDate())
                    + "|" + (parentSuggestionId == null ? "0" : parentSuggestionId);
            // 分组只建空壳，行统一由 add 加入；构造器再塞首行会让首行重复计数并重复落 rel
            groups.computeIfAbsent(key, k -> new PushGroup(parentSuggestionId)).add(row);
        }

        MrpPushResultVO result = new MrpPushResultVO();
        List<MrpPushResultVO.OrderItem> items = new ArrayList<>(groups.size());
        int converted = 0;
        for (PushGroup group : groups.values())
        {
            MrpProductionSuggestion first = group.first();
            String batchNo = first.getPlanRunId() == null ? null : runNoById.get(first.getPlanRunId());
            // 低层级组已在本循环内先建单并写 rel，此处再解析父工单
            ProductionOrder parent = resolveParentOrder(group.parentSuggestionId);
            ProductionOrder order = new ProductionOrder();
            order.setProductId(first.getMaterialId());
            order.setPlanQty(group.totalQty());
            order.setPlanStartDate(planStartDate(request, group));
            order.setPlanEndDate(group.latestRequiredDate());
            order.setMoType(MO_TYPE_STANDARD);
            order.setSourceType(SOURCE_MRP_SUGGESTION);
            order.setSourceOrderNo(first.getSuggestionNo());
            order.setMrpBatchNo(batchNo);
            order.setMrpSuggestionId(first.getId());
            order.setParentOrderId(parent == null ? null : parent.getId());
            order.setParentOrderNo(parent == null ? null : parent.getMoNo());
            order.setBomLevel(PrdRow.levelOf(first));
            order.setTimeFenceLocked(FENCE_UNLOCKED);
            order.setLastIdempotencyKey("MPS:" + first.getId());
            order.setPriority(DEFAULT_PRIORITY);
            order.setWorkshopSiteId(group.workshopSiteId(rootById));
            order.setRemark(buildRemark(group, request.getRemark()));
            Long orderId = productionOrderService.createMo(order, operator);

            if (Boolean.TRUE.equals(request.getAutoRelease()))
            {
                productionOrderService.releaseMo(orderId, null, operator);
            }

            for (MrpProductionSuggestion row : group.rows)
            {
                MrpProductionSuggestion update = new MrpProductionSuggestion();
                update.setId(row.getId());
                update.setStatus(MPS_CONVERTED);
                update.setProductionOrderId(orderId);
                update.setProductionOrderNo(order.getMoNo());
                update.setUpdateBy(operator);
                suggestionMapper.updateById(update);
                saveRel(row, orderId, order.getMoNo(), batchNo, operator);
                converted++;
            }

            MrpPushResultVO.OrderItem item = new MrpPushResultVO.OrderItem();
            item.setOrderId(orderId);
            item.setOrderNo(order.getMoNo());
            item.setProductCode(first.getMaterialCode());
            item.setProductName(first.getMaterialName());
            item.setPlanQty(group.totalQty());
            item.setPlanStartDate(order.getPlanStartDate());
            item.setPlanEndDate(order.getPlanEndDate());
            item.setBomLevel(PrdRow.levelOf(first));
            item.setParentOrderNo(order.getParentOrderNo());
            item.setMoStatus(Boolean.TRUE.equals(request.getAutoRelease()) ? MO_RELEASED : MO_DRAFT);
            item.setSuggestionNos(group.rows.stream().map(MrpProductionSuggestion::getSuggestionNo).toList());
            items.add(item);
        }
        result.setOrderCount(items.size());
        result.setSuggestionCount(converted);
        result.setOrders(items);
        return result;
    }

    private Map<Long, ProductionOrder> loadRootOrders(List<MrpProductionSuggestion> rows)
    {
        List<Long> rootIds = rows.stream().map(MrpProductionSuggestion::getRootMoId)
                .filter(Objects::nonNull).distinct().toList();
        if (rootIds.isEmpty())
        {
            return new LinkedHashMap<>();
        }
        Map<Long, ProductionOrder> result = new LinkedHashMap<>();
        for (ProductionOrder order : orderMapper.selectBatchIds(rootIds))
        {
            result.put(order.getId(), order);
        }
        return result;
    }

    private Map<Long, String> loadRunNos(List<MrpProductionSuggestion> rows)
    {
        List<Long> runIds = rows.stream().map(MrpProductionSuggestion::getPlanRunId)
                .filter(Objects::nonNull).distinct().toList();
        if (runIds.isEmpty())
        {
            return new LinkedHashMap<>();
        }
        Map<Long, String> result = new LinkedHashMap<>();
        for (MrpPlanRun run : runMapper.selectBatchIds(runIds))
        {
            result.put(run.getId(), run.getRunNo());
        }
        return result;
    }

    /**
     * 父工单解析：父建议可能在本次已建单（合单时一条工单含多条建议，必须走 rel 表），
     * 也可能是历史已下推工单；父建议未下推时子工单按顶层处理。
     */
    private ProductionOrder resolveParentOrder(Long parentSuggestionId)
    {
        if (parentSuggestionId == null)
        {
            return null;
        }
        ProductionOrderMrpRel rel = relMapper.selectBySuggestionId(parentSuggestionId);
        if (rel == null || rel.getOrderId() == null)
        {
            return null;
        }
        return orderMapper.selectById(rel.getOrderId());
    }

    private LocalDate planStartDate(MrpPushRequest request, PushGroup group)
    {
        if (request.getPlanStartDate() != null)
        {
            return request.getPlanStartDate();
        }
        LocalDate earliest = group.earliestRequiredDate();
        if (earliest == null)
        {
            return LocalDate.now();
        }
        LocalDate start = earliest.minusDays(Math.max(DEFAULT_LEAD_TIME_DAYS, group.maxLeadTimeDays()));
        return start.isAfter(group.latestRequiredDate()) ? group.latestRequiredDate() : start;
    }

    private void saveRel(MrpProductionSuggestion row, Long orderId, String orderNo, String batchNo, String operator)
    {
        ProductionOrderMrpRel rel = new ProductionOrderMrpRel();
        rel.setId(IdWorker.getId());
        rel.setOrderId(orderId);
        rel.setOrderNo(orderNo);
        rel.setPlanRunId(row.getPlanRunId());
        rel.setMrpBatchNo(batchNo);
        rel.setSuggestionId(row.getId());
        rel.setSuggestionNo(row.getSuggestionNo());
        rel.setBomLevel(PrdRow.levelOf(row));
        rel.setSuggestedQty(scale(row.getSuggestedQty()));
        rel.setIdempotencyKey("MPS:" + row.getId());
        rel.setCreateBy(operator);
        rel.setCreateTime(LocalDateTime.now());
        relMapper.insert(rel);
    }

    private String buildRemark(PushGroup group, String userRemark)
    {
        if (StringUtils.hasText(userRemark))
        {
            return userRemark;
        }
        StringBuilder remark = new StringBuilder("MRP 生产建议下推：");
        int limit = Math.min(group.rows.size(), REMARK_SUGGESTION_LIMIT);
        for (int i = 0; i < limit; i++)
        {
            remark.append(i == 0 ? "" : "/").append(group.rows.get(i).getSuggestionNo());
        }
        if (group.rows.size() > limit)
        {
            remark.append(" 等 ").append(group.rows.size()).append(" 条");
        }
        return remark.toString();
    }

    /** 需求日按 7 天分桶，同一周内的同物料建议合并成一张工单 */
    private String weekBucket(LocalDate date)
    {
        return date == null ? "NONE" : String.valueOf(date.toEpochDay() / 7);
    }

    private static BigDecimal scale(BigDecimal value)
    {
        return value == null ? ZERO_QTY : value.setScale(QTY_SCALE, RoundingMode.HALF_UP);
    }

    /** BOM 层级空值按 0 处理（手工建议或顶层需求） */
    private static final class PrdRow
    {
        private PrdRow()
        {
        }

        private static int levelOf(MrpProductionSuggestion row)
        {
            return row.getBomLevel() == null ? 0 : row.getBomLevel();
        }
    }

    /** 合单分组：同组建议合并为一张工单 */
    private final class PushGroup
    {
        private final List<MrpProductionSuggestion> rows = new ArrayList<>();

        private final Long parentSuggestionId;

        private PushGroup(Long parentSuggestionId)
        {
            this.parentSuggestionId = parentSuggestionId;
        }

        private void add(MrpProductionSuggestion row)
        {
            rows.add(row);
        }

        private MrpProductionSuggestion first()
        {
            return rows.get(0);
        }

        private BigDecimal totalQty()
        {
            BigDecimal total = ZERO_QTY;
            for (MrpProductionSuggestion row : rows)
            {
                total = total.add(scale(row.getSuggestedQty()));
            }
            return total;
        }

        private LocalDate earliestRequiredDate()
        {
            return rows.stream().map(MrpProductionSuggestion::getRequiredDate).filter(Objects::nonNull)
                    .min(LocalDate::compareTo).orElse(null);
        }

        private LocalDate latestRequiredDate()
        {
            return rows.stream().map(MrpProductionSuggestion::getRequiredDate).filter(Objects::nonNull)
                    .max(LocalDate::compareTo).orElse(LocalDate.now());
        }

        private int maxLeadTimeDays()
        {
            return rows.stream().map(MrpProductionSuggestion::getLeadTimeDays).filter(Objects::nonNull)
                    .max(Integer::compareTo).orElse(DEFAULT_LEAD_TIME_DAYS);
        }

        /** 车间取组内首个有车间的根工单快照，取不到则留空由计划员补录 */
        private Long workshopSiteId(Map<Long, ProductionOrder> rootById)
        {
            for (MrpProductionSuggestion row : rows)
            {
                ProductionOrder root = row.getRootMoId() == null ? null : rootById.get(row.getRootMoId());
                if (root != null && root.getWorkshopSiteId() != null)
                {
                    return root.getWorkshopSiteId();
                }
            }
            return null;
        }
    }
}
