package com.bory.pmc.mrp.support;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.mes.production.domain.ProductionOrderMaterial;
import com.bory.mes.production.domain.vo.MoShortageSuggestionVO;
import com.bory.mes.production.service.ProductionOrderMrpPort;
import com.bory.pmc.mrp.domain.MrpProductionSuggestion;
import com.bory.pmc.mrp.domain.MrpPurchaseSuggestion;
import com.bory.pmc.mrp.domain.ProductionOrderMrpRel;
import com.bory.pmc.mrp.mapper.MrpProductionSuggestionMapper;
import com.bory.pmc.mrp.mapper.MrpPurchaseSuggestionMapper;
import com.bory.pmc.mrp.mapper.ProductionOrderMrpRelMapper;
import com.bory.pmc.mrp.service.MrpLinkedRecalcService;
import com.bory.system.number.service.BusinessNumberService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 工单 MRP 出口端口的 PMC 侧适配实现
 * <p>
 * 承载原 ProductionOrderServiceImpl 中工单下达缺口落采购建议、建议忽略、作废回滚
 * MRP 下推关系与联动重算触发等逻辑；MRP 域迁入 bory-pmc 后由本类经端口向 mes 暴露，
 * 结果转换为 MoShortageSuggestionVO 快照，保持工单下达返回结构不变。
 * </p>
 *
 * @author bory
 * @date 2026-12-16
 */
@Service
public class ProductionOrderMrpPortAdapter implements ProductionOrderMrpPort
{
    /** 编码业务类型：MRP 建议（与 sys_number_rule.business_type 一致，不是 rule_code） */
    private static final String BUSINESS_TYPE_MRP = "MRP_SUGGESTION";

    /** MRP 建议状态（字典 erp_mrp_status） */
    private static final String MRP_OPEN = "OPEN";

    private static final String MRP_IGNORED = "IGNORED";

    /** MRP 生产建议状态：已下推（字典 erp_mrp_status） */
    private static final String MPS_CONVERTED = "CONVERTED";

    private static final String DEL_EXIST = "0";

    /** 数量统一保留 4 位小数（与表列 decimal(18,4) 对齐） */
    private static final int QTY_SCALE = 4;

    @Autowired
    private MrpPurchaseSuggestionMapper suggestionMapper;

    @Autowired
    private MrpProductionSuggestionMapper productionSuggestionMapper;

    @Autowired
    private ProductionOrderMrpRelMapper relMapper;

    @Autowired
    private MrpLinkedRecalcService linkedRecalcService;

    @Autowired
    private IInventoryPostingService postingService;

    /** 统一业务编码引擎 */
    @Autowired
    private BusinessNumberService businessNumberService;

    @Override
    public Map<Long, MoShortageSuggestionVO> openPurchaseSuggestions(Long moId)
    {
        Map<Long, MoShortageSuggestionVO> byMaterial = new LinkedHashMap<>();
        for (Map.Entry<Long, MrpPurchaseSuggestion> entry : loadOpenEntities(moId).entrySet())
        {
            byMaterial.put(entry.getKey(), toVO(entry.getValue()));
        }
        return byMaterial;
    }

    @Override
    public List<MoShortageSuggestionVO> applyReleaseShortage(ReleaseShortageCommand command)
    {
        Map<Long, MrpPurchaseSuggestion> openByMaterial = loadOpenEntities(command.moId());
        List<MoShortageSuggestionVO> result = new ArrayList<>();
        // 取号守卫：建议单号存量可能高于序列（迁移/导入无编码日志），循环前对齐一次即可（BORY-12-0119）
        alignSequenceWithExisting(BUSINESS_TYPE_MRP, new HashMap<>(2),
                suggestionMapper::selectMaxSuggestionSerial);
        for (Map.Entry<Long, BigDecimal> entry : command.shortageByMaterial().entrySet())
        {
            Long materialId = entry.getKey();
            ProductionOrderMaterial ref = command.refLineByMaterial().get(materialId);
            BigDecimal shortage = scale(entry.getValue());
            // 建议面向采购，可用量取全仓口径
            BigDecimal available = scale(postingService.sumAvailable(materialId, null));
            MrpPurchaseSuggestion existing = openByMaterial.get(materialId);
            if (existing == null)
            {
                MrpPurchaseSuggestion suggestion = new MrpPurchaseSuggestion();
                // 主键预生成：编码日志可用 business_id 反查建议单
                suggestion.setId(IdWorker.getId());
                suggestion.setSuggestionNo(businessNumberService.generate(BUSINESS_TYPE_MRP, new HashMap<>(2),
                        suggestion.getId()));
                suggestion.setSourceMoId(command.moId());
                suggestion.setSourceMoNo(command.moNo());
                suggestion.setMaterialId(ref.getMaterialId());
                suggestion.setMaterialCode(ref.getMaterialCode());
                suggestion.setMaterialName(ref.getMaterialName());
                suggestion.setBaseUnitId(ref.getBaseUnitId());
                suggestion.setBaseUom(ref.getBaseUom());
                suggestion.setGrossReqQty(scale(command.requiredByMaterial().get(materialId)));
                suggestion.setAvailableStockQty(available);
                suggestion.setShortageQty(shortage);
                suggestion.setRequiredDate(command.planEndDate());
                suggestion.setStatus(MRP_OPEN);
                suggestion.setDelFlag(DEL_EXIST);
                suggestion.setRemark("工单下达锁料缺口");
                suggestion.setCreateBy(command.operator());
                suggestion.setUpdateBy(command.operator());
                suggestionMapper.insert(suggestion);
                result.add(toVO(suggestion));
            }
            else
            {
                MrpPurchaseSuggestion update = new MrpPurchaseSuggestion();
                update.setId(existing.getId());
                update.setGrossReqQty(scale(command.requiredByMaterial().get(materialId)));
                update.setAvailableStockQty(available);
                update.setShortageQty(shortage);
                update.setRequiredDate(command.planEndDate());
                update.setRemark("工单下达补锁更新缺口");
                update.setUpdateBy(command.operator());
                suggestionMapper.updateById(update);
                existing.setGrossReqQty(update.getGrossReqQty());
                existing.setAvailableStockQty(available);
                existing.setShortageQty(shortage);
                result.add(toVO(existing));
            }
        }
        return result;
    }

    @Override
    public void ignorePurchaseSuggestion(Long suggestionId, String remark, String operator)
    {
        MrpPurchaseSuggestion update = new MrpPurchaseSuggestion();
        update.setId(suggestionId);
        update.setStatus(MRP_IGNORED);
        update.setRemark(remark);
        update.setUpdateBy(operator);
        suggestionMapper.updateById(update);
    }

    /**
     * MRP 下推工单作废：关联建议回到 OPEN 并物理删除关系行。
     * <p>
     * 已下推工单字段必须用 UpdateWrapper 显式置 null，updateById 会忽略 null 字段。
     * 只回滚仍处于 CONVERTED 且指向本工单的建议，已被后续批次改写的不动。
     * </p>
     */
    @Override
    public void restoreConvertedSuggestions(Long moId, String operator)
    {
        List<ProductionOrderMrpRel> rels = relMapper.selectByOrderId(moId);
        for (ProductionOrderMrpRel rel : rels)
        {
            productionSuggestionMapper.update(null, new LambdaUpdateWrapper<MrpProductionSuggestion>()
                    .eq(MrpProductionSuggestion::getId, rel.getSuggestionId())
                    .eq(MrpProductionSuggestion::getStatus, MPS_CONVERTED)
                    .eq(MrpProductionSuggestion::getProductionOrderId, moId)
                    .set(MrpProductionSuggestion::getStatus, MRP_OPEN)
                    .set(MrpProductionSuggestion::getProductionOrderId, null)
                    .set(MrpProductionSuggestion::getProductionOrderNo, null)
                    .set(MrpProductionSuggestion::getUpdateBy, operator));
            relMapper.deleteById(rel.getId());
        }
    }

    @Override
    public void triggerLinkedRecalc(String triggerSource, String bizNo, String affectedItems)
    {
        linkedRecalcService.triggerAfterCommit(triggerSource, bizNo, affectedItems);
    }

    private Map<Long, MrpPurchaseSuggestion> loadOpenEntities(Long moId)
    {
        List<MrpPurchaseSuggestion> opens = suggestionMapper.selectList(
                new LambdaQueryWrapper<MrpPurchaseSuggestion>()
                        .eq(MrpPurchaseSuggestion::getSourceMoId, moId)
                        .eq(MrpPurchaseSuggestion::getStatus, MRP_OPEN)
                        .orderByAsc(MrpPurchaseSuggestion::getId));
        Map<Long, MrpPurchaseSuggestion> byMaterial = new LinkedHashMap<>();
        for (MrpPurchaseSuggestion open : opens)
        {
            byMaterial.putIfAbsent(open.getMaterialId(), open);
        }
        return byMaterial;
    }

    /**
     * 通用取号守卫（BORY-12-0119）：存量业务单号由迁移/手工导入产生、序列落后于表内最大流水时，
     * generate 会发出已占用的单号并撞业务表唯一键（Duplicate entry 500）。取号前先按预览编码
     * 解析当前周期前缀，查出该前缀下存量最大流水并抬升序列下界（只升不降）；无存量时不做任何更新。
     */
    private void alignSequenceWithExisting(String businessType, Map<String, Object> numberContext,
            Function<String, Long> maxSerialFinder)
    {
        String preview = businessNumberService.preview(businessType, numberContext);
        if (!StringUtils.hasText(preview))
        {
            return;
        }
        int serialSeparator = preview.lastIndexOf('-');
        if (serialSeparator < 0 || serialSeparator == preview.length() - 1)
        {
            return;
        }
        Long maxSerial = maxSerialFinder.apply(preview.substring(0, serialSeparator + 1));
        if (maxSerial != null && maxSerial > 0)
        {
            businessNumberService.ensureMinimum(businessType, numberContext, maxSerial);
        }
    }

    private BigDecimal scale(BigDecimal value)
    {
        return value == null
                ? BigDecimal.ZERO.setScale(QTY_SCALE)
                : value.setScale(QTY_SCALE, RoundingMode.HALF_UP);
    }

    private MoShortageSuggestionVO toVO(MrpPurchaseSuggestion suggestion)
    {
        MoShortageSuggestionVO vo = new MoShortageSuggestionVO();
        vo.setId(suggestion.getId());
        vo.setSuggestionNo(suggestion.getSuggestionNo());
        vo.setSourceMoId(suggestion.getSourceMoId());
        vo.setSourceMoNo(suggestion.getSourceMoNo());
        vo.setPlanRunId(suggestion.getPlanRunId());
        vo.setMaterialId(suggestion.getMaterialId());
        vo.setMaterialCode(suggestion.getMaterialCode());
        vo.setMaterialName(suggestion.getMaterialName());
        vo.setBaseUnitId(suggestion.getBaseUnitId());
        vo.setBaseUom(suggestion.getBaseUom());
        vo.setGrossReqQty(suggestion.getGrossReqQty());
        vo.setAvailableStockQty(suggestion.getAvailableStockQty());
        vo.setShortageQty(suggestion.getShortageQty());
        vo.setRequiredDate(suggestion.getRequiredDate());
        vo.setStatus(suggestion.getStatus());
        vo.setRequisitionId(suggestion.getRequisitionId());
        vo.setRequisitionNo(suggestion.getRequisitionNo());
        return vo;
    }
}
