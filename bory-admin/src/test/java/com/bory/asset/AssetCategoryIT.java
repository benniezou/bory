package com.bory.asset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Map;

import com.bory.asset.domain.AssetCategory;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.domain.dto.AssetCategoryDepreciationSaveDTO;
import com.bory.asset.domain.dto.AssetCategoryMoveDTO;
import com.bory.asset.domain.dto.AssetCategorySaveDTO;
import com.bory.asset.domain.dto.AssetInfoSaveDTO;
import com.bory.asset.mapper.AssetCategoryMapper;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.asset.service.IAssetCategoryDepreciationService;
import com.bory.asset.service.IAssetCategoryService;
import com.bory.asset.service.IAssetInfoService;
import com.bory.common.exception.ServiceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/**
 * 固定资产分类字典集成测试
 * <p>
 * 重点覆盖树结构一致性、末级校验、分类默认折旧与资产实际参数的隔离（CAT-013）、
 * 初始分类模板幂等。命名以 IT 结尾，默认 `mvn test` 不执行，手工运行：
 * <pre>mvn test -pl bory-admin -Dtest=AssetCategoryIT</pre>
 * 依赖：已执行 sql/asset_category 下 01、02 脚本。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
@SpringBootTest
class AssetCategoryIT
{
    @Autowired
    private IAssetCategoryService categoryService;

    @Autowired
    private IAssetCategoryDepreciationService depreciationService;

    @Autowired
    private IAssetInfoService assetInfoService;

    @Autowired
    private AssetCategoryMapper categoryMapper;

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    /**
     * 新建分类自动计算层级与路径；移动节点时重算自身层级，并刷新原父级末级标记。
     */
    @Test
    @Transactional
    void createAndMove_shouldMaintainLevelAndPath()
    {
        String suffix = uniqueSuffix();
        Long rootA = createCategory("IT_FA_ROOT_A_" + suffix, "IT 根分类A", null);
        Long childB = createCategory("IT_FA_CHILD_B_" + suffix, "IT 二级B", rootA);
        Long grandC = createCategory("IT_FA_GRAND_C_" + suffix, "IT 三级C", childB);
        Long rootD = createCategory("IT_FA_ROOT_D_" + suffix, "IT 根分类D", null);

        AssetCategory root = categoryMapper.selectById(rootA);
        AssetCategory child = categoryMapper.selectById(childB);
        AssetCategory grand = categoryMapper.selectById(grandC);
        assertEquals(Integer.valueOf(1), root.getCategoryLevel());
        assertEquals("/" + rootA + "/", root.getCategoryPath());
        assertEquals(Integer.valueOf(2), child.getCategoryLevel());
        assertEquals("/" + rootA + "/" + childB + "/", child.getCategoryPath());
        assertEquals(Integer.valueOf(3), grand.getCategoryLevel());
        assertEquals(Integer.valueOf(0), root.getIsLeaf(), "有下级后父节点不能再标记为末级");
        assertEquals(Integer.valueOf(1), grand.getIsLeaf());

        AssetCategoryMoveDTO move = new AssetCategoryMoveDTO();
        move.setId(grandC);
        move.setParentId(rootD);
        categoryService.moveCategory(move);

        AssetCategory moved = categoryMapper.selectById(grandC);
        assertEquals(Integer.valueOf(2), moved.getCategoryLevel(), "移动后层级应按新父级重算");
        assertEquals("/" + rootD + "/" + grandC + "/", moved.getCategoryPath(), "移动后路径必须重写");
        assertEquals(Integer.valueOf(1), categoryMapper.selectById(childB).getIsLeaf(),
                "原父级失去唯一子节点后应恢复末级标记");
        assertEquals(Integer.valueOf(0), categoryMapper.selectById(rootA).getIsLeaf(),
                "原父级仍有下级，保持非末级");
    }

    /**
     * CAT-005：分类编码全局唯一，重复创建必须拒绝。
     */
    @Test
    @Transactional
    void duplicateCategoryCode_shouldBeRejected()
    {
        String code = "IT_FA_DUP_" + uniqueSuffix();
        createCategory(code, "IT 首次创建", null);

        ServiceException error = assertThrows(ServiceException.class,
                () -> createCategory(code, "IT 重复创建", null));
        assertTrue(error.getMessage().contains("已存在"), "重复编码应提示已存在: " + error.getMessage());
    }

    /**
     * CAT-008 / CAT-010：有子分类时禁止删除；存在启用下级时禁止停用父级。
     */
    @Test
    @Transactional
    void parentCategoryDeleteAndDisable_shouldBeGuarded()
    {
        String suffix = uniqueSuffix();
        Long parent = createCategory("IT_FA_GUARD_P_" + suffix, "IT 守卫父级", null);
        createCategory("IT_FA_GUARD_C_" + suffix, "IT 守卫子级", parent);

        ServiceException deleteError = assertThrows(ServiceException.class,
                () -> categoryService.deleteCategory(parent));
        assertTrue(deleteError.getMessage().contains("下级分类"), "有子分类时删除应被拒绝");

        ServiceException disableError = assertThrows(ServiceException.class,
                () -> categoryService.changeStatus(parent, 0));
        assertTrue(disableError.getMessage().contains("先停用下级"), "存在启用下级时停用应被拒绝");
    }

    /**
     * CAT-011：资产只能选择末级分类，中间节点必须拒绝。
     */
    @Test
    @Transactional
    void nonLeafCategory_cannotBeUsedByAsset()
    {
        String suffix = uniqueSuffix();
        Long parent = createCategory("IT_FA_NONLEAF_P_" + suffix, "IT 非末级父级", null);
        createCategory("IT_FA_NONLEAF_C_" + suffix, "IT 非末级子级", parent);

        ServiceException error = assertThrows(ServiceException.class, () -> createAsset(parent));
        assertTrue(error.getMessage().contains("末级"), "中间分类不能用于资产建档: " + error.getMessage());
    }

    /**
     * CAT-012 / CAT-013：分类默认折旧在建档时复制到资产；修改分类默认值不覆盖已建档资产，
     * 只影响之后新建的资产。
     */
    @Test
    @Transactional
    void categoryDefaultDepreciation_shouldSnapshotAndNotOverwriteExistingAsset()
    {
        String suffix = uniqueSuffix();
        Long root = createCategory("IT_FA_DEP_ROOT_" + suffix, "IT 折旧根分类", null);
        Long leaf = createCategory("IT_FA_DEP_LEAF_" + suffix, "IT 折旧末级分类", root);

        saveRule(leaf, 60, "5");
        Long firstAssetId = createAsset(leaf);
        AssetInfo first = assetInfoMapper.selectById(firstAssetId);
        assertEquals(Integer.valueOf(60), first.getUsefulLifeMonths(), "建档应带出分类默认年限");
        assertEquals(0, new BigDecimal("5").compareTo(first.getResidualRate()), "建档应带出分类默认残值率");
        assertEquals("STRAIGHT_LINE", first.getDepreciationMethod());
        assertEquals("NEXT_MONTH", first.getDepreciationStartRule());
        assertEquals("IT_FA_DEP_LEAF_" + suffix, first.getCategoryCode(), "资产应保存分类编码快照");
        assertEquals("IT 折旧末级分类", first.getCategoryName(), "资产应保存分类名称快照");

        // 修改分类默认值：不得回写已建档资产
        saveRule(leaf, 120, "10");
        AssetInfo unchanged = assetInfoMapper.selectById(firstAssetId);
        assertEquals(Integer.valueOf(60), unchanged.getUsefulLifeMonths(),
                "修改分类默认年限不得覆盖历史资产");
        assertEquals(0, new BigDecimal("5").compareTo(unchanged.getResidualRate()),
                "修改分类默认残值率不得覆盖历史资产");

        // 新建资产按新默认值带出
        AssetInfo second = assetInfoMapper.selectById(createAsset(leaf));
        assertEquals(Integer.valueOf(120), second.getUsefulLifeMonths());
        assertEquals(0, new BigDecimal("10").compareTo(second.getResidualRate()));
    }

    /**
     * 分类折旧规则未配置完整时，建档必须提示人工填写，不得擅自填入未确认数值。
     */
    @Test
    @Transactional
    void missingDefaultRule_shouldRequireManualDepreciationValues()
    {
        String suffix = uniqueSuffix();
        Long leaf = createCategory("IT_FA_NORULE_" + suffix, "IT 未配置默认值分类", null);

        ServiceException error = assertThrows(ServiceException.class, () -> createAsset(leaf));
        assertTrue(error.getMessage().contains("预计使用年限"),
                "未配置默认规则时应提示补填年限: " + error.getMessage());
    }

    /**
     * CAT-016：初始化模板按编码幂等，重复执行不得重复创建。
     */
    @Test
    @Transactional
    void seedDefaultCategories_shouldBeIdempotent()
    {
        categoryService.seedDefaultCategories();
        Map<String, Object> second = categoryService.seedDefaultCategories();
        assertEquals(0, ((Integer) second.get("created")).intValue(), "重复初始化不得新建分类");
        assertTrue(((Integer) second.get("skipped")).intValue() > 0, "已存在的分类应计入跳过");
        assertNotNull(categoryMapper.selectOne(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<AssetCategory>()
                .eq(AssetCategory::getCategoryCode, "FA_PRODUCTION")
                .last("LIMIT 1")), "模板一级分类 FA_PRODUCTION 应存在");
    }

    // ------------------------------------------------------------------
    // 辅助方法
    // ------------------------------------------------------------------

    private Long createCategory(String code, String name, Long parentId)
    {
        AssetCategorySaveDTO dto = new AssetCategorySaveDTO();
        dto.setCategoryCode(code);
        dto.setCategoryName(name);
        dto.setParentId(parentId);
        return categoryService.createCategory(dto);
    }

    private void saveRule(Long categoryId, int months, String residualRate)
    {
        AssetCategoryDepreciationSaveDTO dto = new AssetCategoryDepreciationSaveDTO();
        dto.setCategoryId(categoryId);
        dto.setDepreciationMethod("STRAIGHT_LINE");
        dto.setUsefulLifeMonths(months);
        dto.setResidualRate(new BigDecimal(residualRate));
        dto.setDepreciationStartRule("NEXT_MONTH");
        dto.setEnabled(1);
        depreciationService.saveDefaultRule(dto);
    }

    private Long createAsset(Long categoryId)
    {
        AssetInfoSaveDTO dto = new AssetInfoSaveDTO();
        dto.setAssetCode("IT_ASSET_" + uniqueSuffix());
        dto.setAssetName("分类默认值隔离测试资产");
        dto.setAssetCategory("EQUIPMENT");
        dto.setCategoryId(categoryId);
        dto.setAcquisitionType("DOMESTIC");
        dto.setOriginalValue(new BigDecimal("10000.00"));
        return assetInfoService.insertAsset(dto);
    }

    /** 编码允许大写字母/数字/下划线，且必须以大写字母开头 */
    private String uniqueSuffix()
    {
        return String.valueOf(Math.abs(System.nanoTime()));
    }
}
