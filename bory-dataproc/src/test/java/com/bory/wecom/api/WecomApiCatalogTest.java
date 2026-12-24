package com.bory.wecom.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 校验 API 路径总表的格式、唯一性与目录索引完整性。 */
class WecomApiCatalogTest
{
    @Test
    @DisplayName("目录反射收集覆盖 WecomApiPaths 全部常量，无遗漏")
    void catalogCoversEveryConstantField() throws Exception
    {
        List<WecomApiSpec> expected = new ArrayList<>();
        for (Class<?> group : WecomApiPaths.class.getDeclaredClasses())
        {
            for (Field f : group.getDeclaredFields())
            {
                if (Modifier.isStatic(f.getModifiers()) && Modifier.isFinal(f.getModifiers())
                        && f.getType() == String.class)
                {
                    expected.add(new WecomApiSpec(group.getSimpleName(), f.getName(), (String) f.get(null)));
                }
            }
        }
        assertEquals(expected.size(), WecomApiCatalog.size(), "目录项数应等于常量字段数");
        assertTrue(WecomApiCatalog.all().containsAll(expected), "目录应包含每一个常量");
        assertTrue(WecomApiCatalog.size() >= 380, "路径总表不应被意外清空");
    }

    @Test
    @DisplayName("所有路径都是规范的纯 /cgi-bin/ 路径")
    void everyPathIsCanonicalPurePath()
    {
        for (WecomApiSpec spec : WecomApiCatalog.all())
        {
            String path = spec.path();
            assertTrue(path.startsWith("/cgi-bin/"), spec.name() + " 必须以 /cgi-bin/ 开头: " + path);
            assertFalse(path.contains("?"), spec.name() + " 不得携带查询串: " + path);
            assertFalse(path.contains(" "), spec.name() + " 不得含空格: " + path);
            assertFalse(path.contains("//"), spec.name() + " 不得含连续斜杠: " + path);
            assertFalse(path.contains("%"), spec.name() + " 不得含格式化占位符: " + path);
            assertEquals(path.toLowerCase(java.util.Locale.ROOT), path, spec.name() + " 应全小写");
        }
    }

    @Test
    @DisplayName("同一分类内常量名唯一")
    void namesAreUniqueWithinCategory()
    {
        Set<String> seen = new HashSet<>();
        for (WecomApiSpec spec : WecomApiCatalog.all())
        {
            assertTrue(seen.add(spec.category() + "." + spec.name()), "重复常量: " + spec);
        }
    }

    @Test
    @DisplayName("关键业务路径均已收录")
    void knownPathsArePresent()
    {
        List<String> known = List.of(
                "/cgi-bin/gettoken",
                "/cgi-bin/getcallbackip",
                "/cgi-bin/get_jsapi_ticket",
                "/cgi-bin/message/send",
                "/cgi-bin/message/recall",
                "/cgi-bin/department/list",
                "/cgi-bin/department/simplelist",
                "/cgi-bin/user/simplelist",
                "/cgi-bin/user/list",
                "/cgi-bin/user/get",
                "/cgi-bin/user/list_id",
                "/cgi-bin/tag/list",
                "/cgi-bin/media/upload",
                "/cgi-bin/externalcontact/get",
                "/cgi-bin/externalcontact/groupchat/list",
                "/cgi-bin/checkin/getcheckindata",
                "/cgi-bin/oa/gettemplatedetail",
                "/cgi-bin/kf/servicer/list",
                "/cgi-bin/webhook/send");
        for (String path : known)
        {
            assertTrue(WecomApiCatalog.contains(path), "缺少官方路径: " + path);
            assertFalse(WecomApiCatalog.byPath(path).isEmpty());
        }
    }

    @Test
    @DisplayName("按路径 / 按分类索引与全量目录一致")
    void indexesAreConsistent()
    {
        assertEquals(WecomApiCatalog.size(),
                WecomApiCatalog.categories().stream()
                        .mapToInt(c -> WecomApiCatalog.byCategory(c).size()).sum());
        assertEquals(WecomApiCatalog.distinctPathCount(), WecomApiCatalog.paths().size());
        assertEquals(WecomApiCatalog.size(), WecomApiCatalog.paths().stream()
                .mapToInt(p -> WecomApiCatalog.byPath(p).size()).sum());
        assertTrue(WecomApiCatalog.paths().containsAll(
                WecomApiCatalog.all().stream().map(WecomApiSpec::path).toList()));
        for (String category : WecomApiCatalog.categories())
        {
            assertTrue(WecomApiCatalog.byCategory(category).stream()
                    .allMatch(s -> s.category().equals(category)));
        }
    }

    @Test
    @DisplayName("未知路径返回空列表，且非法路径被拒绝")
    void unknownPathAndMalformedSpec()
    {
        assertTrue(WecomApiCatalog.byPath("/cgi-bin/not/exists").isEmpty());
        assertTrue(WecomApiCatalog.byCategory("NotExists").isEmpty());
        assertFalse(WecomApiCatalog.contains("/cgi-bin/not/exists"));
        assertThrows(IllegalArgumentException.class,
                () -> new WecomApiSpec("X", "Y", "/cgi-bin/x?a=1"));
        assertThrows(IllegalArgumentException.class,
                () -> new WecomApiSpec("X", "Y", "/other/path"));
    }
}
