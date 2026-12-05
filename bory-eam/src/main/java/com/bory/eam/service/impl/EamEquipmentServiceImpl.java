package com.bory.eam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.asset.domain.AssetCategory;
import com.bory.asset.domain.AssetEquipmentInfo;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.mapper.AssetCategoryMapper;
import com.bory.asset.mapper.AssetEquipmentInfoMapper;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.common.exception.ServiceException;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.dto.AssetImportQuery;
import com.bory.eam.domain.vo.AssetImportCandidateVO;
import com.bory.eam.domain.vo.AssetImportResultVO;
import com.bory.eam.mapper.EamEquipmentMapper;
import com.bory.eam.service.IEamEquipmentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.List;

/**
 * 设备档案服务实现：从固定资产 B 门类引入设备并生成快照。
 *
 * @author bory
 */
@Service
public class EamEquipmentServiceImpl implements IEamEquipmentService
{
    /** 资产报废状态 */
    private static final String STATUS_SCRAPPED = "SCRAPPED";

    /** B 设备门类编码前缀 */
    private static final String CATEGORY_PREFIX_B = "B";

    @Autowired
    private EamEquipmentMapper equipmentMapper;

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private AssetCategoryMapper assetCategoryMapper;

    @Autowired
    private AssetEquipmentInfoMapper assetEquipmentInfoMapper;

    @Override
    public List<AssetImportCandidateVO> selectImportCandidates(AssetImportQuery query)
    {
        // 用副本承载条件，不改入参（避免重复调用时转义结果被二次转义）
        AssetImportQuery cond = new AssetImportQuery();
        cond.setCategoryId(query == null ? null : query.getCategoryId());
        cond.setKeyword(escapeLike(query == null ? null : query.getKeyword()));
        if (cond.getCategoryId() != null)
        {
            // 前置校验：分类不存在或不在 B 子树时明确报错，避免静默空列表
            AssetCategory category = assetCategoryMapper.selectById(cond.getCategoryId());
            if (category == null || !isEquipmentCategory(category))
            {
                throw new ServiceException("分类不存在或不属于设备门类(B)");
            }
        }
        return equipmentMapper.selectImportCandidates(cond);
    }

    @Override
    @Transactional
    public AssetImportResultVO importEquipments(List<Long> assetIds)
    {
        if (assetIds == null || assetIds.isEmpty())
        {
            throw new ServiceException("请选择要引入的资产");
        }
        AssetImportResultVO result = new AssetImportResultVO();
        List<AssetImportResultVO.SkipItem> skipped = new ArrayList<>();
        int success = 0;
        for (Long assetId : assetIds)
        {
            AssetInfo asset = assetId == null ? null : assetInfoMapper.selectById(assetId);
            if (asset == null)
            {
                skipped.add(skip(assetId, null, null, "资产不存在"));
                continue;
            }
            AssetCategory category = asset.getCategoryId() == null ? null
                    : assetCategoryMapper.selectById(asset.getCategoryId());
            if (category == null || !isEquipmentCategory(category))
            {
                skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), "分类不在设备门类(B)"));
                continue;
            }
            if (STATUS_SCRAPPED.equals(asset.getAssetStatus()))
            {
                skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), "资产已报废"));
                continue;
            }
            Long exists = equipmentMapper.selectCount(new LambdaQueryWrapper<EamEquipment>()
                    .eq(EamEquipment::getAssetId, assetId));
            if (exists != null && exists > 0)
            {
                skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), "已引入设备"));
                continue;
            }
            AssetEquipmentInfo extension = assetEquipmentInfoMapper.selectOne(
                    new LambdaQueryWrapper<AssetEquipmentInfo>()
                            .eq(AssetEquipmentInfo::getAssetId, assetId).last("LIMIT 1"));
            try
            {
                equipmentMapper.insert(buildSnapshot(asset, category, extension));
                success++;
            }
            catch (DuplicateKeyException e)
            {
                // 并发或跨公司同编号等唯一键冲突：降级为跳过，不拖垮整批（部分成功语义）
                skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), "已引入设备"));
            }
        }
        result.setSuccessCount(success);
        result.setSkipCount(skipped.size());
        result.setSkipped(skipped);
        return result;
    }

    @Override
    public EamEquipment buildSnapshot(AssetInfo asset, AssetCategory category, AssetEquipmentInfo extension)
    {
        EamEquipment eq = new EamEquipment();
        eq.setCompanyId(asset.getCompanyId());
        // 工厂/工厂编码仅资产设备扩展表持有，扩展缺失时取默认值
        eq.setFactoryId(extension != null && extension.getFactoryId() != null ? extension.getFactoryId() : 0L);
        eq.setPlantCode(extension != null && extension.getPlantCode() != null ? extension.getPlantCode() : "");
        eq.setAssetId(asset.getId());
        eq.setEquipCode(asset.getAssetCode());
        eq.setAssetName(asset.getAssetName());
        eq.setCategoryId(category.getId());
        eq.setCategoryCode(category.getCategoryCode());
        eq.setCategoryName(category.getCategoryName());
        eq.setModelSpec(extension != null && extension.getEquipmentModel() != null
                ? extension.getEquipmentModel() : asset.getSpecModel());
        eq.setManufacturer(extension != null && extension.getManufacturer() != null
                ? extension.getManufacturer() : asset.getBrand());
        eq.setSerialNo(extension != null && extension.getSerialNumber() != null
                ? extension.getSerialNumber() : asset.getSerialNo());
        eq.setUnit(asset.getUnit());
        eq.setEnableDate(extension != null && extension.getCommissionDate() != null
                ? extension.getCommissionDate()
                : (asset.getEnableDate() != null ? asset.getEnableDate() : asset.getPurchaseDate()));
        eq.setAssetValue(asset.getOriginalValue());
        eq.setResponsiblePerson(asset.getCustodianName());
        eq.setStatus(mapStatus(asset.getAssetStatus()));
        return eq;
    }

    @Override
    public String mapStatus(String assetStatus)
    {
        if ("IDLE".equals(assetStatus))
        {
            return "STANDBY";
        }
        if ("REPAIRING".equals(assetStatus))
        {
            return "REPAIRING";
        }
        return "RUNNING";
    }

    /** 分类是否属于 B 设备门类（层级编码口径 category_code，而非国标码 national_code） */
    private boolean isEquipmentCategory(AssetCategory category)
    {
        return category.getCategoryCode() != null && category.getCategoryCode().startsWith(CATEGORY_PREFIX_B);
    }

    /** LIKE 关键字转义：剔首尾空格并转义通配符，避免 % _ 被当通配符匹配 */
    private String escapeLike(String keyword)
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

    private AssetImportResultVO.SkipItem skip(Long assetId, String code, String name, String reason)
    {
        AssetImportResultVO.SkipItem item = new AssetImportResultVO.SkipItem();
        item.setAssetId(assetId);
        item.setAssetCode(code);
        item.setAssetName(name);
        item.setReason(reason);
        return item;
    }
}
