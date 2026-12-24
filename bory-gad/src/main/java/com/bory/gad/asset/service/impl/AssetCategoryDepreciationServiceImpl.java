package com.bory.gad.asset.service.impl;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.gad.asset.domain.AssetCategory;
import com.bory.gad.asset.domain.AssetCategoryConstants;
import com.bory.gad.asset.domain.AssetCategoryDepreciation;
import com.bory.gad.asset.domain.dto.AssetCategoryDepreciationSaveDTO;
import com.bory.gad.asset.domain.vo.AssetCategoryDepreciationVO;
import com.bory.gad.asset.mapper.AssetCategoryDepreciationMapper;
import com.bory.gad.asset.mapper.AssetCategoryMapper;
import com.bory.gad.asset.service.IAssetCategoryDepreciationService;
import com.bory.gad.asset.service.impl.support.AssetDepreciationRates;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 固定资产分类默认折旧规则 Service 实现
 * <p>
 * 本服务只维护「分类默认值」，不参与正式折旧计算。
 * 资产建档时由资产服务一次性复制为资产自己的实际参数，
 * 之后修改本表不会回写、不会覆盖已建档资产。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
@Service
public class AssetCategoryDepreciationServiceImpl implements IAssetCategoryDepreciationService
{
    private static final int ENABLED = 1;

    private static final int DISABLED = 0;

    @Autowired
    private AssetCategoryDepreciationMapper depreciationMapper;

    @Autowired
    private AssetCategoryMapper categoryMapper;

    @Override
    public AssetCategoryDepreciationVO selectByCategoryId(Long categoryId)
    {
        requireCategory(categoryId);
        AssetCategoryDepreciation rule = selectRule(categoryId);
        return toVO(categoryId, rule);
    }

    @Override
    public AssetCategoryDepreciation selectEnabledByCategoryId(Long categoryId)
    {
        AssetCategoryDepreciation rule = selectRule(categoryId);
        if (rule == null || !Integer.valueOf(ENABLED).equals(rule.getEnabled()))
        {
            return null;
        }
        return rule;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveDefaultRule(AssetCategoryDepreciationSaveDTO dto)
    {
        AssetCategory category = requireCategory(dto.getCategoryId());
        if (!Integer.valueOf(1).equals(category.getIsLeaf()))
        {
            throw new ServiceException("只能为末级分类配置默认折旧规则：" + category.getCategoryName());
        }

        String method = dto.getDepreciationMethod().trim();
        if (!AssetCategoryConstants.ALLOWED_DEPRECIATION_METHODS.contains(method))
        {
            throw new ServiceException("折旧方法暂不支持：" + method + "，第一版仅支持平均年限法");
        }
        String startRule = dto.getDepreciationStartRule().trim();
        if (!AssetCategoryConstants.ALLOWED_START_RULES.contains(startRule))
        {
            throw new ServiceException("折旧起算规则不合法：" + startRule);
        }
        int enabled = dto.getEnabled() == null ? ENABLED : dto.getEnabled();
        if (enabled != ENABLED && enabled != DISABLED)
        {
            throw new ServiceException("是否启用默认折旧参数取值不合法：" + enabled);
        }

        AssetCategoryDepreciation existing = selectRule(dto.getCategoryId());
        // 年折旧率不由前端传入，按最终入库的年限与残值率重算，避免两列口径漂移
        BigDecimal annualRate = AssetDepreciationRates.annualRate(dto.getResidualRate(), dto.getUsefulLifeMonths());
        if (existing == null)
        {
            AssetCategoryDepreciation rule = new AssetCategoryDepreciation();
            rule.setCategoryId(dto.getCategoryId());
            rule.setDepreciationMethod(method);
            rule.setUsefulLifeMonths(dto.getUsefulLifeMonths());
            rule.setResidualRate(dto.getResidualRate());
            rule.setAnnualDepreciationRate(annualRate);
            rule.setDepreciationStartRule(startRule);
            rule.setEnabled(enabled);
            rule.setRemark(dto.getRemark());
            depreciationMapper.insert(rule);
            return;
        }

        LambdaUpdateWrapper<AssetCategoryDepreciation> update =
                new LambdaUpdateWrapper<AssetCategoryDepreciation>()
                        .eq(AssetCategoryDepreciation::getId, existing.getId())
                        .set(AssetCategoryDepreciation::getDepreciationMethod, method)
                        .set(AssetCategoryDepreciation::getUsefulLifeMonths, dto.getUsefulLifeMonths())
                        .set(AssetCategoryDepreciation::getResidualRate, dto.getResidualRate())
                        .set(AssetCategoryDepreciation::getAnnualDepreciationRate, annualRate)
                        .set(AssetCategoryDepreciation::getDepreciationStartRule, startRule)
                        .set(AssetCategoryDepreciation::getEnabled, enabled)
                        .set(AssetCategoryDepreciation::getRemark, dto.getRemark());
        depreciationMapper.update(null, update);
    }

    private AssetCategoryDepreciation selectRule(Long categoryId)
    {
        return depreciationMapper.selectOne(new LambdaQueryWrapper<AssetCategoryDepreciation>()
                .eq(AssetCategoryDepreciation::getCategoryId, categoryId)
                .last("LIMIT 1"));
    }

    private AssetCategory requireCategory(Long categoryId)
    {
        AssetCategory category = categoryId == null ? null : categoryMapper.selectById(categoryId);
        if (category == null)
        {
            throw new ServiceException("资产分类不存在或已删除：" + categoryId);
        }
        return category;
    }

    private AssetCategoryDepreciationVO toVO(Long categoryId, AssetCategoryDepreciation rule)
    {
        AssetCategoryDepreciationVO vo = new AssetCategoryDepreciationVO();
        vo.setCategoryId(categoryId);
        if (rule == null)
        {
            // 未配置时给出方法与起算规则的占位值，但 configured=false，前端必须提示人工填写
            vo.setDepreciationMethod(AssetCategoryConstants.DEFAULT_DEPRECIATION_METHOD);
            vo.setDepreciationStartRule(AssetCategoryConstants.DEFAULT_START_RULE);
            vo.setEnabled(DISABLED);
            vo.setConfigured(false);
            return vo;
        }
        vo.setDepreciationMethod(rule.getDepreciationMethod());
        vo.setUsefulLifeMonths(rule.getUsefulLifeMonths());
        vo.setResidualRate(rule.getResidualRate());
        // 库内已存的直接用；早期手工配置的规则为空，按当前年限/残值率现算，避免页面空白
        vo.setAnnualDepreciationRate(rule.getAnnualDepreciationRate() != null
                ? rule.getAnnualDepreciationRate()
                : AssetDepreciationRates.annualRate(rule.getResidualRate(), rule.getUsefulLifeMonths()));
        vo.setDepreciationStartRule(rule.getDepreciationStartRule());
        vo.setEnabled(rule.getEnabled());
        vo.setRemark(rule.getRemark());
        boolean configured = Integer.valueOf(ENABLED).equals(rule.getEnabled())
                && StringUtils.isNotEmpty(rule.getDepreciationMethod())
                && rule.getUsefulLifeMonths() != null;
        vo.setConfigured(configured);
        return vo;
    }
}
