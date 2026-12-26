package com.bory.fms.asset.gateway;

import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.port.AssetArchivePort;
import com.bory.fms.asset.domain.AssetCategory;
import com.bory.fms.asset.domain.AssetInfo;
import com.bory.fms.asset.mapper.AssetCategoryMapper;
import com.bory.fms.asset.mapper.AssetInfoMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * {@link AssetArchivePort} 的 FMS 侧适配（EAM-02：EAM 只经端口读写资产档案）。
 * <p>
 * 沿用 AssetInfoMapper/AssetCategoryMapper 的既有查询与逻辑删除语义：
 * {@code selectById} 过滤已删资产/分类，{@code selectByIdForUpdate} 不过滤 del_flag 由调用方校验；
 * 状态写入保持稀疏 update（只写状态与审计列），不触碰设备侧字段。
 * </p>
 *
 * @author bory
 * @date 2026-12-26
 */
@Component
public class AssetArchivePortImpl implements AssetArchivePort
{
    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private AssetCategoryMapper assetCategoryMapper;

    @Override
    public AssetSnapshot findAssetById(Long assetId)
    {
        if (assetId == null)
        {
            return null;
        }
        return toSnapshot(assetInfoMapper.selectById(assetId));
    }

    @Override
    public AssetSnapshot lockAssetById(Long assetId)
    {
        if (assetId == null)
        {
            return null;
        }
        return toSnapshot(assetInfoMapper.selectByIdForUpdate(assetId));
    }

    @Override
    public Map<Long, AssetDerived> findAssetDerivedByIds(Collection<Long> assetIds)
    {
        if (assetIds == null || assetIds.isEmpty())
        {
            return Collections.emptyMap();
        }
        List<Long> ids = assetIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (ids.isEmpty())
        {
            return Collections.emptyMap();
        }
        List<AssetInfo> rows = assetInfoMapper.selectList(new LambdaQueryWrapper<AssetInfo>()
                .select(AssetInfo::getId, AssetInfo::getCategoryId, AssetInfo::getCategoryName,
                        AssetInfo::getUnit, AssetInfo::getOriginalValue)
                .in(AssetInfo::getId, ids));
        if (rows == null || rows.isEmpty())
        {
            return Collections.emptyMap();
        }
        Map<Long, AssetDerived> derivedById = new LinkedHashMap<>();
        for (AssetInfo row : rows)
        {
            if (row == null || row.getId() == null)
            {
                continue;
            }
            AssetDerived derived = new AssetDerived();
            derived.setId(row.getId());
            derived.setCategoryId(row.getCategoryId());
            derived.setCategoryName(row.getCategoryName());
            derived.setUnit(row.getUnit());
            derived.setOriginalValue(row.getOriginalValue());
            derivedById.put(row.getId(), derived);
        }
        return derivedById;
    }

    @Override
    public AssetCategoryRef findCategoryById(Long categoryId)
    {
        if (categoryId == null)
        {
            return null;
        }
        return toCategoryRef(assetCategoryMapper.selectById(categoryId));
    }

    @Override
    public List<Long> findAssetIdsByCategoryTree(Long categoryId)
    {
        if (categoryId == null)
        {
            return Collections.emptyList();
        }
        AssetCategory category = assetCategoryMapper.selectById(categoryId);
        List<Long> categoryIds;
        if (category == null || Integer.valueOf(1).equals(category.getIsLeaf())
                || category.getCategoryPath() == null || category.getCategoryPath().trim().isEmpty())
        {
            categoryIds = List.of(categoryId);
        }
        else
        {
            List<AssetCategory> subtree = assetCategoryMapper.selectList(new LambdaQueryWrapper<AssetCategory>()
                    .likeRight(AssetCategory::getCategoryPath, category.getCategoryPath()));
            if (subtree == null || subtree.isEmpty())
            {
                categoryIds = List.of(categoryId);
            }
            else
            {
                categoryIds = subtree.stream().map(AssetCategory::getId)
                        .filter(Objects::nonNull).distinct().collect(Collectors.toList());
            }
        }
        List<AssetInfo> assets = assetInfoMapper.selectList(new LambdaQueryWrapper<AssetInfo>()
                .select(AssetInfo::getId)
                .in(AssetInfo::getCategoryId, categoryIds));
        if (assets == null || assets.isEmpty())
        {
            return Collections.emptyList();
        }
        return assets.stream().map(AssetInfo::getId).filter(Objects::nonNull)
                .distinct().collect(Collectors.toList());
    }

    @Override
    public List<AssetSnapshot> findEquipmentImportCandidates(String keyword, Long categoryId)
    {
        String escaped = escapeLike(keyword);
        List<AssetInfo> rows = assetInfoMapper.selectEquipmentImportCandidates(escaped, categoryId);
        if (rows == null || rows.isEmpty())
        {
            return Collections.emptyList();
        }
        return rows.stream().map(AssetArchivePortImpl::toSnapshot).filter(Objects::nonNull).collect(Collectors.toList());
    }

    @Override
    public int updateAssetStatus(Long assetId, String assetStatus, String operator,
            String operatorName, Date modified)
    {
        if (assetId == null)
        {
            return 0;
        }
        return assetInfoMapper.update(null, new LambdaUpdateWrapper<AssetInfo>()
                .eq(AssetInfo::getId, assetId)
                .set(AssetInfo::getAssetStatus, assetStatus)
                .set(AssetInfo::getUpdateBy, operator)
                .set(AssetInfo::getUpdateByName, operatorName)
                .set(AssetInfo::getGmtModified, modified));
    }

    /** LIKE 关键字转义：剔首尾空格并转义通配符，避免 % _ 被当通配符匹配 */
    private static String escapeLike(String keyword)
    {
        if (keyword == null)
        {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.isEmpty())
        {
            return null;
        }
        return trimmed.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static AssetSnapshot toSnapshot(AssetInfo asset)
    {
        if (asset == null)
        {
            return null;
        }
        AssetSnapshot snapshot = new AssetSnapshot();
        snapshot.setId(asset.getId());
        snapshot.setAssetCode(asset.getAssetCode());
        snapshot.setAssetName(asset.getAssetName());
        snapshot.setAliasName(asset.getAliasName());
        snapshot.setAssetCategory(asset.getAssetCategory());
        snapshot.setCategoryId(asset.getCategoryId());
        snapshot.setCategoryCode(asset.getCategoryCode());
        snapshot.setCategoryName(asset.getCategoryName());
        snapshot.setSpecModel(asset.getSpecModel());
        snapshot.setSerialNo(asset.getSerialNo());
        snapshot.setNameplateNo(asset.getNameplateNo());
        snapshot.setBrand(asset.getBrand());
        snapshot.setManufacturer(asset.getManufacturer());
        snapshot.setAgent(asset.getAgent());
        snapshot.setUnit(asset.getUnit());
        snapshot.setPurchaseDate(asset.getPurchaseDate());
        snapshot.setEnableDate(asset.getEnableDate());
        snapshot.setAcquisitionType(asset.getAcquisitionType());
        snapshot.setTaxType(asset.getTaxType());
        snapshot.setOriginalValue(asset.getOriginalValue());
        snapshot.setResidualRate(asset.getResidualRate());
        snapshot.setResidualValue(asset.getResidualValue());
        snapshot.setAccumulatedDepreciation(asset.getAccumulatedDepreciation());
        snapshot.setNetValue(asset.getNetValue());
        snapshot.setUsefulLifeMonths(asset.getUsefulLifeMonths());
        snapshot.setDepreciationMethod(asset.getDepreciationMethod());
        snapshot.setDepreciationStartRule(asset.getDepreciationStartRule());
        snapshot.setDepreciationStartDate(asset.getDepreciationStartDate());
        snapshot.setDepreciationExpireDate(asset.getDepreciationExpireDate());
        snapshot.setDepreciationExpired(asset.getDepreciationExpired());
        snapshot.setDeptId(asset.getDeptId());
        snapshot.setDeptName(asset.getDeptName());
        snapshot.setCustodianId(asset.getCustodianId());
        snapshot.setCustodianName(asset.getCustodianName());
        snapshot.setResponsiblePerson(asset.getResponsiblePerson());
        snapshot.setSiteId(asset.getSiteId());
        snapshot.setSiteName(asset.getSiteName());
        snapshot.setAssetStatus(asset.getAssetStatus());
        snapshot.setMgmtCategory(asset.getMgmtCategory());
        snapshot.setIntroduceStatus(asset.getIntroduceStatus());
        snapshot.setUpdateByName(asset.getUpdateByName());
        snapshot.setDelFlag(asset.getDelFlag());
        snapshot.setCreateBy(asset.getCreateBy());
        snapshot.setGmtCreate(asset.getGmtCreate());
        snapshot.setUpdateBy(asset.getUpdateBy());
        snapshot.setGmtModified(asset.getGmtModified());
        snapshot.setRemark(asset.getRemark());
        return snapshot;
    }

    private static AssetCategoryRef toCategoryRef(AssetCategory category)
    {
        if (category == null)
        {
            return null;
        }
        AssetCategoryRef ref = new AssetCategoryRef();
        ref.setId(category.getId());
        ref.setParentId(category.getParentId());
        ref.setCategoryCode(category.getCategoryCode());
        ref.setCategoryName(category.getCategoryName());
        ref.setCategoryPath(category.getCategoryPath());
        ref.setIsLeaf(category.getIsLeaf());
        return ref;
    }
}
