package com.bory.eam.mold.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.material.domain.Material;
import com.bory.material.mapper.MaterialMapper;
import com.bory.system.service.IBusinessCodeService;
import com.bory.eam.mold.domain.Mold;
import com.bory.eam.mold.domain.MoldLifeRecord;
import com.bory.eam.mold.domain.MoldProduct;
import com.bory.eam.mold.domain.MoldTypeConfig;
import com.bory.eam.mold.domain.MoldUsage;
import com.bory.eam.mold.domain.dto.FinishUsageDTO;
import com.bory.eam.mold.domain.dto.MoldUsageQuery;
import com.bory.eam.mold.domain.dto.StartUsageDTO;
import com.bory.eam.mold.domain.vo.MoldProductionOrderView;
import com.bory.eam.mold.domain.vo.MoldUsageVO;
import com.bory.eam.mold.enums.MoldStatusEnum;
import com.bory.eam.mold.enums.UsageStatusEnum;
import com.bory.eam.mold.enums.UsageTypeEnum;
import com.bory.eam.mold.mapper.MoldLifeRecordMapper;
import com.bory.eam.mold.mapper.MoldMapper;
import com.bory.eam.mold.mapper.MoldProductMapper;
import com.bory.eam.mold.mapper.MoldUsageMapper;
import com.bory.eam.mold.service.IMoldMaintenanceHook;
import com.bory.eam.mold.service.IMoldProductionQueryPort;
import com.bory.eam.mold.service.IMoldStateService;
import com.bory.eam.mold.service.IMoldTypeConfigService;
import com.bory.eam.mold.service.IMoldUsageService;
import com.bory.eam.mold.support.MoldLifeLevels;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 生产使用实现（design §5.1 上模 / §5.2 下模 / §6.2 先锁后判 / §6.5 下模幂等）
 * <p>
 * 上模固定顺序「锁 mold → 判 enabled/AVAILABLE → 查 USING → 判适用产品有效期 →
 * 判工单 → 算基线 → 发号插入 → changeStatus(IN_USE)」。适用产品校验口径：
 * 模具存在启用配置时，必须精确命中 (material_id, bom_id) 且当天落在
 * [effective_date, expiry_date]（空表示该端不限）；无任何启用配置则放行并在
 * remark 标记「未配置适用产品」，与设计 §5.1 第 4 步一致。
 * </p>
 * <p>
 * 下模固定锁序「mold → usage」：COUNTER 按读数差、OUTPUT_QTY 按报工基线差
 * 结算，写 USAGE:&lt;usageId&gt; 台账后在同一事务内更新模具寿命与状态；入口见
 * COMPLETED 直接幂等返回，不重复扣减（§6.5）。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@Service
public class MoldUsageServiceImpl implements IMoldUsageService
{
    private static final Logger log = LoggerFactory.getLogger(MoldUsageServiceImpl.class);

    /** 字典 erp_mold_life_method：模次计量 */
    private static final String LIFE_COUNTER = "COUNTER";

    /** 字典 erp_mold_life_method：产量计量 */
    private static final String LIFE_OUTPUT_QTY = "OUTPUT_QTY";

    /** 使用类型：生产（工单终态自动下模只按 PRODUCTION 结算，试模/调机不受工单联动） */
    private static final String USAGE_TYPE_PRODUCTION = "PRODUCTION";

    /** 可上模的模具状态 */
    private static final String MOLD_AVAILABLE = "AVAILABLE";

    /**
     * 可上模的工单状态（字典 erp_mo_status）。设计 §5.1 简写为 PARTIAL，
     * 生产模块实际取值为 PARTIAL_COMPLETED，以库内字典为准。
     */
    private static final Set<String> STARTABLE_MO_STATUSES =
            Set.of("RELEASED", "IN_PROGRESS", "PARTIAL_COMPLETED");

    /** 状态日志与台账来源：生产使用 */
    private static final String SOURCE_USAGE = "USAGE";

    /** 台账变动类型：下模扣减 */
    private static final String CHANGE_TYPE_USAGE = "USAGE";

    /** 已冲销的使用记录不允许再次下模（§6.5） */
    private static final String MSG_USAGE_CANCELLED = "该使用记录已冲销，不能下模";

    /** 编码规则：模具使用单（前缀 MU） */
    private static final String RULE_MOLD_USAGE = "MOLD_USAGE";

    /** 无适用产品配置时写入 remark 的标记（design §5.1 第 4 步） */
    private static final String REMARK_NO_PRODUCT_CONFIG = "未配置适用产品";

    /** 上模占用的兜底提示（预检被并发穿透时由 uk_mold_active 拦截） */
    private static final String MSG_MOLD_OCCUPIED = "该模具已被上模占用";

    @Autowired
    private MoldMapper moldMapper;

    @Autowired
    private MoldUsageMapper moldUsageMapper;

    @Autowired
    private MoldProductMapper moldProductMapper;

    @Autowired
    private MaterialMapper materialMapper;

    /** 生产工单/报工只读查询端口（实现位于 bory-production，避免 asset → production 模块环） */
    @Autowired
    private IMoldProductionQueryPort productionQueryPort;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private IMoldStateService moldStateService;

    @Autowired
    private MoldLifeRecordMapper moldLifeRecordMapper;

    @Autowired
    private IMoldTypeConfigService moldTypeConfigService;

    /** 下模提交后的保养检查钩子；009 之前无实现，保持空集合（required=false 缺省时不会覆盖默认值） */
    @Autowired(required = false)
    private List<IMoldMaintenanceHook> maintenanceHooks = List.of();

    @Override
    public IPage<MoldUsageVO> selectUsagePage(Page<MoldUsage> page, MoldUsageQuery query)
    {
        LambdaQueryWrapper<MoldUsage> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            if (StringUtils.isNotEmpty(query.getUsageNo()))
            {
                wrapper.like(MoldUsage::getUsageNo, query.getUsageNo().trim());
            }
            if (query.getMoldId() != null)
            {
                wrapper.eq(MoldUsage::getMoldId, query.getMoldId());
            }
            if (StringUtils.isNotEmpty(query.getUsageType()))
            {
                wrapper.eq(MoldUsage::getUsageType, query.getUsageType().trim());
            }
            if (StringUtils.isNotEmpty(query.getStatus()))
            {
                wrapper.eq(MoldUsage::getStatus, query.getStatus().trim());
            }
            if (query.getProductionOrderId() != null)
            {
                wrapper.eq(MoldUsage::getProductionOrderId, query.getProductionOrderId());
            }
        }
        wrapper.orderByDesc(MoldUsage::getStartTime).orderByDesc(MoldUsage::getId);
        IPage<MoldUsage> result = moldUsageMapper.selectPage(page, wrapper);
        Map<Long, Mold> molds = loadMoldBrief(result.getRecords());
        Map<Long, Material> materials = loadMaterialBrief(result.getRecords());
        Map<Long, String> orderNos = loadOrderNos(result.getRecords());
        return result.convert(usage -> toUsageVo(usage, molds, materials, orderNos));
    }

    @Override
    public MoldUsageVO selectUsageById(Long id)
    {
        MoldUsage usage = moldUsageMapper.selectById(id);
        if (usage == null)
        {
            throw new ServiceException("使用记录不存在或已删除：" + id);
        }
        List<MoldUsage> single = List.of(usage);
        MoldUsageVO vo = toUsageVo(usage, loadMoldBrief(single), loadMaterialBrief(single),
                loadOrderNos(single));
        // 未下模的产量计量记录：autoOutputQty 返回按当前报工实时计算的预览值，供弹窗展示「系统自动值」
        if (UsageStatusEnum.USING.name().equals(usage.getStatus())
                && LIFE_OUTPUT_QTY.equals(usage.getLifeMethod()))
        {
            vo.setAutoOutputQty(previewAutoOutputQty(usage));
        }
        return vo;
    }

    @Override
    public MoldUsage selectOpenUsageByMold(Long moldId)
    {
        if (moldId == null)
        {
            return null;
        }
        // uk_mold_active 保证 USING 至多一条；只读不锁，占用串行化仍由上模入口负责
        return moldUsageMapper.selectOne(new LambdaQueryWrapper<MoldUsage>()
                .eq(MoldUsage::getMoldId, moldId)
                .eq(MoldUsage::getStatus, UsageStatusEnum.USING.name())
                .orderByDesc(MoldUsage::getId)
                .last("limit 1"));
    }

    @Override
    public List<MoldUsage> selectOpenProductionsByOrder(Long productionOrderId)
    {
        if (productionOrderId == null)
        {
            return List.of();
        }
        return moldUsageMapper.selectList(new LambdaQueryWrapper<MoldUsage>()
                .eq(MoldUsage::getProductionOrderId, productionOrderId)
                .eq(MoldUsage::getUsageType, USAGE_TYPE_PRODUCTION)
                .eq(MoldUsage::getStatus, UsageStatusEnum.USING.name()));
    }

    /** 使用记录转 VO：行内补模具/物料/工单快照，前端不渲染雪花 ID */
    private static MoldUsageVO toUsageVo(MoldUsage usage, Map<Long, Mold> molds,
            Map<Long, Material> materials, Map<Long, String> orderNos)
    {
        MoldUsageVO vo = new MoldUsageVO();
        BeanUtils.copyProperties(usage, vo);
        Mold mold = usage.getMoldId() == null ? null : molds.get(usage.getMoldId());
        if (mold != null)
        {
            vo.setMoldCode(mold.getMoldCode());
            vo.setMoldName(mold.getMoldName());
        }
        Material material = usage.getMaterialId() == null ? null : materials.get(usage.getMaterialId());
        if (material != null)
        {
            vo.setMaterialCode(material.getMaterialCode());
            vo.setMaterialName(material.getMaterialName());
        }
        vo.setProductionOrderNo(usage.getProductionOrderId() == null ? null
                : orderNos.get(usage.getProductionOrderId()));
        return vo;
    }

    /** 批量带出本页模具编号/名称，避免逐行查主档 */
    private Map<Long, Mold> loadMoldBrief(List<MoldUsage> records)
    {
        List<Long> moldIds = records.stream()
                .map(MoldUsage::getMoldId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (moldIds.isEmpty())
        {
            return Map.of();
        }
        return moldMapper.selectBatchIds(moldIds).stream()
                .collect(Collectors.toMap(Mold::getId, Function.identity(), (left, right) -> left));
    }

    /** 批量带出本页产出物料编码/名称，避免前端直接渲染雪花 ID */
    private Map<Long, Material> loadMaterialBrief(List<MoldUsage> records)
    {
        List<Long> materialIds = records.stream()
                .map(MoldUsage::getMaterialId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (materialIds.isEmpty())
        {
            return Map.of();
        }
        return materialMapper.selectBatchIds(materialIds).stream()
                .collect(Collectors.toMap(Material::getId, Function.identity(), (left, right) -> left));
    }

    /** 批量带出本页工单号，避免前端直接渲染雪花 ID；TRIAL/DEBUG 无工单自然缺失 */
    private Map<Long, String> loadOrderNos(List<MoldUsage> records)
    {
        List<Long> orderIds = records.stream()
                .map(MoldUsage::getProductionOrderId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (orderIds.isEmpty())
        {
            return Map.of();
        }
        return productionQueryPort.selectOrderNos(orderIds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long startUsage(StartUsageDTO dto, String operator)
    {
        String usageType = normalizeUsageType(dto.getUsageType());

        // 1. 锁模具：先锁后判（§6.2），并发上模在这里串行化
        Mold mold = moldMapper.selectByIdForUpdate(dto.getMoldId());
        if (mold == null)
        {
            throw new ServiceException("模具不存在或已删除：" + dto.getMoldId());
        }
        // 2. 启用与状态
        if (mold.getEnabled() == null || mold.getEnabled() != 1)
        {
            throw new ServiceException("模具已停用，不允许上模：" + mold.getMoldCode());
        }
        if (!MOLD_AVAILABLE.equals(mold.getStatus()))
        {
            throw new ServiceException("模具当前状态为「" + MoldStatusEnum.labelOf(mold.getStatus())
                    + "」，只有可用状态才能上模");
        }
        // 3. 已占用预检（库端 uk_mold_active 是最后一道闸门）
        if (moldMapper.countActiveUsage(mold.getId()) > 0)
        {
            throw new ServiceException("该模具已有进行中的上模记录，请先下模");
        }
        // 4. 适用产品：启用配置必须命中 (物料+BOM) 且在有效期内
        String noProductConfigRemark = validateApplicableProduct(mold, dto, LocalDate.now());
        // 5. 生产工单校验；6. TRIAL/DEBUG 不校验工单
        MoldProductionOrderView order = null;
        if (UsageTypeEnum.PRODUCTION.name().equals(usageType))
        {
            order = requireStartedOrder(dto.getProductionOrderId(), dto.getMaterialId());
        }
        // 7. 计数器/产量基线
        String lifeMethod = requireLifeMethod(mold);
        BigDecimal startCounter = resolveStartCounter(lifeMethod, dto.getStartCounter());
        BigDecimal startBaseline = resolveStartBaseline(lifeMethod, usageType, order);

        // 8. 组装并插入使用记录
        MoldUsage usage = new MoldUsage();
        usage.setUsageType(usageType);
        usage.setMoldId(mold.getId());
        usage.setMaterialId(dto.getMaterialId());
        usage.setBomId(dto.getBomId());
        usage.setProductionOrderId(dto.getProductionOrderId());
        usage.setOperationSeq(dto.getOperationSeq());
        usage.setEquipmentCode(dto.getEquipmentCode());
        usage.setEquipmentName(dto.getEquipmentName());
        usage.setOperatorId(currentUserIdQuietly());
        usage.setOperatorName(operator);
        usage.setLifeMethod(lifeMethod);
        usage.setStartTime(LocalDateTime.now());
        usage.setStartCounter(startCounter);
        usage.setStartBaselineQty(startBaseline);
        usage.setAutoOutputQty(BigDecimal.ZERO);
        usage.setOutputQty(BigDecimal.ZERO);
        usage.setQualifiedQty(BigDecimal.ZERO);
        usage.setScrapQty(BigDecimal.ZERO);
        usage.setActualCycles(BigDecimal.ZERO);
        usage.setLifeConsumption(BigDecimal.ZERO);
        usage.setStatus(UsageStatusEnum.USING.name());
        usage.setRemark(mergeRemark(dto.getRemark(), noProductConfigRemark));
        usage.setCreateBy(operator);
        usage.setUpdateBy(operator);
        usage.setUsageNo(businessCodeService.generate(RULE_MOLD_USAGE));

        try
        {
            moldUsageMapper.insert(usage);
        }
        catch (DuplicateKeyException e)
        {
            // 预检与 insert 之间的并发窗口：uk_mold_active 冲突不泄露 SQL 原文
            throw new ServiceException(MSG_MOLD_OCCUPIED);
        }

        // 9. 状态机唯一入口：IN_USE + 状态日志（source_type=USAGE）
        moldStateService.changeStatus(mold.getId(), MoldStatusEnum.IN_USE.name(), SOURCE_USAGE,
                usage.getId(), "上模登记：" + usage.getUsageNo(), operator);
        return usage.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MoldUsage finishUsage(FinishUsageDTO dto, String operator)
    {
        // 1. 入口读 usage（不加锁）：COMPLETED 幂等返回，CANCELLED 拒绝（§6.5）
        MoldUsage current = moldUsageMapper.selectById(dto.getUsageId());
        if (current == null)
        {
            throw new ServiceException("使用记录不存在或已删除：" + dto.getUsageId());
        }
        if (UsageStatusEnum.COMPLETED.name().equals(current.getStatus()))
        {
            return current;
        }
        if (UsageStatusEnum.CANCELLED.name().equals(current.getStatus()))
        {
            throw new ServiceException(MSG_USAGE_CANCELLED);
        }
        if (!UsageStatusEnum.USING.name().equals(current.getStatus()))
        {
            throw new ServiceException("使用记录当前状态为「" + UsageStatusEnum.labelOf(current.getStatus())
                    + "」，只有使用中的记录才能下模");
        }

        // 2. 锁序固定 mold → usage：并发重复提交在后到者的锁内看到 COMPLETED，走幂等返回
        Mold mold = moldMapper.selectByIdForUpdate(current.getMoldId());
        if (mold == null)
        {
            throw new ServiceException("模具不存在或已删除：" + current.getMoldId());
        }
        MoldUsage usage = moldUsageMapper.selectByIdForUpdate(dto.getUsageId());
        if (usage == null)
        {
            throw new ServiceException("使用记录不存在或已删除：" + dto.getUsageId());
        }
        if (UsageStatusEnum.COMPLETED.name().equals(usage.getStatus()))
        {
            return usage;
        }
        if (UsageStatusEnum.CANCELLED.name().equals(usage.getStatus()))
        {
            throw new ServiceException(MSG_USAGE_CANCELLED);
        }

        // 3. 双口径结算：COUNTER 读数差 / OUTPUT_QTY 报工基线差
        Settlement settlement = settle(usage, dto);

        // 4. 写 USAGE:<usageId> 台账；uk_life_idem 是最后一道闸门
        BigDecimal beforeLife = nullToZero(mold.getCurrentLife());
        BigDecimal afterLife = beforeLife.add(settlement.lifeConsumption());
        writeUsageLifeRecord(mold, usage, settlement, beforeLife, afterLife, operator);

        // 5. 更新模具寿命/剩余/比例/预警等级
        LifeSnapshot snapshot = updateMoldLife(mold, afterLife, operator);

        // 6. 达 design_life + life_release_qty 自动锁定，否则回到可用
        moldStateService.changeStatus(mold.getId(),
                snapshot.locked() ? MoldStatusEnum.LOCKED.name() : MoldStatusEnum.AVAILABLE.name(),
                SOURCE_USAGE, usage.getId(), "下模结算：" + usage.getUsageNo(), operator);

        // 7. usage → COMPLETED，回写读数/产量/快照
        applySettlement(usage, settlement, operator);
        moldUsageMapper.updateById(usage);

        // 8. 提交后触发一次保养检查（009 实现；异常只记日志，不影响结算结果）
        registerMaintenanceHook(mold.getId(), usage.getId(), operator);
        return usage;
    }

    /**
     * 按使用记录的快照计量方式结算本次寿命消耗。COUNTER 用结束-开始读数；
     * OUTPUT_QTY 用「当前工单累计报工 - 上模基线」，基线差为负时按 0 处理。
     * 产量确认值与自动值不一致时必须给修正原因（design §5.2 第 3 步）。
     */
    private Settlement settle(MoldUsage usage, FinishUsageDTO dto)
    {
        String lifeMethod = usage.getLifeMethod();
        if (LIFE_COUNTER.equals(lifeMethod))
        {
            if (dto.getEndCounter() == null)
            {
                throw new ServiceException("模次计量的模具下模时必须填写结束计数器读数");
            }
            BigDecimal start = nullToZero(usage.getStartCounter());
            BigDecimal end = dto.getEndCounter();
            if (end.signum() < 0)
            {
                throw new ServiceException("结束计数器读数不能为负");
            }
            if (end.compareTo(start) < 0)
            {
                throw new ServiceException("结束计数器读数（" + end.toPlainString()
                        + "）不能小于开始读数（" + start.toPlainString() + "）");
            }
            BigDecimal cycles = end.subtract(start);
            return new Settlement(cycles, cycles, BigDecimal.ZERO, BigDecimal.ZERO,
                    BigDecimal.ZERO, BigDecimal.ZERO, end, null);
        }
        if (LIFE_OUTPUT_QTY.equals(lifeMethod))
        {
            BigDecimal qualified = BigDecimal.ZERO;
            BigDecimal scrap = BigDecimal.ZERO;
            if (usage.getProductionOrderId() != null)
            {
                qualified = nullToZero(productionQueryPort.sumQualifiedQty(usage.getProductionOrderId()));
                scrap = nullToZero(productionQueryPort.sumScrapQty(usage.getProductionOrderId()));
            }
            BigDecimal auto = qualified.add(scrap).subtract(nullToZero(usage.getStartBaselineQty()));
            if (auto.signum() < 0)
            {
                // 基线差为负（如报工作废）按 0 处理，不允许负寿命
                auto = BigDecimal.ZERO;
            }
            BigDecimal confirmed = dto.getOutputQty() == null ? auto : dto.getOutputQty();
            if (confirmed.signum() < 0)
            {
                throw new ServiceException("车间确认产量不能为负");
            }
            String adjustReason = StringUtils.isEmpty(dto.getAdjustReason())
                    ? null : dto.getAdjustReason().trim();
            if (confirmed.compareTo(auto) != 0 && StringUtils.isEmpty(adjustReason))
            {
                throw new ServiceException("车间确认产量（" + confirmed.toPlainString()
                        + "）与系统自动值（" + auto.toPlainString() + "）不一致时必须填写修正原因");
            }
            return new Settlement(BigDecimal.ZERO, confirmed, auto, confirmed, qualified, scrap, null,
                    adjustReason);
        }
        throw new ServiceException("使用记录寿命方式异常：" + lifeMethod);
    }

    /** 下模扣减台账：idem_key=USAGE:&lt;usageId&gt;，change_qty=-life_consumption */
    private void writeUsageLifeRecord(Mold mold, MoldUsage usage, Settlement settlement,
            BigDecimal beforeLife, BigDecimal afterLife, String operator)
    {
        MoldLifeRecord record = new MoldLifeRecord();
        record.setMoldId(mold.getId());
        record.setUsageId(usage.getId());
        record.setIdemKey("USAGE:" + usage.getId());
        record.setChangeType(CHANGE_TYPE_USAGE);
        record.setSourceType(SOURCE_USAGE);
        record.setSourceRef(usage.getUsageNo());
        record.setChangeQty(settlement.lifeConsumption().negate());
        record.setBeforeLife(beforeLife);
        record.setAfterLife(afterLife);
        record.setLifeMethod(usage.getLifeMethod());
        record.setReason(settlement.adjustReason() == null
                ? "下模结算：" + usage.getUsageNo()
                : "下模结算：" + usage.getUsageNo() + "；修正原因：" + settlement.adjustReason());
        record.setOperatorId(currentUserIdQuietly());
        record.setCreateBy(operator);
        record.setCreateTime(new Date());
        try
        {
            moldLifeRecordMapper.insert(record);
        }
        catch (DuplicateKeyException e)
        {
            // 正常路径已被幂等分支拦下；仍撞 uk_life_idem 说明存在异常并发，不泄露 SQL 原文
            throw new ServiceException("该使用记录已结算，请勿重复下模");
        }
    }

    /**
     * 更新模具寿命列（design §5.2 第 5-6 步）：remaining_life 允许为负（表示超出的量），
     * life_rate 按累计寿命/设计寿命算百分比；预警等级取类型配置阈值，缺失时 70/85/95 兜底。
     */
    private LifeSnapshot updateMoldLife(Mold mold, BigDecimal afterLife, String operator)
    {
        BigDecimal designLife = mold.getDesignLife() == null ? BigDecimal.ZERO : mold.getDesignLife();
        BigDecimal releaseQty = nullToZero(mold.getLifeReleaseQty());
        BigDecimal remaining = designLife.subtract(afterLife);
        BigDecimal lifeRate = MoldLifeLevels.rate(afterLife, designLife);
        boolean locked = afterLife.compareTo(designLife.add(releaseQty)) >= 0;

        LambdaUpdateWrapper<Mold> update = new LambdaUpdateWrapper<Mold>()
                .eq(Mold::getId, mold.getId())
                .set(Mold::getCurrentLife, afterLife)
                .set(Mold::getRemainingLife, remaining)
                .set(Mold::getLifeRate, lifeRate)
                .set(Mold::getLifeWarningLevel, resolveWarningLevel(mold.getTypeCode(), lifeRate))
                .set(Mold::getUpdateBy, operator)
                .set(Mold::getGmtModified, new Date());
        moldMapper.update(null, update);
        return new LifeSnapshot(afterLife, locked);
    }

    /** 预警等级：与寿命调整/预警任务同口径（MoldLifeLevels） */
    private String resolveWarningLevel(String typeCode, BigDecimal lifeRate)
    {
        return MoldLifeLevels.resolve(findTypeConfig(typeCode), lifeRate);
    }

    private MoldTypeConfig findTypeConfig(String typeCode)
    {
        for (MoldTypeConfig config : moldTypeConfigService.selectTypeList())
        {
            if (Objects.equals(config.getTypeCode(), typeCode))
            {
                return config;
            }
        }
        return null;
    }

    /** usage → COMPLETED 的回写（design §5.2 第 7 步） */
    private static void applySettlement(MoldUsage usage, Settlement settlement, String operator)
    {
        usage.setEndTime(LocalDateTime.now());
        usage.setEndCounter(settlement.endCounter());
        usage.setAutoOutputQty(settlement.autoOutputQty());
        usage.setOutputQty(settlement.outputQty());
        usage.setAdjustReason(settlement.adjustReason());
        usage.setQualifiedQty(settlement.qualifiedQty());
        usage.setScrapQty(settlement.scrapQty());
        usage.setActualCycles(settlement.actualCycles());
        usage.setLifeConsumption(settlement.lifeConsumption());
        usage.setStatus(UsageStatusEnum.COMPLETED.name());
        usage.setUpdateBy(operator);
        usage.setGmtModified(new Date());
    }

    /** 产量计量的下模自动值预览：当前工单累计报工（合格+报废）- 上模基线，负按 0 */
    private BigDecimal previewAutoOutputQty(MoldUsage usage)
    {
        if (usage.getProductionOrderId() == null)
        {
            return BigDecimal.ZERO;
        }
        BigDecimal total = nullToZero(productionQueryPort.sumQualifiedQty(usage.getProductionOrderId()))
                .add(nullToZero(productionQueryPort.sumScrapQty(usage.getProductionOrderId())));
        BigDecimal diff = total.subtract(nullToZero(usage.getStartBaselineQty()));
        return diff.signum() < 0 ? BigDecimal.ZERO : diff;
    }

    /**
     * 注册 afterCommit 保养检查钩子（design §5.2 第 8 步）：无实现或不在事务中
     * （单测/内部调用）时直接跳过；回调内异常只记日志。
     */
    private void registerMaintenanceHook(Long moldId, Long usageId, String operator)
    {
        if (maintenanceHooks == null || maintenanceHooks.isEmpty()
                || !TransactionSynchronizationManager.isSynchronizationActive())
        {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization()
        {
            @Override
            public void afterCommit()
            {
                for (IMoldMaintenanceHook hook : maintenanceHooks)
                {
                    try
                    {
                        hook.onUsageFinished(moldId, usageId, operator);
                    }
                    catch (Exception e)
                    {
                        log.error("下模后保养检查失败 moldId={} usageId={}", moldId, usageId, e);
                    }
                }
            }
        });
    }

    /**
     * 适用产品校验（design §5.1 第 4 步）。
     *
     * @return 无启用配置时返回「未配置适用产品」标记，供 remark 留痕；命中时返回 null
     */
    private String validateApplicableProduct(Mold mold, StartUsageDTO dto, LocalDate today)
    {
        List<MoldProduct> configs = moldProductMapper.selectList(new LambdaQueryWrapper<MoldProduct>()
                .eq(MoldProduct::getMoldId, mold.getId())
                .eq(MoldProduct::getEnabled, 1));
        if (configs == null || configs.isEmpty())
        {
            return REMARK_NO_PRODUCT_CONFIG;
        }
        List<MoldProduct> sameProduct = configs.stream()
                .filter(config -> Objects.equals(config.getMaterialId(), dto.getMaterialId())
                        && Objects.equals(config.getBomId(), dto.getBomId()))
                .toList();
        if (sameProduct.isEmpty())
        {
            throw new ServiceException("当前物料+BOM 不在该模具的适用产品清单中");
        }
        boolean inEffect = sameProduct.stream().anyMatch(config -> inEffect(config, today));
        if (!inEffect)
        {
            MoldProduct config = sameProduct.get(0);
            throw new ServiceException("该模具的适用产品配置不在有效期内（"
                    + describeWindow(config) + "）");
        }
        return null;
    }

    /** 当天是否落在 [effective_date, expiry_date]，空表示该端不限 */
    private static boolean inEffect(MoldProduct config, LocalDate today)
    {
        boolean afterStart = config.getEffectiveDate() == null
                || !today.isBefore(config.getEffectiveDate());
        boolean beforeEnd = config.getExpiryDate() == null
                || !today.isAfter(config.getExpiryDate());
        return afterStart && beforeEnd;
    }

    private static String describeWindow(MoldProduct config)
    {
        String start = config.getEffectiveDate() == null ? "不限" : config.getEffectiveDate().toString();
        String end = config.getExpiryDate() == null ? "不限" : config.getExpiryDate().toString();
        return "生效 " + start + "，失效 " + end;
    }

    /**
     * PRODUCTION 工单校验：必须存在、状态可上模、产出物料与上模物料一致。
     */
    private MoldProductionOrderView requireStartedOrder(Long productionOrderId, Long materialId)
    {
        if (productionOrderId == null)
        {
            throw new ServiceException("生产上模必须选择生产工单");
        }
        if (materialId == null)
        {
            throw new ServiceException("生产上模必须选择产出物料");
        }
        MoldProductionOrderView order = productionQueryPort.selectOrder(productionOrderId);
        if (order == null)
        {
            throw new ServiceException("生产工单不存在或已删除：" + productionOrderId);
        }
        if (!STARTABLE_MO_STATUSES.contains(order.moStatus()))
        {
            throw new ServiceException("工单状态为「" + order.moStatus()
                    + "」，只有已下达/进行中/部分完工的工单才能上模");
        }
        if (!Objects.equals(order.productId(), materialId))
        {
            throw new ServiceException("工单产出物料与上模物料不一致");
        }
        return order;
    }

    private static String normalizeUsageType(String usageType)
    {
        String normalized = StringUtils.isEmpty(usageType) ? UsageTypeEnum.PRODUCTION.name()
                : usageType.trim();
        if (!UsageTypeEnum.isKnown(normalized))
        {
            throw new ServiceException("未知的使用类型：" + usageType);
        }
        return normalized;
    }

    private static String requireLifeMethod(Mold mold)
    {
        String lifeMethod = mold.getLifeMethod();
        if (!LIFE_COUNTER.equals(lifeMethod) && !LIFE_OUTPUT_QTY.equals(lifeMethod))
        {
            throw new ServiceException("模具寿命方式配置异常：" + lifeMethod);
        }
        return lifeMethod;
    }

    /** COUNTER 计量上模必须填开始读数（下模依赖它做差值结算） */
    private static BigDecimal resolveStartCounter(String lifeMethod, BigDecimal startCounter)
    {
        if (!LIFE_COUNTER.equals(lifeMethod))
        {
            return null;
        }
        if (startCounter == null)
        {
            throw new ServiceException("模次计量的模具上模时必须填写开始计数器读数");
        }
        if (startCounter.signum() < 0)
        {
            throw new ServiceException("开始计数器读数不能为负");
        }
        return startCounter;
    }

    /**
     * 产量计量且为生产时，记录工单当前累计报工（合格+报废）作为下模基线；
     * 试模/调试或无工单为 0。
     */
    private BigDecimal resolveStartBaseline(String lifeMethod, String usageType, MoldProductionOrderView order)
    {
        if (!LIFE_OUTPUT_QTY.equals(lifeMethod)
                || !UsageTypeEnum.PRODUCTION.name().equals(usageType)
                || order == null)
        {
            return BigDecimal.ZERO;
        }
        BigDecimal qualified = productionQueryPort.sumQualifiedQty(order.id());
        BigDecimal scrap = productionQueryPort.sumScrapQty(order.id());
        return nullToZero(qualified).add(nullToZero(scrap));
    }

    private static BigDecimal nullToZero(BigDecimal value)
    {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String mergeRemark(String remark, String marker)
    {
        if (marker == null)
        {
            return remark;
        }
        return StringUtils.isEmpty(remark) ? marker : remark + "；" + marker;
    }

    /**
     * 操作人ID：定时任务/系统调用没有登录上下文，取不到时留空，不影响主业务。
     */
    private static Long currentUserIdQuietly()
    {
        try
        {
            return SecurityUtils.getUserId();
        }
        catch (Exception e)
        {
            log.warn("获取当前登录用户ID失败，模具使用操作人ID按空值继续", e);
            return null;
        }
    }

    /** 下模结算结果（纯内存值对象，不映射库表） */
    private record Settlement(BigDecimal actualCycles, BigDecimal lifeConsumption,
            BigDecimal autoOutputQty, BigDecimal outputQty, BigDecimal qualifiedQty,
            BigDecimal scrapQty, BigDecimal endCounter, String adjustReason)
    {
    }

    /** 模具寿命更新结果 */
    private record LifeSnapshot(BigDecimal afterLife, boolean locked)
    {
    }
}
