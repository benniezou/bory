package com.bory.site;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.site.domain.Site;
import com.bory.site.domain.dto.SiteFormDTO;
import com.bory.site.mapper.SiteMapper;
import com.bory.site.service.ISiteService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/**
 * 地点编码自动生成验证。
 * <p>
 * 规则：一级地点分配 A~Z 中第一个未用字母；下级地点为「上级编码 + 两位序号」，
 * 序号取同级存活编码尾两位最大值 +1；手工填写编码优先。
 * 唯一索引 uk_site_code 建在生成列 code_active 上，只约束未删除行，已删编码可复用。
 * 本类带 {@link Transactional}，测试结束整体回滚。
 * 手工运行：<pre>mvn test -pl bory-admin -Dtest=SiteAutoCodeIT</pre>
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
@SpringBootTest
@Transactional
class SiteAutoCodeIT
{
    @Autowired
    private ISiteService siteService;

    @Autowired
    private SiteMapper siteMapper;

    private String codeOf(Long id)
    {
        Site row = siteMapper.selectById(id);
        assertNotNull(row, "地点应已创建");
        return row.getSiteCode();
    }

    private SiteFormDTO newForm(String siteName, Long parentId)
    {
        SiteFormDTO dto = new SiteFormDTO();
        dto.setSiteName(siteName);
        dto.setParentId(parentId);
        dto.setPrimaryUsage("GENERAL");
        return dto;
    }

    @Test
    void createRoot_shouldAllocateNextFreeLetter()
    {
        // 期望值 = 当前第一个未被存活一级占用的单字母
        String expected = null;
        for (char letter = 'A'; letter <= 'Z'; letter++)
        {
            String candidate = String.valueOf(letter);
            if (siteMapper.selectCount(new LambdaQueryWrapper<Site>()
                    .eq(Site::getSiteCode, candidate)) == 0)
            {
                expected = candidate;
                break;
            }
        }
        assertNotNull(expected, "A-Z 应至少有一个可用字母");

        String code = codeOf(siteService.insertSite(newForm("自动编码验证-一级", 0L)));
        assertEquals(expected, code, "一级地点应分配第一个未用字母");
    }

    @Test
    void createChild_shouldAppendNextTwoDigitSequence()
    {
        // 手工建测试父节点，隔离对现有树的影响（测试事务回滚）
        SiteFormDTO parentForm = newForm("自动编码验证-父节点", 0L);
        parentForm.setSiteCode("ITLOC1");
        Long parentId = siteService.insertSite(parentForm);

        String first = codeOf(siteService.insertSite(newForm("自动编码验证-子一", parentId)));
        assertEquals("ITLOC101", first, "父编码 ITLOC1 下首个自动编码应为 ITLOC101");

        String second = codeOf(siteService.insertSite(newForm("自动编码验证-子二", parentId)));
        assertEquals("ITLOC102", second, "连续新增应递增到 ITLOC102");
    }

    @Test
    void createWithManualCode_shouldKeepManualValue()
    {
        SiteFormDTO dto = newForm("自动编码验证-手工", 0L);
        dto.setSiteCode("ITLOCMAN");
        assertEquals("ITLOCMAN", codeOf(siteService.insertSite(dto)), "手工填写编码应优先于自动生成");
    }

    @Test
    void deletedCode_shouldBeReusable()
    {
        // 地点唯一索引只约束未删除行：删除后同编码应可再次创建
        SiteFormDTO dto = newForm("自动编码验证-复用", 0L);
        dto.setSiteCode("ITLOCREUSE");
        Long id = siteService.insertSite(dto);
        siteService.deleteSite(id, "自动编码验证删除");

        SiteFormDTO again = newForm("自动编码验证-复用二", 0L);
        again.setSiteCode("ITLOCREUSE");
        Long newId = assertDoesNotThrow(() -> siteService.insertSite(again),
                "已删除地点的编码应允许复用");
        assertEquals("ITLOCREUSE", codeOf(newId));
        assertTrue(newId > 0);
    }
}
