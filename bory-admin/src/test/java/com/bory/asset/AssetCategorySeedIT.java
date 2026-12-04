package com.bory.asset;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.asset.domain.AssetCategory;
import com.bory.asset.mapper.AssetCategoryMapper;
import com.bory.asset.service.IAssetCategoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 固定资产分类模板初始化（非事务，结果正式落库）。
 * <p>
 * 首次执行创建 66 条初始分类；重复执行全部按编码跳过，不覆盖管理员修改。
 * 手工运行：<pre>mvn test -pl bory-admin -Dtest=AssetCategorySeedIT</pre>
 * 生产环境建议由管理员调用 POST /asset/category/seed，避免把初始化动作混入测试。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
@SpringBootTest
class AssetCategorySeedIT
{
    private static final int TEMPLATE_SIZE = 66;

    @Autowired
    private IAssetCategoryService categoryService;

    @Autowired
    private AssetCategoryMapper categoryMapper;

    @Test
    void seedDefaultCategories_shouldCreateFullTemplate()
    {
        Map<String, Object> result = categoryService.seedDefaultCategories();
        int created = (Integer) result.get("created");
        int skipped = (Integer) result.get("skipped");
        assertEquals(TEMPLATE_SIZE, created + skipped, "模板条目数与初始化统计应一致");

        long seeded = categoryMapper.selectCount(new LambdaQueryWrapper<AssetCategory>()
                .likeRight(AssetCategory::getCategoryCode, "FA_"));
        assertEquals(TEMPLATE_SIZE, seeded, "初始化后 FA_ 前缀分类应完整存在");
    }
}
