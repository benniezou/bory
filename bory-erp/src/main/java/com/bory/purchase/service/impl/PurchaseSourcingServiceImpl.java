package com.bory.purchase.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.purchase.domain.Agreement;
import com.bory.purchase.domain.AgreementItem;
import com.bory.purchase.domain.SupplierMaterial;
import com.bory.purchase.domain.SupplierPrice;
import com.bory.purchase.domain.SupplierSourceRule;
import com.bory.purchase.domain.vo.SourcingRecommendation;
import com.bory.purchase.domain.vo.SourcingRequest;
import com.bory.purchase.mapper.AgreementItemMapper;
import com.bory.purchase.mapper.AgreementMapper;
import com.bory.purchase.mapper.SupplierMaterialMapper;
import com.bory.purchase.mapper.SupplierPriceMapper;
import com.bory.purchase.mapper.SupplierSourceRuleMapper;
import com.bory.purchase.service.IPurchaseSourcingService;
import com.bory.supplier.domain.Supplier;
import com.bory.supplier.service.ISupplierService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 供货能力 / 采购价格 / 分配策略 / 智能选商 Service 实现
 * <p>
 * 三条硬约束：
 * 1）价格挂在供货关系下，只有供货资格 QUALIFIED 才允许维护价格；
 * 2）同供货关系 + 同价格类型的阶梯，数量区间与有效期不允许交叉（防重叠）；
 * 3）选商只采用 ACTIVE 价格，协议价还要求来源合约 ACTIVE 且基日在有效期内。
 * 取价优先级：特殊批复价 &gt; 协议价 &gt; 临时价；同类型取数量下限最高的档位。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@Service
public class PurchaseSourcingServiceImpl implements IPurchaseSourcingService
{
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private static final BigDecimal ONE = BigDecimal.ONE;

    private static final String QUALIFIED = "QUALIFIED";

    private static final String PRICE_AGREEMENT = "AGREEMENT";

    private static final String AGREEMENT_ACTIVE = "ACTIVE";

    private static final String DEFAULT_GROUP = "DEFAULT";

    @Autowired
    private SupplierMaterialMapper supplierMaterialMapper;

    @Autowired
    private SupplierPriceMapper supplierPriceMapper;

    @Autowired
    private SupplierSourceRuleMapper supplierSourceRuleMapper;

    @Autowired
    private AgreementMapper agreementMapper;

    @Autowired
    private AgreementItemMapper agreementItemMapper;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private ISupplierService supplierService;

    @Override
    public IPage<SupplierMaterial> selectSupplyPage(Page<SupplierMaterial> page, SupplierMaterial query)
    {
        LambdaQueryWrapper<SupplierMaterial> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(query.getSupplierId() != null, SupplierMaterial::getSupplierId, query.getSupplierId())
                .eq(query.getMaterialId() != null, SupplierMaterial::getMaterialId, query.getMaterialId())
                .eq(StringUtils.isNotEmpty(query.getQualificationStatus()), SupplierMaterial::getQualificationStatus,
                        query.getQualificationStatus())
                .orderByDesc(SupplierMaterial::getPreferredFlag)
                .orderByAsc(SupplierMaterial::getLeadTime)
                .orderByDesc(SupplierMaterial::getGmtCreate);
        IPage<SupplierMaterial> result = supplierMaterialMapper.selectPage(page, wrapper);
        fillSupplyDisplay(result.getRecords());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveSupply(SupplierMaterial supply)
    {
        if (supply.getSupplierId() == null || supply.getMaterialId() == null)
        {
            throw new ServiceException("供应商与物料不能为空");
        }
        if (StringUtils.isEmpty(supply.getPurchaseUom()))
        {
            throw new ServiceException("采购单位不能为空");
        }
        if (supplierService.selectSupplierById(supply.getSupplierId()) == null)
        {
            throw new ServiceException("供应商不存在或已删除");
        }
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(List.of(supply.getMaterialId()));
        if (!materials.containsKey(supply.getMaterialId()))
        {
            throw new ServiceException("物料不存在或已删除");
        }
        Long duplicate = supplierMaterialMapper.selectCount(new LambdaQueryWrapper<SupplierMaterial>()
                .eq(SupplierMaterial::getSupplierId, supply.getSupplierId())
                .eq(SupplierMaterial::getMaterialId, supply.getMaterialId())
                .ne(supply.getId() != null, SupplierMaterial::getId, supply.getId()));
        if (duplicate != null && duplicate > 0)
        {
            throw new ServiceException("该供应商已维护此物料的供货能力，请直接修改");
        }
        if (supply.getLeadTime() == null)
        {
            supply.setLeadTime(0);
        }
        if (StringUtils.isEmpty(supply.getLeadTimeType()))
        {
            supply.setLeadTimeType("CALENDAR_DAY");
        }
        if (supply.getMinOrderQty() == null)
        {
            supply.setMinOrderQty(BigDecimal.ZERO);
        }
        if (supply.getOrderMultiple() == null || supply.getOrderMultiple().signum() <= 0)
        {
            supply.setOrderMultiple(ONE);
        }
        if (supply.getWeightPricing() == null)
        {
            supply.setWeightPricing(0);
        }
        if (supply.getPreferredFlag() == null)
        {
            supply.setPreferredFlag(0);
        }
        if (StringUtils.isEmpty(supply.getQualificationStatus()))
        {
            supply.setQualificationStatus("PENDING_EVAL");
        }
        if (supply.getId() == null)
        {
            supplierMaterialMapper.insert(supply);
        }
        else
        {
            supplierMaterialMapper.updateById(supply);
        }
        return supply.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteSupplies(Long[] ids)
    {
        for (Long id : ids)
        {
            Long activePrices = supplierPriceMapper.selectCount(new LambdaQueryWrapper<SupplierPrice>()
                    .eq(SupplierPrice::getSupplierMaterialId, id)
                    .eq(SupplierPrice::getPriceStatus, "ACTIVE"));
            if (activePrices != null && activePrices > 0)
            {
                throw new ServiceException("该供货关系下还有生效中的价格，请先撤销价格再删除");
            }
            supplierPriceMapper.delete(new LambdaQueryWrapper<SupplierPrice>()
                    .eq(SupplierPrice::getSupplierMaterialId, id));
            supplierSourceRuleMapper.delete(new LambdaQueryWrapper<SupplierSourceRule>()
                    .eq(SupplierSourceRule::getSupplierMaterialId, id));
            supplierMaterialMapper.deleteById(id);
        }
    }

    @Override
    public IPage<SupplierPrice> selectPricePage(Page<SupplierPrice> page, SupplierPrice query)
    {
        LambdaQueryWrapper<SupplierPrice> wrapper = new LambdaQueryWrapper<>();
        if (query.getSupplierMaterialId() != null)
        {
            wrapper.eq(SupplierPrice::getSupplierMaterialId, query.getSupplierMaterialId());
        }
        else if (query.getSupplierId() != null || query.getMaterialId() != null)
        {
            List<Long> supplyIds = supplierMaterialMapper.selectList(new LambdaQueryWrapper<SupplierMaterial>()
                            .eq(query.getSupplierId() != null, SupplierMaterial::getSupplierId, query.getSupplierId())
                            .eq(query.getMaterialId() != null, SupplierMaterial::getMaterialId, query.getMaterialId()))
                    .stream().map(SupplierMaterial::getId).toList();
            if (supplyIds.isEmpty())
            {
                return new Page<>(page.getCurrent(), page.getSize(), 0);
            }
            wrapper.in(SupplierPrice::getSupplierMaterialId, supplyIds);
        }
        wrapper.eq(StringUtils.isNotEmpty(query.getPriceType()), SupplierPrice::getPriceType, query.getPriceType())
                .eq(StringUtils.isNotEmpty(query.getPriceStatus()), SupplierPrice::getPriceStatus, query.getPriceStatus())
                .orderByDesc(SupplierPrice::getGmtCreate);
        IPage<SupplierPrice> result = supplierPriceMapper.selectPage(page, wrapper);
        fillPriceDisplay(result.getRecords());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long savePrice(SupplierPrice price)
    {
        if (price.getSupplierMaterialId() == null)
        {
            throw new ServiceException("供货关系不能为空");
        }
        if (price.getPrice() == null || price.getPrice().signum() <= 0)
        {
            throw new ServiceException("价格必须大于 0");
        }
        if (price.getEffectiveDate() == null || price.getExpiryDate() == null)
        {
            throw new ServiceException("价格生效日期与失效日期不能为空");
        }
        if (price.getExpiryDate().isBefore(price.getEffectiveDate()))
        {
            throw new ServiceException(String.format("价格失效日期 %s 不能早于生效日期 %s（供货关系 %d）",
                    price.getExpiryDate(), price.getEffectiveDate(), price.getSupplierMaterialId()));
        }
        // 行锁：先锁供货关系，避免并发改资格后落价
        SupplierMaterial supply = supplierMaterialMapper.selectByIdForUpdate(price.getSupplierMaterialId());
        if (supply == null)
        {
            throw new ServiceException("供货关系不存在或已删除");
        }
        if (!QUALIFIED.equals(supply.getQualificationStatus()))
        {
            throw new ServiceException("供货资格不是「合格」，不允许维护价格");
        }
        if (StringUtils.isEmpty(price.getPriceType()))
        {
            price.setPriceType(PRICE_AGREEMENT);
        }
        validateAgreementPrice(price);
        if (price.getMaxQty() != null && price.getMaxQty().compareTo(price.getMinQty()) < 0)
        {
            throw new ServiceException("阶梯数量上限不能小于下限");
        }
        List<SupplierPrice> overlaps = supplierPriceMapper.selectOverlappingPrices(
                price.getSupplierMaterialId(), price.getPriceType(), price.getEffectiveDate(),
                price.getExpiryDate(), price.getMinQty(), price.getMaxQty(), price.getId());
        if (!overlaps.isEmpty())
        {
            SupplierPrice first = overlaps.get(0);
            throw new ServiceException("价格区间与已有阶梯重叠：数量 " + formatRange(first.getMinQty(), first.getMaxQty())
                    + "，有效期 " + first.getEffectiveDate() + " ~ " + first.getExpiryDate());
        }
        if (StringUtils.isEmpty(price.getCurrency()))
        {
            price.setCurrency("CNY");
        }
        if (StringUtils.isEmpty(price.getPriceUom()))
        {
            price.setPriceUom(supply.getPurchaseUom());
        }
        if (price.getPriceUnitQty() == null || price.getPriceUnitQty().signum() <= 0)
        {
            price.setPriceUnitQty(ONE);
        }
        if (price.getTaxIncluded() == null)
        {
            price.setTaxIncluded(1);
        }
        if (price.getTaxRate() == null)
        {
            price.setTaxRate(new BigDecimal("13.0000"));
        }
        if (price.getMinQty() == null)
        {
            price.setMinQty(BigDecimal.ZERO);
        }
        if (StringUtils.isEmpty(price.getPriceStatus()))
        {
            price.setPriceStatus("ACTIVE");
        }
        if (price.getId() == null)
        {
            supplierPriceMapper.insert(price);
        }
        else
        {
            supplierPriceMapper.updateById(price);
        }
        return price.getId();
    }

    /**
     * 协议价必须指向生效中的合约，且物料在合约范围内
     */
    private void validateAgreementPrice(SupplierPrice price)
    {
        if (!PRICE_AGREEMENT.equals(price.getPriceType()))
        {
            price.setAgreementId(null);
            price.setAgreementItemId(null);
            return;
        }
        if (price.getAgreementId() == null)
        {
            throw new ServiceException("协议价必须选择来源合约");
        }
        Agreement agreement = agreementMapper.selectById(price.getAgreementId());
        if (agreement == null)
        {
            throw new ServiceException("来源合约不存在或已删除");
        }
        if (!AGREEMENT_ACTIVE.equals(agreement.getStatus()))
        {
            throw new ServiceException("来源合约未生效，不允许挂协议价");
        }
        if (price.getEffectiveDate().isBefore(agreement.getEffectiveDate())
                || price.getEffectiveDate().isAfter(agreement.getExpiryDate()))
        {
            throw new ServiceException("价格生效日期超出合约有效期");
        }
        if (price.getAgreementItemId() != null)
        {
            AgreementItem item = agreementItemMapper.selectById(price.getAgreementItemId());
            if (item == null || !price.getAgreementId().equals(item.getAgreementId()))
            {
                throw new ServiceException("合约物料行不属于该合约");
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deletePrices(Long[] ids)
    {
        for (Long id : ids)
        {
            supplierPriceMapper.deleteById(id);
        }
    }

    @Override
    public List<SupplierSourceRule> selectRules(Long materialId)
    {
        List<SupplierSourceRule> rules = supplierSourceRuleMapper.selectList(new LambdaQueryWrapper<SupplierSourceRule>()
                .eq(SupplierSourceRule::getMaterialId, materialId)
                .orderByAsc(SupplierSourceRule::getAllocationGroup)
                .orderByAsc(SupplierSourceRule::getPriority));
        if (rules.isEmpty())
        {
            return rules;
        }
        Set<Long> supplyIds = new HashSet<>();
        for (SupplierSourceRule rule : rules)
        {
            supplyIds.add(rule.getSupplierMaterialId());
        }
        Map<Long, SupplierMaterial> supplies = new HashMap<>();
        for (SupplierMaterial supply : supplierMaterialMapper.selectBatchIds(supplyIds))
        {
            supplies.put(supply.getId(), supply);
        }
        for (SupplierSourceRule rule : rules)
        {
            SupplierMaterial supply = supplies.get(rule.getSupplierMaterialId());
            if (supply == null)
            {
                continue;
            }
            rule.setSupplierId(supply.getSupplierId());
            rule.setQualificationStatus(supply.getQualificationStatus());
            Supplier supplier = supplierService.selectSupplierById(supply.getSupplierId());
            if (supplier != null)
            {
                rule.setSupplierName(supplier.getSupplierName());
            }
        }
        Map<Long, Material> materials = materialId == null ? Map.of() : materialInfoFiller.loadMaterials(List.of(materialId));
        Material material = materials.get(materialId);
        if (material != null)
        {
            for (SupplierSourceRule rule : rules)
            {
                rule.setMaterialCode(material.getMaterialCode());
                rule.setMaterialName(material.getMaterialName());
            }
        }
        return rules;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveRules(Long materialId, String allocationGroup, List<SupplierSourceRule> rules)
    {
        if (materialId == null)
        {
            throw new ServiceException("物料不能为空");
        }
        String group = StringUtils.isNotEmpty(allocationGroup) ? allocationGroup : DEFAULT_GROUP;
        List<SupplierSourceRule> rows = rules == null ? List.of() : rules;
        // 固定比例模式：同组比例合计必须 100%
        BigDecimal rateSum = BigDecimal.ZERO;
        Set<Long> supplyIds = new HashSet<>();
        int rowIndex = 0;
        for (SupplierSourceRule rule : rows)
        {
            rowIndex++;
            if (rule.getSupplierMaterialId() == null || !supplyIds.add(rule.getSupplierMaterialId()))
            {
                throw new ServiceException("同一供应商在策略组内只能出现一次");
            }
            SupplierMaterial supply = supplierMaterialMapper.selectById(rule.getSupplierMaterialId());
            if (supply == null || !materialId.equals(supply.getMaterialId()))
            {
                throw new ServiceException("供货关系与物料不匹配：" + rule.getSupplierMaterialId());
            }
            LocalDate effective = rule.getEffectiveDate() != null ? rule.getEffectiveDate() : LocalDate.now();
            LocalDate expiry = rule.getExpiryDate() != null ? rule.getExpiryDate() : LocalDate.now().plusYears(1);
            if (expiry.isBefore(effective))
            {
                throw new ServiceException(String.format("第 %d 行结束日期 %s 早于生效日期 %s",
                        rowIndex, expiry, effective));
            }
            if (StringUtils.isEmpty(rule.getAllocationMode()))
            {
                rule.setAllocationMode("FIXED_RATE");
            }
            if ("FIXED_RATE".equals(rule.getAllocationMode()) && rule.getAllocationRate() != null)
            {
                rateSum = rateSum.add(rule.getAllocationRate());
            }
        }
        boolean anyFixedRate = rows.stream().anyMatch(r -> "FIXED_RATE".equals(r.getAllocationMode()));
        if (anyFixedRate && rateSum.compareTo(HUNDRED) != 0)
        {
            throw new ServiceException("固定比例模式下分配比例合计必须等于 100%，当前为 " + rateSum.stripTrailingZeros().toPlainString() + "%");
        }
        // 先清空该物料该组的旧策略（逻辑删后 active_key 置空，可重建同组合）
        supplierSourceRuleMapper.delete(new LambdaQueryWrapper<SupplierSourceRule>()
                .eq(SupplierSourceRule::getMaterialId, materialId)
                .eq(SupplierSourceRule::getAllocationGroup, group));
        int priority = 1;
        for (SupplierSourceRule rule : rows)
        {
            SupplierSourceRule row = new SupplierSourceRule();
            row.setMaterialId(materialId);
            row.setSupplierMaterialId(rule.getSupplierMaterialId());
            row.setAllocationGroup(group);
            row.setPriority(rule.getPriority() != null ? rule.getPriority() : priority);
            row.setAllocationRate(rule.getAllocationRate() != null ? rule.getAllocationRate() : BigDecimal.ZERO);
            row.setAllocationMode(StringUtils.isNotEmpty(rule.getAllocationMode()) ? rule.getAllocationMode() : "FIXED_RATE");
            row.setEffectiveDate(rule.getEffectiveDate() != null ? rule.getEffectiveDate() : LocalDate.now());
            row.setExpiryDate(rule.getExpiryDate() != null ? rule.getExpiryDate()
                    : LocalDate.now().plusYears(1));
            row.setStatus("ACTIVE");
            row.setRemark(rule.getRemark());
            supplierSourceRuleMapper.insert(row);
            priority++;
        }
    }

    @Override
    public List<SourcingRecommendation> evaluate(SourcingRequest request)
    {
        LocalDate today = LocalDate.now();
        LocalDate expected = request.getExpectedDate() != null ? request.getExpectedDate() : today;
        BigDecimal demand = request.getDemandQty();

        List<SupplierMaterial> supplies = supplierMaterialMapper.selectList(
                new LambdaQueryWrapper<SupplierMaterial>()
                        .eq(SupplierMaterial::getMaterialId, request.getMaterialId())
                        .orderByDesc(SupplierMaterial::getPreferredFlag)
                        .orderByAsc(SupplierMaterial::getLeadTime));
        Map<Long, SupplierSourceRule> ruleMap = loadRuleMap(request.getMaterialId(), today);

        List<SourcingRecommendation> rows = new ArrayList<>(supplies.size());
        for (SupplierMaterial supply : supplies)
        {
            SourcingRecommendation row = baseRow(supply, demand, expected);
            SupplierSourceRule rule = ruleMap.get(supply.getId());
            if (rule != null)
            {
                row.setAllocationRate(rule.getAllocationRate());
                row.setAllocationMode(rule.getAllocationMode());
                row.setPriority(rule.getPriority());
            }
            if (!QUALIFIED.equals(supply.getQualificationStatus()))
            {
                block(row, "供货资格非合格（" + supply.getQualificationStatus() + "）");
                rows.add(row);
                continue;
            }
            SupplierPrice hit = pickValidPrice(supply.getId(), request.getMaterialId(), today, row.getSuggestQty(), row);
            if (hit == null)
            {
                if (StringUtils.isEmpty(row.getBlockedReason()))
                {
                    block(row, "无有效阶梯价");
                }
                rows.add(row);
                continue;
            }
            applyPrice(row, hit, expected);
            applyRisk(row, supply, hit, qty(row), expected, today);
            rows.add(row);
        }
        rows.sort(Comparator
                .comparingInt((SourcingRecommendation row) -> riskRank(row.getRiskLevel()))
                .thenComparing(row -> row.getPreferredFlag() == null ? 0 : -row.getPreferredFlag())
                .thenComparing(row -> row.getAllocationRate() == null ? BigDecimal.ZERO : row.getAllocationRate(),
                        Comparator.reverseOrder())
                .thenComparing(row -> row.getTaxIncludedPrice() == null ? new BigDecimal("999999999") : row.getTaxIncludedPrice())
                .thenComparing(row -> row.getLeadTime() == null ? Integer.MAX_VALUE : row.getLeadTime()));
        return rows;
    }

    /**
     * 依照取价优先级挑一条可用价格，协议价同时校验来源合约与合约物料
     */
    private SupplierPrice pickValidPrice(Long supplierMaterialId, Long materialId, LocalDate today,
                                         BigDecimal qty, SourcingRecommendation row)
    {
        List<SupplierPrice> prices = supplierPriceMapper.selectValidPrices(supplierMaterialId, today, qty);
        for (SupplierPrice price : prices)
        {
            if (price.getAgreementId() == null)
            {
                return price;
            }
            Agreement agreement = agreementMapper.selectById(price.getAgreementId());
            if (agreement == null || !AGREEMENT_ACTIVE.equals(agreement.getStatus()))
            {
                row.setBlockedReason("协议价来源合约未生效");
                continue;
            }
            if (today.isBefore(agreement.getEffectiveDate()) || today.isAfter(agreement.getExpiryDate()))
            {
                row.setBlockedReason("协议价来源合约不在有效期");
                continue;
            }
            if (price.getAgreementItemId() != null)
            {
                AgreementItem item = agreementItemMapper.selectById(price.getAgreementItemId());
                if (item == null || !"ACTIVE".equals(item.getItemStatus()) || !materialId.equals(item.getMaterialId()))
                {
                    row.setBlockedReason("合约物料已停用或与物料不匹配");
                    continue;
                }
            }
            return price;
        }
        return null;
    }

    /**
     * 含税单价折算与金额计算，并回填价格来源
     */
    private void applyPrice(SourcingRecommendation row, SupplierPrice price, LocalDate expected)
    {
        BigDecimal base = price.getPriceUnitQty() == null || price.getPriceUnitQty().signum() <= 0
                ? ONE : price.getPriceUnitQty();
        BigDecimal unitPrice = price.getPrice().divide(base, 6, RoundingMode.HALF_UP);
        BigDecimal taxRate = price.getTaxRate() == null ? BigDecimal.ZERO : price.getTaxRate();
        if (price.getTaxIncluded() != null && price.getTaxIncluded() == 0)
        {
            unitPrice = unitPrice.multiply(ONE.add(taxRate.divide(HUNDRED, 6, RoundingMode.HALF_UP)))
                    .setScale(6, RoundingMode.HALF_UP);
        }
        row.setPriceId(price.getId());
        row.setPriceType(price.getPriceType());
        row.setPrice(price.getPrice());
        row.setPriceUom(price.getPriceUom());
        row.setPriceUnitQty(base);
        row.setTaxIncluded(price.getTaxIncluded());
        row.setTaxRate(taxRate);
        row.setTaxIncludedPrice(unitPrice);
        row.setCurrency(price.getCurrency());
        row.setEffectiveDate(price.getEffectiveDate());
        row.setExpiryDate(price.getExpiryDate());
        row.setAgreementId(price.getAgreementId());
        if (price.getAgreementId() != null)
        {
            Agreement agreement = agreementMapper.selectById(price.getAgreementId());
            if (agreement != null)
            {
                row.setAgreementNo(agreement.getAgreementNo());
            }
        }
        row.setEstimatedAmount(unitPrice.multiply(qty(row)).setScale(2, RoundingMode.HALF_UP));
    }

    /**
     * 风险判定：交期倒推不足、价格早于期望到货日失效、需求超月产能
     */
    private void applyRisk(SourcingRecommendation row, SupplierMaterial supply, SupplierPrice price,
                           BigDecimal qty, LocalDate expected, LocalDate today)
    {
        List<String> warns = new ArrayList<>();
        if (row.getLatestOrderDate() != null && row.getLatestOrderDate().isBefore(today))
        {
            warns.add("按前置期倒推已来不及，需加急");
        }
        if (price.getExpiryDate() != null && price.getExpiryDate().isBefore(expected))
        {
            warns.add("价格在期望到货日前失效");
        }
        if (supply.getMonthlyCapacity() != null && supply.getMonthlyCapacity().signum() > 0
                && qty.compareTo(supply.getMonthlyCapacity()) > 0)
        {
            warns.add("需求数量超过月供应能力 " + supply.getMonthlyCapacity().stripTrailingZeros().toPlainString());
        }
        row.setRiskLevel(warns.isEmpty() ? "OK" : "WARN");
        row.setRiskMessage(String.join("；", warns));
    }

    private SourcingRecommendation baseRow(SupplierMaterial supply, BigDecimal demand, LocalDate expected)
    {
        SourcingRecommendation row = new SourcingRecommendation();
        row.setSupplierMaterialId(supply.getId());
        row.setSupplierId(supply.getSupplierId());
        row.setSupplierPartNo(supply.getSupplierPartNo());
        row.setQualificationStatus(supply.getQualificationStatus());
        row.setPreferredFlag(supply.getPreferredFlag());
        row.setPurchaseUom(supply.getPurchaseUom());
        row.setLeadTime(supply.getLeadTime());
        row.setLeadTimeType(supply.getLeadTimeType());
        row.setMinOrderQty(supply.getMinOrderQty());
        row.setOrderMultiple(supply.getOrderMultiple());
        row.setMonthlyCapacity(supply.getMonthlyCapacity());
        row.setSuggestQty(roundOrderQty(demand, supply.getMinOrderQty(), supply.getOrderMultiple()));
        row.setLatestOrderDate(subtractLeadTime(expected, supply.getLeadTime(), supply.getLeadTimeType()));
        Supplier supplier = supplierService.selectSupplierById(supply.getSupplierId());
        if (supplier != null)
        {
            row.setSupplierCode(supplier.getSupplierCode());
            row.setSupplierName(supplier.getSupplierName());
        }
        return row;
    }

    /**
     * 按 MOQ 与采购倍数圆整：先抬到 MOQ，再向上取整到倍数的整数倍
     */
    private BigDecimal roundOrderQty(BigDecimal demand, BigDecimal moq, BigDecimal multiple)
    {
        BigDecimal qty = demand;
        if (moq != null && qty.compareTo(moq) < 0)
        {
            qty = moq;
        }
        if (multiple != null && multiple.signum() > 0)
        {
            qty = qty.divide(multiple, 0, RoundingMode.CEILING).multiply(multiple);
        }
        return qty.setScale(6, RoundingMode.HALF_UP);
    }

    /**
     * 按前置期倒推最晚下单日；工作日口径跳过周六周日
     */
    private LocalDate subtractLeadTime(LocalDate expected, Integer leadTime, String leadTimeType)
    {
        if (expected == null)
        {
            return null;
        }
        int days = leadTime == null ? 0 : Math.max(leadTime, 0);
        if ("WORKDAY".equals(leadTimeType))
        {
            LocalDate date = expected;
            int remaining = days;
            while (remaining > 0)
            {
                date = date.minusDays(1);
                DayOfWeek weekDay = date.getDayOfWeek();
                if (weekDay != DayOfWeek.SATURDAY && weekDay != DayOfWeek.SUNDAY)
                {
                    remaining--;
                }
            }
            return date;
        }
        return expected.minusDays(days);
    }

    private BigDecimal qty(SourcingRecommendation row)
    {
        return row.getSuggestQty() == null ? BigDecimal.ZERO : row.getSuggestQty();
    }

    private void block(SourcingRecommendation row, String reason)
    {
        row.setRiskLevel("BLOCK");
        row.setBlockedReason(reason);
        row.setRiskMessage(reason);
    }

    private int riskRank(String riskLevel)
    {
        if ("OK".equals(riskLevel))
        {
            return 0;
        }
        if ("WARN".equals(riskLevel))
        {
            return 1;
        }
        return 2;
    }

    /**
     * 载入当天生效的分配策略（同供货关系多组时取优先级最高的一条）
     */
    private Map<Long, SupplierSourceRule> loadRuleMap(Long materialId, LocalDate today)
    {
        List<SupplierSourceRule> rules = supplierSourceRuleMapper.selectList(new LambdaQueryWrapper<SupplierSourceRule>()
                .eq(SupplierSourceRule::getMaterialId, materialId)
                .eq(SupplierSourceRule::getStatus, "ACTIVE")
                .le(SupplierSourceRule::getEffectiveDate, today)
                .ge(SupplierSourceRule::getExpiryDate, today)
                .orderByAsc(SupplierSourceRule::getPriority));
        Map<Long, SupplierSourceRule> map = new HashMap<>();
        for (SupplierSourceRule rule : rules)
        {
            map.putIfAbsent(rule.getSupplierMaterialId(), rule);
        }
        return map;
    }

    /**
     * 供货列表回填供应商/物料展示字段与有效价格条数
     */
    private void fillSupplyDisplay(List<SupplierMaterial> records)
    {
        if (records == null || records.isEmpty())
        {
            return;
        }
        Set<Long> materialIds = new HashSet<>();
        Set<Long> supplyIds = new HashSet<>();
        for (SupplierMaterial record : records)
        {
            materialIds.add(record.getMaterialId());
            supplyIds.add(record.getId());
        }
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(materialIds);
        Map<Long, Integer> priceCounts = new HashMap<>();
        QueryWrapper<SupplierPrice> countWrapper = new QueryWrapper<>();
        countWrapper.select("supplier_material_id", "count(*) as cnt")
                .in("supplier_material_id", supplyIds)
                .eq("price_status", "ACTIVE")
                .groupBy("supplier_material_id");
        for (Map<String, Object> row : supplierPriceMapper.selectMaps(countWrapper))
        {
            Object idValue = row.get("supplier_material_id");
            Object countValue = row.get("cnt");
            if (idValue != null && countValue != null)
            {
                priceCounts.put(Long.valueOf(idValue.toString()), Integer.valueOf(countValue.toString()));
            }
        }
        for (SupplierMaterial record : records)
        {
            Material material = materials.get(record.getMaterialId());
            if (material != null)
            {
                record.setMaterialCode(material.getMaterialCode());
                record.setMaterialName(material.getMaterialName());
                record.setSpecModel(material.getSpecModel());
            }
            Supplier supplier = supplierService.selectSupplierById(record.getSupplierId());
            if (supplier != null)
            {
                record.setSupplierCode(supplier.getSupplierCode());
                record.setSupplierName(supplier.getSupplierName());
            }
            record.setPriceCount(priceCounts.getOrDefault(record.getId(), 0));
        }
    }

    /**
     * 价格列表回填供货关系上的供应商/物料/采购单位与合约号
     */
    private void fillPriceDisplay(List<SupplierPrice> records)
    {
        if (records == null || records.isEmpty())
        {
            return;
        }
        Set<Long> supplyIds = new HashSet<>();
        Set<Long> agreementIds = new HashSet<>();
        for (SupplierPrice record : records)
        {
            supplyIds.add(record.getSupplierMaterialId());
            if (record.getAgreementId() != null)
            {
                agreementIds.add(record.getAgreementId());
            }
        }
        Map<Long, SupplierMaterial> supplies = new HashMap<>();
        for (SupplierMaterial supply : supplierMaterialMapper.selectBatchIds(supplyIds))
        {
            supplies.put(supply.getId(), supply);
        }
        Set<Long> materialIds = new HashSet<>();
        for (SupplierMaterial supply : supplies.values())
        {
            materialIds.add(supply.getMaterialId());
        }
        Map<Long, Material> materials = materialIds.isEmpty() ? new HashMap<>() : materialInfoFiller.loadMaterials(materialIds);
        Map<Long, Agreement> agreements = new HashMap<>();
        if (!agreementIds.isEmpty())
        {
            for (Agreement agreement : agreementMapper.selectBatchIds(agreementIds))
            {
                agreements.put(agreement.getId(), agreement);
            }
        }
        for (SupplierPrice record : records)
        {
            SupplierMaterial supply = supplies.get(record.getSupplierMaterialId());
            if (supply == null)
            {
                continue;
            }
            record.setSupplierId(supply.getSupplierId());
            record.setMaterialId(supply.getMaterialId());
            record.setPurchaseUom(supply.getPurchaseUom());
            Material material = materials.get(supply.getMaterialId());
            if (material != null)
            {
                record.setMaterialCode(material.getMaterialCode());
                record.setMaterialName(material.getMaterialName());
            }
            Supplier supplier = supplierService.selectSupplierById(supply.getSupplierId());
            if (supplier != null)
            {
                record.setSupplierName(supplier.getSupplierName());
            }
            Agreement agreement = record.getAgreementId() == null ? null : agreements.get(record.getAgreementId());
            if (agreement != null)
            {
                record.setAgreementNo(agreement.getAgreementNo());
            }
        }
    }

    private String formatRange(BigDecimal min, BigDecimal max)
    {
        String lower = min == null ? "0" : min.stripTrailingZeros().toPlainString();
        String upper = max == null ? "∞" : max.stripTrailingZeros().toPlainString();
        return lower + " ~ " + upper;
    }
}
