package com.bory.pmc.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.pmc.domain.KitCheck;
import com.bory.pmc.domain.KitCheckLine;
import com.bory.pmc.domain.vo.KitCheckLineVO;
import com.bory.pmc.domain.vo.KitCheckVO;
import com.bory.pmc.domain.vo.KitRunResultVO;
import com.bory.pmc.mapper.KitCheckLineMapper;
import com.bory.pmc.mapper.KitCheckMapper;
import com.bory.pmc.mapper.KitSourceMapper;
import com.bory.pmc.service.IKitCheckService;
import com.bory.pmc.service.engine.SupplyPool;
import com.bory.pmc.service.engine.SupplyPoolBuilder;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionOrderMaterial;
import com.bory.system.service.IBusinessCodeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * PMC 多工单按优先级模拟齐套实现
 * <p>
 * 为什么这样判定齐套：某工单某用料行只有在「按供应可信顺序（现货在前、在途按到货日升序）
 * 能吃满待领量，且吃到的每份供应到货日 ≤ 工单计划完工日」时才算齐套（KITTING）；
 * 晚到供应对本期需求无效，与 MRP 净需求的交期口径一致。多工单共用同一个
 * {@link SupplyPool}，按优先级顺序（priority 升序 → plan_end_date 升序 → id）逐单逐行
 * allocate，后排工单只能吃前排剩量——顺序调用有状态池子本身就实现了优先级抢占，
 * 不需要额外的抢料算法。
 * </p>
 * <p>
 * 模拟不锁料：全过程只读 production / inv / purchase / os 业务表，
 * 供应池是内存对象用完即弃，绝不写 inv_reservation / inv_balance，也不改工单状态；
 * 结果只是「照当前能动的料谁能齐套」的执行层评估，下达锁料仍是 production 的职责。
 * 与 MRP 缺料的关系：mrp_shortage 是计划层净缺口（该补多少料），本表是执行层
 * 按单分配结果（先给谁），两者分表各自成立，不做合并。
 * </p>
 * <p>
 * 失败留痕的事务编排（参考 MrpRunRecorder 的思路但更轻）：头表在编排层先用独立事务
 * 提交（RUNNING），模拟主体+明细+终态回写是第二个事务。这样模拟主体异常回滚后，
 * FAILED 终态仍能在第三个独立事务里写进去——不存在「FAILED 只有异常被吞才写得进」的
 * 局限。不用 REQUIRES_NEW 独立 bean 是因为本切片没有跨事务持锁需求，
 * TransactionTemplate 三段落即可达成同等留痕能力。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class KitCheckServiceImpl implements IKitCheckService
{
    private static final Logger log = LoggerFactory.getLogger(KitCheckServiceImpl.class);

    /** 编码中心规则：齐套检查单号（KIT-YYYYMM-XXXXX） */
    private static final String RULE_KIT_CHECK = "PMC_KIT_CHECK";

    /** 检查类型：模拟齐套 / 下达复核（只圈草稿工单；下达动作仍属生产模块） */
    private static final String CHECK_TYPE_SIMULATION = "SIMULATION";
    private static final String CHECK_TYPE_RELEASE = "RELEASE";
    private static final Set<String> CHECK_TYPES = Set.of(CHECK_TYPE_SIMULATION, CHECK_TYPE_RELEASE);

    /** 检查状态 */
    private static final String STATUS_RUNNING = "RUNNING";
    private static final String STATUS_COMPLETED = "COMPLETED";
    private static final String STATUS_FAILED = "FAILED";

    /** 检查范围（字典 erp_pmc_kit_scope） */
    private static final Set<String> SCOPE_TYPES = Set.of("ALL", "SITE", "SCHEDULE");

    /** 明细行状态（字典 erp_pmc_kit_line_status） */
    private static final String LINE_KITTING = "KITTING";
    private static final String LINE_SHORTAGE = "SHORTAGE";

    /** IN 查询每批工单数（与 MRP/供应池同值） */
    private static final int IN_BATCH = 500;

    /** error_message 列宽 */
    private static final int ERROR_MESSAGE_LIMIT = 1000;

    /** line.remark 列宽（供应来源摘要，超出截断） */
    private static final int LINE_REMARK_LIMIT = 500;

    /** 供应来源编码 → 中文名（remark 摘要只存编码，还原 items 时补描述） */
    private static final Map<String, String> SOURCE_LABELS = Map.of(
            SupplyPoolBuilder.TYPE_STOCK, "库存可用量",
            SupplyPoolBuilder.TYPE_RESERVATION, "工单已锁定预占",
            SupplyPoolBuilder.TYPE_PO, "在途采购",
            SupplyPoolBuilder.TYPE_OS, "委外在途",
            SupplyPoolBuilder.TYPE_WORK_ORDER, "在制工单产出",
            SupplyPoolBuilder.TYPE_MPS, "已占 MPS 量");

    @Autowired
    private KitCheckMapper kitCheckMapper;

    @Autowired
    private KitCheckLineMapper kitCheckLineMapper;

    @Autowired
    private KitSourceMapper kitSourceMapper;

    @Autowired
    private SupplyPoolBuilder poolBuilder;

    @Autowired
    private IBusinessCodeService businessCodeService;

    private final TransactionTemplate txTemplate;

    @Autowired
    public KitCheckServiceImpl(PlatformTransactionManager transactionManager)
    {
        this.txTemplate = new TransactionTemplate(transactionManager);
        this.txTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
    }

    /**
     * {@inheritDoc}
     * <p>
     * 编排为三个独立提交段：① 发号并插入 RUNNING 头表（先提交，保证后续无论成败都有单可查）；
     * ② 检查主体（圈单 → 装池 → 按序分配 → 插明细 → 回写 COMPLETED 汇总），整体一个事务，
     * 中途失败明细不落库；③ 失败时另起事务写 FAILED + 原因（≤1000 字符）后对外抛异常。
     * 校验失败在 ① 之前抛出，不消耗单号也不留空单。RELEASE 只圈草稿工单，其余编排与模拟一致。
     * </p>
     */
    @Override
    public KitRunResultVO run(String scopeType, Long scopeRefId, String checkType, String operator)
    {
        String type = StringUtils.hasText(checkType) ? checkType.trim().toUpperCase() : CHECK_TYPE_SIMULATION;
        if (!CHECK_TYPES.contains(type))
        {
            throw new ServiceException("检查类型只能是 SIMULATION/RELEASE");
        }
        String scope = StringUtils.hasText(scopeType) ? scopeType.trim().toUpperCase() : "ALL";
        if (!SCOPE_TYPES.contains(scope))
        {
            throw new ServiceException("检查范围只能是 ALL/SITE/SCHEDULE");
        }
        if (!"ALL".equals(scope) && scopeRefId == null)
        {
            throw new ServiceException("SITE/SCHEDULE 范围必须指定范围引用ID");
        }
        String scopeRefNo = null;
        if (!"ALL".equals(scope))
        {
            scopeRefNo = kitSourceMapper.selectScopeRefNo(scope, scopeRefId);
            if (!StringUtils.hasText(scopeRefNo))
            {
                throw new ServiceException("SCHEDULE".equals(scope)
                        ? "排程计划不存在或已删除，不能执行齐套检查" : "车间地点不存在或已删除，不能执行齐套检查");
            }
        }

        KitCheck header = new KitCheck();
        header.setCheckNo(businessCodeService.generate(RULE_KIT_CHECK));
        header.setCheckType(type);
        header.setScopeType(scope);
        header.setScopeRefId("ALL".equals(scope) ? null : scopeRefId);
        header.setScopeRefNo(scopeRefNo);
        header.setOrderCount(0);
        header.setKittedCount(0);
        header.setShortageCount(0);
        header.setShortageMaterialCount(0);
        header.setCheckTime(LocalDateTime.now());
        header.setStatus(STATUS_RUNNING);
        header.setDelFlag("0");
        header.setCreateBy(operator);
        header.setUpdateBy(operator);
        txTemplate.executeWithoutResult(status -> kitCheckMapper.insert(header));

        try
        {
            return txTemplate.execute(status -> simulateAndPersist(header, operator));
        }
        catch (RuntimeException e)
        {
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            txTemplate.executeWithoutResult(status -> {
                KitCheck fail = new KitCheck();
                fail.setId(header.getId());
                fail.setStatus(STATUS_FAILED);
                fail.setErrorMessage(truncate(message, ERROR_MESSAGE_LIMIT));
                fail.setUpdateBy(operator);
                kitCheckMapper.updateById(fail);
            });
            throw new ServiceException((CHECK_TYPE_RELEASE.equals(type) ? "下达复核执行失败：" : "齐套模拟执行失败：")
                    + truncate(message, 200));
        }
    }

    /** 模拟主体：与明细落库同事务，任何异常由编排段收尾为 FAILED */
    private KitRunResultVO simulateAndPersist(KitCheck header, String operator)
    {
        boolean release = CHECK_TYPE_RELEASE.equals(header.getCheckType());
        List<ProductionOrder> orders =
                kitSourceMapper.selectKitTargetOrders(header.getScopeType(), header.getScopeRefId(), release);
        // 用料行按工单批量取（每批 500），再按查询顺序（优先级）分组回排
        Map<Long, List<ProductionOrderMaterial>> linesByMo = loadMaterialLines(orders);

        Set<Long> materialIds = new HashSet<>();
        linesByMo.values().forEach(list -> list.forEach(line -> materialIds.add(line.getMaterialId())));
        SupplyPool pool = poolBuilder.load(materialIds, null);

        int lineNo = 0;
        int kittedOrders = 0;
        int shortageOrders = 0;
        Set<Long> shortageMaterials = new HashSet<>();
        int totalLines = 0;
        for (ProductionOrder order : orders)
        {
            List<ProductionOrderMaterial> lines =
                    linesByMo.getOrDefault(order.getId(), List.of());
            boolean orderShortage = false;
            for (ProductionOrderMaterial line : lines)
            {
                lineNo += 10;
                totalLines++;
                BigDecimal pending = scale6(line.getUnissuedQty() == null
                        ? line.getRequiredQty() : line.getUnissuedQty());
                // 待领为负（超发）视作 0 需求：齐套只回答「还缺不缺」，不表达反向占用
                BigDecimal required = pending.max(BigDecimal.ZERO);
                // 有状态扣减：只吃到货日 ≤ 需求日（工单计划完工日）的量，前排工单已吃掉的不会重复给
                SupplyPool.Allocation allocation =
                        pool.allocate(line.getMaterialId(), required, order.getPlanEndDate());
                BigDecimal shortage = allocation.shortageQty().max(BigDecimal.ZERO);
                LocalDate earliestCoverDate = shortage.signum() > 0
                        ? pool.earliestCoverDate(line.getMaterialId(), shortage) : null;

                KitCheckLine entity = new KitCheckLine();
                entity.setCheckId(header.getId());
                entity.setLineNo(lineNo);
                entity.setProductionOrderId(order.getId());
                entity.setProductionOrderNo(order.getMoNo());
                entity.setMoMaterialId(line.getId());
                entity.setMaterialId(line.getMaterialId());
                entity.setMaterialCode(line.getMaterialCode());
                entity.setMaterialName(line.getMaterialName());
                entity.setBaseUnitId(line.getBaseUnitId());
                entity.setBaseUom(line.getBaseUom());
                entity.setRequiredQty(required);
                entity.setAllocatedQty(allocation.allocatedQty());
                entity.setShortageQty(shortage);
                entity.setRequiredDate(order.getPlanEndDate());
                entity.setLineStatus(shortage.signum() > 0 ? LINE_SHORTAGE : LINE_KITTING);
                entity.setRemark(truncate(buildSourceRemark(allocation.items(),
                        shortage.signum() > 0, earliestCoverDate), LINE_REMARK_LIMIT));
                entity.setDelFlag("0");
                entity.setCreateBy(operator);
                entity.setUpdateBy(operator);
                kitCheckLineMapper.insert(entity);

                if (shortage.signum() > 0)
                {
                    orderShortage = true;
                    shortageMaterials.add(line.getMaterialId());
                }
            }
            if (orderShortage)
            {
                shortageOrders++;
            }
            else
            {
                kittedOrders++;
            }
        }

        KitCheck done = new KitCheck();
        done.setId(header.getId());
        done.setOrderCount(orders.size());
        done.setKittedCount(kittedOrders);
        done.setShortageCount(shortageOrders);
        done.setShortageMaterialCount(shortageMaterials.size());
        done.setStatus(STATUS_COMPLETED);
        done.setUpdateBy(operator);
        kitCheckMapper.updateById(done);

        KitRunResultVO result = new KitRunResultVO();
        result.setCheckId(header.getId());
        result.setCheckNo(header.getCheckNo());
        result.setCheckType(header.getCheckType());
        result.setScopeType(header.getScopeType());
        result.setScopeRefNo(header.getScopeRefNo());
        result.setOrderCount(orders.size());
        result.setKittedCount(kittedOrders);
        result.setShortageCount(shortageOrders);
        result.setShortageMaterialCount(shortageMaterials.size());
        result.setLineCount(totalLines);
        return result;
    }

    /** 按 500 一批取全部工单用料行，按 mo_id 分组（SQL 已按 mo_id/line_no/id 排好） */
    private Map<Long, List<ProductionOrderMaterial>> loadMaterialLines(List<ProductionOrder> orders)
    {
        Map<Long, List<ProductionOrderMaterial>> grouped = new LinkedHashMap<>();
        List<Long> moIds = orders.stream().map(ProductionOrder::getId).filter(java.util.Objects::nonNull).toList();
        for (int i = 0; i < moIds.size(); i += IN_BATCH)
        {
            List<Long> batch = moIds.subList(i, Math.min(i + IN_BATCH, moIds.size()));
            for (ProductionOrderMaterial line : kitSourceMapper.selectKitMaterialLines(batch))
            {
                grouped.computeIfAbsent(line.getMoId(), k -> new ArrayList<>()).add(line);
            }
        }
        return grouped;
    }

    /**
     * 供应来源摘要写入 line.remark（表无来源构成列，跑单时的池内快照不落第二张表）：
     * {@code SRC=STOCK:6.000000,PO:4.000000@2026-12-20;ECD=2026-12-28}。
     * 缺料行必带 ECD 段：ECD=日期 为预计齐套日（按当时池内剩余供应推算，
     * 未给后排低优先级工单留量，偏乐观），ECD=NONE 表示等待也无法补齐。
     * 明细接口按此格式还原 items 与 earliestCoverDate，500 字符截断时残缺段跳过。
     */
    private String buildSourceRemark(List<SupplyPool.Item> items, boolean shortage,
            LocalDate earliestCoverDate)
    {
        StringBuilder sb = new StringBuilder("SRC=");
        if (items == null || items.isEmpty())
        {
            sb.append('-');
        }
        else
        {
            for (int i = 0; i < items.size(); i++)
            {
                SupplyPool.Item item = items.get(i);
                if (i > 0)
                {
                    sb.append(',');
                }
                sb.append(item.sourceType()).append(':').append(item.qty().toPlainString());
                if (item.availableDate() != null)
                {
                    sb.append('@').append(item.availableDate());
                }
            }
        }
        if (shortage)
        {
            sb.append(";ECD=").append(earliestCoverDate == null ? "NONE" : earliestCoverDate);
        }
        return sb.toString();
    }

    @Override
    public IPage<KitCheckVO> selectCheckPage(Page<KitCheck> page, String checkNo, String status,
            String beginTime, String endTime)
    {
        LambdaQueryWrapper<KitCheck> wrapper = new LambdaQueryWrapper<KitCheck>()
                .like(StringUtils.hasText(checkNo), KitCheck::getCheckNo, checkNo)
                .eq(StringUtils.hasText(status), KitCheck::getStatus, status)
                .ge(StringUtils.hasText(beginTime), KitCheck::getCheckTime, parseDay(beginTime, true))
                .le(StringUtils.hasText(endTime), KitCheck::getCheckTime, parseDay(endTime, false))
                .orderByDesc(KitCheck::getCheckTime, KitCheck::getId);
        IPage<KitCheck> pageResult = kitCheckMapper.selectPage(page, wrapper);
        Page<KitCheckVO> voPage =
                new Page<>(pageResult.getCurrent(), pageResult.getSize(), pageResult.getTotal());
        List<KitCheckVO> records = new ArrayList<>();
        for (KitCheck check : pageResult.getRecords())
        {
            records.add(toVo(check, false));
        }
        voPage.setRecords(records);
        return voPage;
    }

    @Override
    public KitCheckVO selectCheckById(Long id)
    {
        KitCheck check = requireCheck(id);
        return toVo(check, true);
    }

    @Override
    @Transactional(readOnly = true, rollbackFor = Exception.class)
    public IPage<KitCheckLineVO> selectLinePage(Page<KitCheckLine> page, Long checkId,
            String lineStatus, String materialKeyword)
    {
        requireCheck(checkId);
        LambdaQueryWrapper<KitCheckLine> wrapper = new LambdaQueryWrapper<KitCheckLine>()
                .eq(KitCheckLine::getCheckId, checkId)
                .eq(StringUtils.hasText(lineStatus), KitCheckLine::getLineStatus, lineStatus)
                .and(StringUtils.hasText(materialKeyword), w -> w
                        .like(KitCheckLine::getMaterialCode, materialKeyword).or()
                        .like(KitCheckLine::getMaterialName, materialKeyword))
                .orderByAsc(KitCheckLine::getLineNo);
        IPage<KitCheckLine> pageResult = kitCheckLineMapper.selectPage(page, wrapper);
        Page<KitCheckLineVO> voPage =
                new Page<>(pageResult.getCurrent(), pageResult.getSize(), pageResult.getTotal());
        List<KitCheckLineVO> records = new ArrayList<>();
        for (KitCheckLine line : pageResult.getRecords())
        {
            records.add(toLineVo(line));
        }
        voPage.setRecords(records);
        return voPage;
    }

    private KitCheck requireCheck(Long id)
    {
        KitCheck check = id == null ? null : kitCheckMapper.selectById(id);
        if (check == null)
        {
            throw new ServiceException("齐套检查单不存在或已删除");
        }
        return check;
    }

    private KitCheckVO toVo(KitCheck check, boolean withLineStats)
    {
        KitCheckVO vo = new KitCheckVO();
        vo.setId(check.getId());
        vo.setCheckNo(check.getCheckNo());
        vo.setCheckType(check.getCheckType());
        vo.setScopeType(check.getScopeType());
        vo.setScopeRefId(check.getScopeRefId());
        vo.setScopeRefNo(check.getScopeRefNo());
        vo.setOrderCount(check.getOrderCount());
        vo.setKittedCount(check.getKittedCount());
        vo.setShortageCount(check.getShortageCount());
        vo.setShortageMaterialCount(check.getShortageMaterialCount());
        vo.setCheckTime(check.getCheckTime());
        vo.setStatus(check.getStatus());
        vo.setErrorMessage(check.getErrorMessage());
        vo.setRemark(check.getRemark());
        vo.setCreateBy(check.getCreateBy());
        if (check.getGmtCreate() != null)
        {
            vo.setGmtCreate(LocalDateTime.ofInstant(check.getGmtCreate().toInstant(),
                    java.time.ZoneId.systemDefault()));
        }
        if (withLineStats)
        {
            vo.setTotalLineCount(Math.toIntExact(kitCheckLineMapper.selectCount(
                    new LambdaQueryWrapper<KitCheckLine>().eq(KitCheckLine::getCheckId, check.getId()))));
            vo.setShortageLineCount(Math.toIntExact(kitCheckLineMapper.selectCount(
                    new LambdaQueryWrapper<KitCheckLine>()
                            .eq(KitCheckLine::getCheckId, check.getId())
                            .eq(KitCheckLine::getLineStatus, LINE_SHORTAGE))));
        }
        return vo;
    }

    /** 明细行转 VO，并从 remark 摘要还原供应来源 items 与预计齐套日 */
    private KitCheckLineVO toLineVo(KitCheckLine line)
    {
        KitCheckLineVO vo = new KitCheckLineVO();
        vo.setId(line.getId());
        vo.setCheckId(line.getCheckId());
        vo.setLineNo(line.getLineNo());
        vo.setProductionOrderId(line.getProductionOrderId());
        vo.setProductionOrderNo(line.getProductionOrderNo());
        vo.setMoMaterialId(line.getMoMaterialId());
        vo.setMaterialId(line.getMaterialId());
        vo.setMaterialCode(line.getMaterialCode());
        vo.setMaterialName(line.getMaterialName());
        vo.setBaseUnitId(line.getBaseUnitId());
        vo.setBaseUom(line.getBaseUom());
        vo.setRequiredQty(line.getRequiredQty());
        vo.setAllocatedQty(line.getAllocatedQty());
        vo.setShortageQty(line.getShortageQty());
        vo.setRequiredDate(line.getRequiredDate());
        vo.setLineStatus(line.getLineStatus());
        vo.setRemark(line.getRemark());
        parseSourceRemark(line.getRemark(), vo);
        return vo;
    }

    /** buildSourceRemark 的逆操作；被截断产生的残缺段直接跳过，不影响其余段还原 */
    private void parseSourceRemark(String remark, KitCheckLineVO vo)
    {
        if (!StringUtils.hasText(remark) || !remark.startsWith("SRC="))
        {
            return;
        }
        int ecdAt = remark.indexOf(";ECD=");
        String srcPart = ecdAt < 0 ? remark.substring(4) : remark.substring(4, ecdAt);
        if (ecdAt >= 0)
        {
            String ecd = remark.substring(ecdAt + 5);
            if (!"NONE".equals(ecd))
            {
                try
                {
                    vo.setEarliestCoverDate(LocalDate.parse(ecd));
                }
                catch (RuntimeException e)
                {
                    // 截断残段：还原失败就只留原文 remark
                    log.warn("齐套来源备注最早覆盖日期解析失败，保留原文备注：remarkLength={}",
                            remark.length(), e);
                }
            }
        }
        List<SupplyPool.Item> items = new ArrayList<>();
        if (!"-".equals(srcPart))
        {
            for (String seg : srcPart.split(","))
            {
                int colon = seg.indexOf(':');
                if (colon <= 0)
                {
                    continue;
                }
                String type = seg.substring(0, colon);
                if (!SOURCE_LABELS.containsKey(type))
                {
                    continue;
                }
                String rest = seg.substring(colon + 1);
                int at = rest.indexOf('@');
                BigDecimal qty;
                LocalDate date = null;
                try
                {
                    qty = new BigDecimal(at < 0 ? rest : rest.substring(0, at));
                    if (at >= 0)
                    {
                        date = LocalDate.parse(rest.substring(at + 1));
                    }
                }
                catch (RuntimeException e)
                {
                    log.warn("齐套来源备注供应段解析失败，跳过该段：remarkLength={}, sourceType={}",
                            remark.length(), type, e);
                    continue;
                }
                items.add(new SupplyPool.Item(type, SOURCE_LABELS.get(type), date, qty));
            }
        }
        vo.setItems(items);
    }

    /** yyyy-MM-dd 时间过滤参数 → 检查时点边界（起点取当日 00:00，终点取当日 23:59:59） */
    private static LocalDateTime parseDay(String text, boolean startOfDay)
    {
        if (!StringUtils.hasText(text))
        {
            return null;
        }
        LocalDate day;
        try
        {
            String trimmed = text.trim();
            day = LocalDate.parse(trimmed.substring(0, Math.min(10, trimmed.length())));
        }
        catch (RuntimeException e)
        {
            throw new ServiceException("时间过滤格式应为 yyyy-MM-dd");
        }
        return startOfDay ? day.atStartOfDay() : day.atTime(23, 59, 59);
    }

    private static BigDecimal scale6(BigDecimal qty)
    {
        return qty == null ? BigDecimal.ZERO : qty.setScale(6, RoundingMode.HALF_UP);
    }

    private static String truncate(String text, int limit)
    {
        if (text == null)
        {
            return null;
        }
        return text.length() <= limit ? text : text.substring(0, limit);
    }
}
