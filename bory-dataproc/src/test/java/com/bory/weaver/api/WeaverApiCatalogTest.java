package com.bory.weaver.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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

/** 校验泛微 API 路径总表的格式、唯一性、索引完整性，以及与台账 §1 索引的对应关系。 */
class WeaverApiCatalogTest
{
    @Test
    @DisplayName("目录反射收集覆盖 WeaverApiPaths 全部常量，无遗漏")
    void catalogCoversEveryConstantField() throws Exception
    {
        List<WeaverApiSpec> expected = new ArrayList<>();
        for (Class<?> group : WeaverApiPaths.class.getDeclaredClasses())
        {
            if (!group.getName().contains("$")) { continue; }
            for (Field f : group.getDeclaredFields())
            {
                if (Modifier.isPublic(f.getModifiers()) && Modifier.isStatic(f.getModifiers())
                        && Modifier.isFinal(f.getModifiers()) && f.getType() == String.class)
                {
                    String path = (String) f.get(null);
                    expected.add(new WeaverApiSpec(group.getSimpleName(), f.getName(), path,
                            WeaverApiPaths.prefixKindOf(path), WeaverApiPaths.queryHint(path)));
                }
            }
        }
        assertEquals(expected.size(), WeaverApiCatalog.size(), "目录项数应等于常量字段数");
        assertTrue(WeaverApiCatalog.all().containsAll(expected), "目录应包含每一个常量");
        assertEquals(302, WeaverApiCatalog.size(), "路径总表应覆盖 302 条唯一路径");
        assertEquals(302, WeaverApiCatalog.distinctPathCount(), "本目录不应出现重复路径");
        assertEquals(30, WeaverApiCatalog.categories().size(), "应有 30 个分类");
    }

    @Test
    @DisplayName("所有路径都是规范的纯路径，且前缀体系标注与路径一致")
    void everyPathIsCanonicalPurePath()
    {
        for (WeaverApiSpec spec : WeaverApiCatalog.all())
        {
            String path = spec.path();
            assertTrue(path.startsWith("/"), spec.name() + " 必须以 / 开头: " + path);
            assertFalse(path.contains("?"), spec.name() + " 不得携带查询串: " + path);
            assertFalse(path.contains(" "), spec.name() + " 不得含空格: " + path);
            assertFalse(path.contains("//"), spec.name() + " 不得含连续斜杠: " + path);
            assertFalse(path.contains("%"), spec.name() + " 不得含格式化占位符: " + path);
            assertTrue(spec.name().matches("[A-Z0-9_]+"), spec.name() + " 应为 SCREAMING_SNAKE");
            assertEquals(WeaverApiPaths.prefixKindOf(path), spec.prefixKind(),
                    spec.name() + " 前缀体系标注不一致");
        }
    }

    @Test
    @DisplayName("前缀体系分布与代码真实字面量一致")
    void prefixKindDistribution()
    {
        long sso = WeaverApiCatalog.all().stream()
                .filter(s -> s.prefixKind() == WeaverApiPaths.PrefixKind.SSO).count();
        long openapi = WeaverApiCatalog.all().stream()
                .filter(s -> s.prefixKind() == WeaverApiPaths.PrefixKind.OPENAPI).count();
        long relative = WeaverApiCatalog.all().stream()
                .filter(s -> s.prefixKind() == WeaverApiPaths.PrefixKind.API_RELATIVE).count();
        long legacy = WeaverApiCatalog.all().stream()
                .filter(s -> s.prefixKind() == WeaverApiPaths.PrefixKind.LEGACY).count();
        assertEquals(3, sso);
        assertEquals(7, openapi);
        assertEquals(157, relative);
        assertEquals(135, legacy);
    }

    @Test
    @DisplayName("同一分类内常量名唯一")
    void namesAreUniqueWithinCategory()
    {
        Set<String> seen = new HashSet<>();
        for (WeaverApiSpec spec : WeaverApiCatalog.all())
        {
            assertTrue(seen.add(spec.category() + "." + spec.name()), "重复常量: " + spec);
        }
    }

    @Test
    @DisplayName("台账 §1 中已落地的 10 个 E10 绝对路径均已收录")
    void landedE10AbsolutePathsArePresent()
    {
        List<String> landed = List.of(
                "/papi/sso/oauth2.0/authorize",
                "/papi/sso/oauth2.0/accessToken",
                "/papi/sso/oauth2.0/profile",
                "/papi/openapi/api/hrm/restful/syncDepartment",
                "/papi/openapi/api/ebuilder/form/dataset/v2/getAllDataCount",
                "/papi/openapi/api/ebuilder/form/dataset/v2/saveFormData",
                "/papi/openapi/api/ebuilder/form/dataset/v2/updateFormData",
                "/papi/openapi/api/ebuilder/form/dataset/v2/deleteData",
                "/papi/openapi/api/ebuilder/form/dataset/v2/getDataById",
                "/papi/openapi/api/ebuilder/form/dataset/v2/getAllData");
        for (String path : landed)
        {
            assertTrue(WeaverApiCatalog.contains(path), "缺少已落地路径: " + path);
            assertFalse(WeaverApiCatalog.byPath(path).isEmpty());
        }
    }

    @Test
    @DisplayName("台账 §1 中 L1–L4/F1/P1 六个 SDK 对应接口按 {host}={baseUrl}/papi/openapi 归一后收录")
    void sdkRelativePathsArePresentAfterNormalization()
    {
        String hostPrefix = "/papi/openapi";
        List<String> ledgerPaths = List.of(
                "/papi/openapi/api/ebuilder/form/formcfg/list/v1/listInit",
                "/papi/openapi/api/ebuilder/form/formcfg/list/permission/v1/getList",
                "/papi/openapi/api/ebuilder/form/formcfg/list/v1/getListDatas",
                "/papi/openapi/api/ebuilder/form/formcfg/list/listFilter/v1/getSearchFilters",
                "/papi/openapi/api/ebuilder/form/dataset/v1/getFields",
                "/papi/openapi/api/ebuilder/form/dataset/v1/getDetail");
        for (String ledger : ledgerPaths)
        {
            assertTrue(ledger.startsWith(hostPrefix), "台账路径应为 /papi/openapi 绝对路径: " + ledger);
            String relative = ledger.substring(hostPrefix.length());
            assertTrue(WeaverApiCatalog.contains(relative), "缺少 SDK 对应路径: " + relative);
        }
    }

    @Test
    @DisplayName("台账 §1 中 V1-1–V1-5 五个 v1 老接口不落地、不进目录")
    void legacyV1EndpointsAreNotInCatalog()
    {
        List<String> legacy = List.of(
                "/papi/openapi/api/ebuilder/form/dataset/v1/getDataById",
                "/papi/openapi/api/ebuilder/form/dataset/v1/getAllData",
                "/papi/openapi/api/ebuilder/form/dataset/v1/deleteData",
                "/papi/openapi/api/ebuilder/form/dataset/v1/saveFormData",
                "/papi/openapi/api/ebuilder/form/dataset/v1/getAllDataCount");
        for (String path : legacy)
        {
            assertFalse(WeaverApiCatalog.contains(path), "老接口不应进目录: " + path);
            assertFalse(WeaverApiCatalog.contains(path.replace("/papi/openapi", "")),
                    "老接口归一后也不应进目录: " + path);
        }
    }

    @Test
    @DisplayName("按路径 / 按分类索引与全量目录一致")
    void indexesAreConsistent()
    {
        assertEquals(WeaverApiCatalog.size(),
                WeaverApiCatalog.categories().stream()
                        .mapToInt(c -> WeaverApiCatalog.byCategory(c).size()).sum());
        assertEquals(WeaverApiCatalog.distinctPathCount(), WeaverApiCatalog.paths().size());
        assertEquals(WeaverApiCatalog.size(), WeaverApiCatalog.paths().stream()
                .mapToInt(p -> WeaverApiCatalog.byPath(p).size()).sum());
        assertTrue(WeaverApiCatalog.paths().containsAll(
                WeaverApiCatalog.all().stream().map(WeaverApiSpec::path).toList()));
        for (String category : WeaverApiCatalog.categories())
        {
            assertTrue(WeaverApiCatalog.byCategory(category).stream()
                    .allMatch(s -> s.category().equals(category)));
        }
    }

    @Test
    @DisplayName("查询参数提示可反查，未知路径返回空列表，非法路径被拒绝")
    void queryHintsUnknownPathAndMalformedSpec()
    {
        assertTrue(WeaverApiCatalog.byPath("/not/exists").isEmpty());
        assertTrue(WeaverApiCatalog.byCategory("NotExists").isEmpty());
        assertFalse(WeaverApiCatalog.contains("/not/exists"));
        assertFalse(WeaverApiPaths.queryHint("/api/attend/web/open/check").isEmpty());
        assertTrue(WeaverApiPaths.queryHint("/papi/sso/oauth2.0/authorize").isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> new WeaverApiSpec("X", "Y", "/api/x?a=1",
                        WeaverApiPaths.PrefixKind.API_RELATIVE, ""));
        assertThrows(IllegalArgumentException.class,
                () -> new WeaverApiSpec("X", "Y", "/api/doc/v2/attList/%s",
                        WeaverApiPaths.PrefixKind.API_RELATIVE, ""));
        assertThrows(IllegalArgumentException.class,
                () -> new WeaverApiSpec("X", "Y", "/papi/sso/oauth2.0/authorize",
                        WeaverApiPaths.PrefixKind.LEGACY, ""));
    }

    @Test
    @DisplayName("E10 风格归一视图：302 条归一路径唯一，且与已落地绝对路径零冲突")
    void e10AbsoluteNormalizationIsUniqueAndNonConflicting()
    {
        assertEquals(302, WeaverApiCatalog.e10AbsolutePaths().size(), "归一视图不应出现重复路径");
        for (WeaverApiSpec spec : WeaverApiCatalog.all())
        {
            assertTrue(WeaverApiCatalog.byE10Absolute(spec.e10AbsolutePath()).contains(spec),
                    "归一索引应可反查: " + spec.name());
        }
        Set<String> absolute = new HashSet<>();
        for (WeaverApiSpec spec : WeaverApiCatalog.all())
        {
            if (spec.prefixKind() == WeaverApiPaths.PrefixKind.SSO
                    || spec.prefixKind() == WeaverApiPaths.PrefixKind.OPENAPI)
            {
                absolute.add(spec.path());
            }
        }
        assertEquals(10, absolute.size());
        for (WeaverApiSpec legacy : WeaverApiCatalog.e9Legacy())
        {
            assertFalse(absolute.contains(legacy.e10AbsolutePath()),
                    "E9 遗留归一路径不得与已落地 E10 绝对路径冲突: " + legacy.e10AbsolutePath());
        }
    }

    @Test
    @DisplayName("E10 文档支撑 16 条，E9 遗留 286 条，两者互补")
    void documentedAndE9LegacyCounts()
    {
        long documented = WeaverApiCatalog.all().stream().filter(WeaverApiSpec::e10Documented).count();
        assertEquals(16, documented);
        assertEquals(286, WeaverApiCatalog.e9LegacyCount());
        assertEquals(WeaverApiCatalog.size(), documented + WeaverApiCatalog.e9LegacyCount());
        assertTrue(WeaverApiCatalog.e9Legacy().stream().noneMatch(WeaverApiSpec::e10Documented));
    }

    @Test
    @DisplayName("L1–L4/F1/P1 六条相对路径归一后正好等于台账 §1 的 /papi/openapi 写法")
    void sdkRelativePathsNormalizeToLedgerAbsolutePaths()
    {
        List<String> ledgerPaths = List.of(
                "/papi/openapi/api/ebuilder/form/formcfg/list/v1/listInit",
                "/papi/openapi/api/ebuilder/form/formcfg/list/permission/v1/getList",
                "/papi/openapi/api/ebuilder/form/formcfg/list/v1/getListDatas",
                "/papi/openapi/api/ebuilder/form/formcfg/list/listFilter/v1/getSearchFilters",
                "/papi/openapi/api/ebuilder/form/dataset/v1/getFields",
                "/papi/openapi/api/ebuilder/form/dataset/v1/getDetail");
        for (String ledger : ledgerPaths)
        {
            String relative = ledger.substring(WeaverApiPaths.E10_HOST_PREFIX.length());
            assertTrue(WeaverApiCatalog.contains(relative), "缺少相对路径: " + relative);
            assertEquals(ledger, WeaverApiPaths.e10Absolute(relative));
            assertEquals(1, WeaverApiCatalog.byE10Absolute(ledger).size());
        }
    }

    @Test
    @DisplayName("归一方法幂等、绝对路径原样返回，非法输入被拒绝")
    void e10AbsoluteIsIdempotentAndRejectsMalformed()
    {
        assertEquals("/papi/sso/oauth2.0/authorize",
                WeaverApiPaths.e10Absolute("/papi/sso/oauth2.0/authorize"));
        assertEquals("/papi/openapi/workflow/v2/create",
                WeaverApiPaths.e10Absolute("/workflow/v2/create"));
        assertEquals(WeaverApiPaths.e10Absolute("/api/doc/document/v2/create"),
                WeaverApiPaths.e10Absolute(WeaverApiPaths.e10Absolute("/api/doc/document/v2/create")));
        assertThrows(IllegalArgumentException.class, () -> WeaverApiPaths.e10Absolute(null));
        assertThrows(IllegalArgumentException.class, () -> WeaverApiPaths.e10Absolute("no-leading-slash"));
    }

    @Test
    @DisplayName("302 条路径全部固化 HTTP method，且 BY_METHOD 索引与全量一致")
    void everyPathHasFixedHttpMethod()
    {
        for (WeaverApiSpec spec : WeaverApiCatalog.all())
        {
            assertNotNull(spec.method(), "缺少 HTTP method: " + spec.name());
            assertEquals(WeaverApiPaths.methodOf(spec.path()), spec.method());
            assertTrue(WeaverApiCatalog.byMethod(spec.method()).contains(spec));
        }
        assertEquals(WeaverApiCatalog.size(),
                WeaverApiCatalog.methodCount(WeaverApiPaths.HttpMethod.GET)
                        + WeaverApiCatalog.methodCount(WeaverApiPaths.HttpMethod.POST));
    }

    @Test
    @DisplayName("HTTP method 分布与代码真实调用一致：POST 235 / GET 67")
    void httpMethodDistributionMatchesRealCalls()
    {
        assertEquals(235, WeaverApiCatalog.methodCount(WeaverApiPaths.HttpMethod.POST));
        assertEquals(67, WeaverApiCatalog.methodCount(WeaverApiPaths.HttpMethod.GET));
        // 已落地 E10 绝对路径：OPENAPI 7 + SSO POST 2 = 9 POST，A1 为 GET（浏览器授权跳转）
        long papiPost = WeaverApiCatalog.all().stream()
                .filter(s -> s.path().startsWith("/papi/"))
                .filter(s -> s.method() == WeaverApiPaths.HttpMethod.POST).count();
        long papiGet = WeaverApiCatalog.all().stream()
                .filter(s -> s.path().startsWith("/papi/"))
                .filter(s -> s.method() == WeaverApiPaths.HttpMethod.GET).count();
        assertEquals(9, papiPost);
        assertEquals(1, papiGet);
    }

    @Test
    @DisplayName("固化结果与台账 §1 文档「请求方式」一致（20 POST + A1 GET）")
    void httpMethodAgreesWithLedgerRequestMethod()
    {
        assertEquals(WeaverApiPaths.HttpMethod.GET,
                WeaverApiPaths.methodOf("/papi/sso/oauth2.0/authorize"));
        List<String> ledgerPost = List.of(
                "/papi/sso/oauth2.0/accessToken",
                "/papi/sso/oauth2.0/profile",
                "/papi/openapi/api/hrm/restful/syncDepartment",
                "/papi/openapi/api/ebuilder/form/dataset/v2/getAllDataCount",
                "/papi/openapi/api/ebuilder/form/dataset/v2/saveFormData",
                "/papi/openapi/api/ebuilder/form/dataset/v2/updateFormData",
                "/papi/openapi/api/ebuilder/form/dataset/v2/deleteData",
                "/papi/openapi/api/ebuilder/form/dataset/v2/getDataById",
                "/papi/openapi/api/ebuilder/form/dataset/v2/getAllData",
                "/api/ebuilder/form/formcfg/list/v1/listInit",
                "/api/ebuilder/form/formcfg/list/permission/v1/getList",
                "/api/ebuilder/form/formcfg/list/v1/getListDatas",
                "/api/ebuilder/form/formcfg/list/listFilter/v1/getSearchFilters",
                "/api/ebuilder/form/dataset/v1/getFields",
                "/api/ebuilder/form/dataset/v1/getDetail");
        for (String path : ledgerPost)
        {
            assertEquals(WeaverApiPaths.HttpMethod.POST, WeaverApiPaths.methodOf(path),
                    "台账文档标 POST，代码反查不一致: " + path);
        }
    }

    @Test
    @DisplayName("未收录路径不推断 HTTP method，直接拒绝")
    void methodOfRejectsUncataloguedPath()
    {
        assertThrows(IllegalArgumentException.class, () -> WeaverApiPaths.methodOf("/not/exists"));
        assertThrows(IllegalArgumentException.class, () -> WeaverApiPaths.methodOf(null));
        assertTrue(WeaverApiCatalog.byMethod(WeaverApiPaths.HttpMethod.GET).stream()
                .allMatch(s -> s.method() == WeaverApiPaths.HttpMethod.GET));
    }
}
