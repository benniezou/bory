package com.bory.asset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.bory.asset.domain.AssetCategory;
import com.bory.asset.domain.dto.AssetCategorySaveDTO;
import com.bory.asset.mapper.AssetCategoryMapper;
import com.bory.asset.service.IAssetCategoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/**
 * 资产分类编码自动生成验证。
 * <p>
 * 规则：一级分类分配 A~Z 中第一个未用字母；下级分类为「上级编码 + 两位序号」，
 * 序号取同级（含已逻辑删除行）尾两位最大值 +1；手工填写编码优先。
 * 本类带 {@link Transactional}，测试结束整体回滚。
 * 手工运行：<pre>mvn test -pl bory-admin -Dtest=AssetCategoryAutoCodeIT</pre>
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
@SpringBootTest
@Transactional
class AssetCategoryAutoCodeIT
{
    @Autowired
    private IAssetCategoryService categoryService;

    @Autowired
    private AssetCategoryMapper categoryMapper;

    private Long idByCode(String code)
    {
        AssetCategory row = categoryMapper.selectByCodeIncludeDeleted(code);
        assertNotNull(row, "分类应已初始化：" + code);
        return row.getId();
    }

    private String codeOf(Long id)
    {
        return categoryMapper.selectById(id).getCategoryCode();
    }

    @Test
    void createChild_shouldAppendNextTwoDigitSequence()
    {
        // A 下现有 A01、A02，自动生成应从 A03 开始递增
        AssetCategorySaveDTO first = new AssetCategorySaveDTO();
        first.setParentId(idByCode("A"));
        first.setCategoryName("自动编码验证-子类一");
        assertEquals("A03", codeOf(categoryService.createCategory(first)), "A 下已有 A01/A02，应生成 A03");

        AssetCategorySaveDTO second = new AssetCategorySaveDTO();
        second.setParentId(idByCode("A"));
        second.setCategoryName("自动编码验证-子类二");
        assertEquals("A04", codeOf(categoryService.createCategory(second)), "连续新增应递增到 A04");
    }

    @Test
    void createRoot_shouldAllocateNextFreeLetter()
    {
        // 一级单字母编码 A~D 已被占用，下一个应为 E
        AssetCategorySaveDTO dto = new AssetCategorySaveDTO();
        dto.setCategoryName("自动编码验证-一级");
        assertEquals("E", codeOf(categoryService.createCategory(dto)), "一级 A~D 已占用，应生成 E");
    }

    @Test
    void createWithManualCode_shouldKeepManualValue()
    {
        AssetCategorySaveDTO dto = new AssetCategorySaveDTO();
        dto.setCategoryName("自动编码验证-手工");
        dto.setCategoryCode("Z9_TEST");
        assertEquals("Z9_TEST", codeOf(categoryService.createCategory(dto)), "手工填写编码应优先于自动生成");
    }
}
