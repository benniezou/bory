package com.bory.asset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.asset.domain.AssetCategory;
import com.bory.asset.domain.AssetCategoryDepreciation;
import com.bory.asset.mapper.AssetCategoryDepreciationMapper;
import com.bory.asset.mapper.AssetCategoryMapper;
import com.bory.asset.service.IAssetCategoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 国标细类分类字典导入（非事务，结果正式落库）。
 * <p>
 * 数据源 classpath:asset-category/national-category.tsv，共 510 条 1~5 级。
 * 首次执行创建 510 条分类 + 503 条默认折旧规则（4 条一级门类与 3 条「不计提」不写规则）；
 * 重复执行全部按编码跳过。生产环境建议由管理员调用 POST /asset/category/import-national。
 * 手工运行：<pre>mvn test -pl bory-admin -Dtest=AssetCategoryNationalIT</pre>
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
@SpringBootTest
class AssetCategoryNationalIT
{
    /** 源表总条数 */
    private static final int TOTAL = 510;

    /** 其中写了默认折旧参数的条数 */
    private static final int WITH_DEPRECIATION = 503;

    /** 「不计提」条数（土地分支：A02 / A0201 / A020101） */
    private static final int NOT_DEPRECIATED = 3;

    @Autowired
    private IAssetCategoryService categoryService;

    @Autowired
    private AssetCategoryMapper categoryMapper;

    @Autowired
    private AssetCategoryDepreciationMapper depreciationMapper;

    @Test
    void importNationalCategories_shouldLoadFullDictionary()
    {
        Map<String, Object> result = categoryService.importNationalCategories();
        int created = (Integer) result.get("created");
        int skipped = (Integer) result.get("skipped");
        assertEquals(TOTAL, created + skipped, "导入条目总数应为 510");
        assertEquals(TOTAL, result.get("total"), "统计中的 total 应为 510");

        if (created == TOTAL)
        {
            // 只有首次全量导入时，折旧规则的条数才可精确断言
            assertEquals(WITH_DEPRECIATION, result.get("depreciationCreated"), "应写入 503 条默认折旧规则");
            assertEquals(NOT_DEPRECIATED, result.get("notDepreciated"), "「不计提」应为 3 条");
        }

        long imported = categoryMapper.selectCount(new LambdaQueryWrapper<AssetCategory>()
                .notLikeRight(AssetCategory::getCategoryCode, "FA_"));
        assertTrue(imported >= TOTAL, "库内国标分类应不少于 510 条，实际 " + imported);

        // 一级门类：单字符编码 + 国标码 + 不写折旧规则
        AssetCategory building = selectByCode("A");
        assertNotNull(building, "一级门类 A 应存在");
        assertEquals(1, building.getCategoryLevel(), "A 应为 1 级");
        assertEquals("A01000000", building.getNationalCode(), "A 的国标码应为 A01000000");
        assertNull(selectRule(building.getId()), "一级门类不应写默认折旧规则");

        // 房屋 20 年 / 残值 5% / 年折旧率 0.0475
        AssetCategory house = selectByCode("A01");
        assertNotNull(house, "二级大类 A01 应存在");
        AssetCategoryDepreciation houseRule = selectRule(house.getId());
        assertNotNull(houseRule, "房屋应写入默认折旧规则");
        assertEquals(240, houseRule.getUsefulLifeMonths(), "房屋年限应为 240 月");
        assertEquals(0, new BigDecimal("5.0000").compareTo(houseRule.getResidualRate()), "房屋残值率应为 5.0000");
        assertEquals(0, new BigDecimal("0.0475").compareTo(houseRule.getAnnualDepreciationRate()),
                "房屋年折旧率应为 0.0475");

        // 五级末级：电子设备 3 年 / 年折旧率 0.31666667
        AssetCategory server = selectByCode("B01010101");
        assertNotNull(server, "五级细类 B01010101 应存在");
        assertEquals(5, server.getCategoryLevel(), "B01010101 应为 5 级");
        assertEquals(0, new BigDecimal("0.31666667").compareTo(selectRule(server.getId()).getAnnualDepreciationRate()),
                "电子设备年折旧率应为 0.31666667");

        // 土地分支：不计提，不写规则
        AssetCategory land = selectByCode("A020101");
        assertNotNull(land, "土地细类 A020101 应存在");
        assertNull(selectRule(land.getId()), "「不计提」分类不应写默认折旧规则");

        // 路径与末级标记：父级必须是非末级
        AssetCategory b010101 = selectByCode("B010101");
        assertEquals(0, b010101.getIsLeaf(), "有下级的分类 is_leaf 应为 0");
        assertTrue(server.getCategoryPath().startsWith(b010101.getCategoryPath()),
                "子级路径应以前缀继承父级路径");
    }

    private AssetCategory selectByCode(String code)
    {
        return categoryMapper.selectOne(new LambdaQueryWrapper<AssetCategory>()
                .eq(AssetCategory::getCategoryCode, code));
    }

    private AssetCategoryDepreciation selectRule(Long categoryId)
    {
        return depreciationMapper.selectOne(new LambdaQueryWrapper<AssetCategoryDepreciation>()
                .eq(AssetCategoryDepreciation::getCategoryId, categoryId)
                .last("LIMIT 1"));
    }
}
