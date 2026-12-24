package com.bory.purchase.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.purchase.domain.SupplierMaterial;
import com.bory.purchase.domain.SupplierPrice;
import com.bory.purchase.domain.SupplierSourceRule;
import com.bory.purchase.domain.vo.SourcingRecommendation;
import com.bory.purchase.domain.vo.SourcingRequest;

/**
 * 供货能力、采购价格、分配策略与智能选商 Service 接口
 *
 * @author bory
 * @date 2026-11-29
 */
public interface IPurchaseSourcingService
{
    /**
     * 分页查询供货能力（按供应商/物料/供货资格筛选）
     */
    IPage<SupplierMaterial> selectSupplyPage(Page<SupplierMaterial> page, SupplierMaterial query);

    /**
     * 新增/修改供货能力（同供应商同物料唯一）
     */
    Long saveSupply(SupplierMaterial supply);

    /**
     * 删除供货能力（级联逻辑删其价格与策略）
     */
    void deleteSupplies(Long[] ids);

    /**
     * 分页查询阶梯价格
     */
    IPage<SupplierPrice> selectPricePage(Page<SupplierPrice> page, SupplierPrice query);

    /**
     * 新增/修改阶梯价格（供货资格校验 + 区间/有效期防重叠）
     */
    Long savePrice(SupplierPrice price);

    /**
     * 删除阶梯价格
     */
    void deletePrices(Long[] ids);

    /**
     * 查询某物料的供应商分配策略
     */
    List<SupplierSourceRule> selectRules(Long materialId);

    /**
     * 保存某物料的分配策略（先删后插；FIXED_RATE 组内合计必须 100%）
     */
    void saveRules(Long materialId, String allocationGroup, List<SupplierSourceRule> rules);

    /**
     * 智能选商试算：合格供应商 → 用量圆整 → 有效阶梯价 → 含税换算 → 交期/产能风险 → 排序
     */
    List<SourcingRecommendation> evaluate(SourcingRequest request);
}
