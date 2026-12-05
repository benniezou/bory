package com.bory.eam;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.asset.domain.AssetCategory;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.mapper.AssetCategoryMapper;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.asset.mapper.AssetRepairRecordMapper;
import com.bory.eam.mapper.EamEquipmentMapper;
import com.bory.eam.service.IEamEquipmentService;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/**
 * EAM 集成测试基类：共享 Spring 上下文与资产测试夹具，全程事务回滚，不污染开发库。
 *
 * @author bory
 * @date 2026-12-05
 */
@SpringBootTest
@Transactional
abstract class AbstractEamIT
{
    @Autowired protected IEamEquipmentService equipmentService;
    @Autowired protected EamEquipmentMapper equipmentMapper;
    @Autowired protected AssetInfoMapper assetInfoMapper;
    @Autowired protected AssetCategoryMapper assetCategoryMapper;
    @Autowired protected AssetRepairRecordMapper assetRepairRecordMapper;

    /** 测试库需存在 B 设备门类分类（层级编码口径 category_code） */
    protected AssetCategory findBCategory()
    {
        // B 门类按层级编码 category_code 匹配（national_code 的 B 分支为 A02xxxxxx，不能作门类口径）
        AssetCategory category = assetCategoryMapper.selectOne(new LambdaQueryWrapper<AssetCategory>()
                .likeRight(AssetCategory::getCategoryCode, "B").eq(AssetCategory::getStatus, 1).last("LIMIT 1"));
        assertNotNull(category, "测试库需存在 B 设备门类分类");
        return category;
    }

    /** 构造一条 B 门类资产（补全必填无默认列，随测试事务回滚） */
    protected AssetInfo newAsset(String code, String status)
    {
        AssetCategory category = findBCategory();
        AssetInfo asset = new AssetInfo();
        asset.setCompanyId(1L);
        asset.setAssetCode(code);
        asset.setAssetName("测试设备-" + code);
        asset.setAssetCategory("通用资产");
        asset.setAcquisitionType("DOMESTIC");
        asset.setUnit("台");
        asset.setCategoryId(category.getId());
        asset.setCategoryCode(category.getCategoryCode());
        asset.setCategoryName(category.getCategoryName());
        asset.setAssetStatus(status);
        asset.setOriginalValue(new BigDecimal("12000.00"));
        asset.setEnableDate(LocalDate.of(2025, 1, 15));
        assetInfoMapper.insert(asset);
        return asset;
    }
}
