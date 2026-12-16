package com.bory.gad.asset.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.asset.domain.AssetCategory;
import com.bory.gad.asset.domain.AssetChangeRecord;
import com.bory.gad.asset.domain.AssetConstants;
import com.bory.gad.asset.domain.AssetDepreciationDetail;
import com.bory.gad.asset.domain.AssetInfo;
import com.bory.gad.asset.domain.vo.AssetControlCardVO;
import com.bory.gad.asset.mapper.AssetCategoryMapper;
import com.bory.gad.asset.mapper.AssetChangeRecordMapper;
import com.bory.gad.asset.mapper.AssetDepreciationDetailMapper;
import com.bory.gad.asset.mapper.AssetInfoMapper;
import com.bory.gad.asset.service.IAssetBridgeService;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 资产域桥接服务实现：只读候选/管制卡聚合 + 引入状态回写。
 * <p>
 * 所有查询显式带 company_id 与 del_flag 口径（自定义条件由 MP 逻辑删除插件补充 del_flag）；
 * 引入状态回写使用条件更新（introduce_status = 0），保证并发下同一资产只会被一个设备抢占。
 * </p>
 *
 * @author bory
 */
@Service
public class AssetBridgeServiceImpl implements IAssetBridgeService
{
    private static final String STATUS_SCRAPPED = "SCRAPPED";

    private static final String ENTRY_CHARGE = "CHARGE";

    private static final String ENTRY_REVERSAL = "REVERSAL";

    private static final String DEL_FLAG_DELETED = "2";

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private AssetCategoryMapper categoryMapper;

    @Autowired
    private AssetDepreciationDetailMapper depreciationDetailMapper;

    @Autowired
    private AssetChangeRecordMapper changeRecordMapper;

    @Override
    public IPage<AssetInfo> pageUnintroducedAssets(Page<AssetInfo> page, List<String> categoryCodes, String keyword)
    {
        List<String> includes = new ArrayList<>();
        List<String> excludes = new ArrayList<>();
        if (categoryCodes != null)
        {
            for (String raw : categoryCodes)
            {
                String code = StringUtils.trim(raw);
                if (StringUtils.isEmpty(code))
                {
                    continue;
                }
                if (code.startsWith("!"))
                {
                    excludes.add(code.substring(1));
                }
                else
                {
                    includes.add(code);
                }
            }
        }
        if (includes.isEmpty())
        {
            throw new ServiceException("设备菜单未配置可引入的资产分类范围");
        }
        LambdaQueryWrapper<AssetInfo> wrapper = new LambdaQueryWrapper<AssetInfo>()
                .eq(AssetInfo::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID)
                .eq(AssetInfo::getIntroduceStatus, 0)
                .ne(AssetInfo::getAssetStatus, STATUS_SCRAPPED)
                .isNotNull(AssetInfo::getCategoryCode);
        wrapper.and(w ->
        {
            boolean first = true;
            for (String prefix : includes)
            {
                if (!first)
                {
                    w.or();
                }
                w.likeRight(AssetInfo::getCategoryCode, prefix);
                first = false;
            }
        });
        if (!excludes.isEmpty())
        {
            wrapper.and(w ->
            {
                for (String prefix : excludes)
                {
                    w.notLikeRight(AssetInfo::getCategoryCode, prefix);
                }
            });
        }
        if (StringUtils.isNotEmpty(keyword))
        {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(AssetInfo::getAssetCode, kw)
                    .or().like(AssetInfo::getAssetName, kw)
                    .or().like(AssetInfo::getManufacturer, kw)
                    .or().like(AssetInfo::getDeptName, kw));
        }
        wrapper.orderByAsc(AssetInfo::getAssetCode);
        return assetInfoMapper.selectPage(page, wrapper);
    }

    @Override
    public AssetInfo lockAsset(Long assetId)
    {
        if (assetId == null)
        {
            throw new ServiceException("资产ID不能为空");
        }
        AssetInfo asset = assetInfoMapper.selectByIdForUpdate(assetId);
        if (asset == null || DEL_FLAG_DELETED.equals(asset.getDelFlag()))
        {
            throw new ServiceException("资产不存在或已删除：" + assetId);
        }
        return asset;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean markIntroduced(Long assetId)
    {
        int rows = assetInfoMapper.update(null, new LambdaUpdateWrapper<AssetInfo>()
                .eq(AssetInfo::getId, assetId)
                .eq(AssetInfo::getIntroduceStatus, 0)
                .set(AssetInfo::getIntroduceStatus, 1)
                .set(AssetInfo::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(AssetInfo::getUpdateByName, AssetAuditSupport.currentOperatorName()));
        return rows > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetIntroduced(Long assetId)
    {
        assetInfoMapper.update(null, new LambdaUpdateWrapper<AssetInfo>()
                .eq(AssetInfo::getId, assetId)
                .set(AssetInfo::getIntroduceStatus, 0)
                .set(AssetInfo::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(AssetInfo::getUpdateByName, AssetAuditSupport.currentOperatorName()));
    }

    @Override
    public AssetControlCardVO getAssetCardDetail(Long assetId)
    {
        AssetInfo asset = assetId == null ? null : assetInfoMapper.selectById(assetId);
        if (asset == null)
        {
            throw new ServiceException("资产不存在或已删除：" + assetId);
        }
        AssetControlCardVO vo = new AssetControlCardVO();
        vo.setAsset(asset);
        vo.setMainCategoryName(resolveMainCategoryName(asset.getCategoryId()));

        List<AssetDepreciationDetail> depreciations = depreciationDetailMapper.selectList(
                new LambdaQueryWrapper<AssetDepreciationDetail>()
                        .eq(AssetDepreciationDetail::getAssetId, assetId)
                        .orderByDesc(AssetDepreciationDetail::getPeriodMonth)
                        .orderByDesc(AssetDepreciationDetail::getId));
        vo.setDepreciations(depreciations);
        vo.setDepreciatedMonths(countDepreciatedMonths(depreciations));
        vo.setMonthlyDepreciation(resolveMonthlyDepreciation(asset, depreciations));

        vo.setMovements(changeRecordMapper.selectList(new LambdaQueryWrapper<AssetChangeRecord>()
                .eq(AssetChangeRecord::getAssetId, assetId)
                .orderByDesc(AssetChangeRecord::getGmtCreate)
                .orderByDesc(AssetChangeRecord::getId)));
        return vo;
    }

    /** 分类树第一级名称作为“主项类别” */
    private String resolveMainCategoryName(Long categoryId)
    {
        if (categoryId == null)
        {
            return null;
        }
        AssetCategory current = categoryMapper.selectById(categoryId);
        AssetCategory root = current;
        int guard = 0;
        while (current != null && current.getParentId() != null && current.getParentId() > 0 && guard++ < 10)
        {
            AssetCategory parent = categoryMapper.selectById(current.getParentId());
            if (parent == null)
            {
                break;
            }
            root = parent;
            current = parent;
        }
        return root == null ? null : root.getCategoryName();
    }

    private Integer countDepreciatedMonths(List<AssetDepreciationDetail> details)
    {
        int months = 0;
        for (AssetDepreciationDetail detail : details)
        {
            if (ENTRY_CHARGE.equals(detail.getEntryType()))
            {
                months++;
            }
            else if (ENTRY_REVERSAL.equals(detail.getEntryType()))
            {
                months--;
            }
        }
        return Math.max(months, 0);
    }

    /** 最近一期 CHARGE 的月折旧额；无计提记录时按直线法推导 */
    private BigDecimal resolveMonthlyDepreciation(AssetInfo asset, List<AssetDepreciationDetail> details)
    {
        for (AssetDepreciationDetail detail : details)
        {
            if (ENTRY_CHARGE.equals(detail.getEntryType()) && detail.getMonthDepreciationAmount() != null)
            {
                return detail.getMonthDepreciationAmount();
            }
        }
        if (asset.getUsefulLifeMonths() == null || asset.getUsefulLifeMonths() <= 0
                || asset.getOriginalValue() == null)
        {
            return BigDecimal.ZERO;
        }
        BigDecimal residual = asset.getResidualValue() == null ? BigDecimal.ZERO : asset.getResidualValue();
        return asset.getOriginalValue().subtract(residual)
                .divide(BigDecimal.valueOf(asset.getUsefulLifeMonths()), 2, RoundingMode.HALF_UP);
    }
}
