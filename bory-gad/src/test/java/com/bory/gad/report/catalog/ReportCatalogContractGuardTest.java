package com.bory.gad.report.catalog;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.gad.report.catalog.constants.ReportCategoryPermissions;
import com.bory.gad.report.catalog.constants.ReportDatasetFieldPermissions;
import com.bory.gad.report.catalog.constants.ReportDatasetPermissions;
import com.bory.gad.report.catalog.constants.ReportDefinitionPermissions;
import com.bory.gad.report.catalog.constants.ReportDefinitionVersionPermissions;
import com.bory.gad.report.catalog.constants.ReportMetricPermissions;
import com.bory.gad.report.catalog.domain.ReportCategory;
import com.bory.gad.report.catalog.domain.ReportDataset;
import com.bory.gad.report.catalog.domain.ReportDatasetField;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.domain.ReportDefinitionVersion;
import com.bory.gad.report.catalog.domain.ReportMetric;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** GAD-11 批次9A 契约守卫：29 权限常量/菜单 6C+23F/6 表逐字 DDL/6 控制器 29 端点与 @PreAuthorize/只读版本接口/禁物理删除。 */
class ReportCatalogContractGuardTest {

    private static final List<Class<?>> PERMISSION_CLASSES = List.of(
            ReportCategoryPermissions.class,
            ReportDefinitionPermissions.class,
            ReportDefinitionVersionPermissions.class,
            ReportDatasetPermissions.class,
            ReportDatasetFieldPermissions.class,
            ReportMetricPermissions.class);

    private static final Map<String, Integer> EXPECTED_ENDPOINTS = new LinkedHashMap<>();

    static {
        EXPECTED_ENDPOINTS.put("ReportCategoryController", 5);
        EXPECTED_ENDPOINTS.put("ReportDefinitionController", 7);
        EXPECTED_ENDPOINTS.put("ReportDefinitionVersionController", 2);
        EXPECTED_ENDPOINTS.put("ReportDatasetController", 5);
        EXPECTED_ENDPOINTS.put("ReportDatasetFieldController", 5);
        EXPECTED_ENDPOINTS.put("ReportMetricController", 5);
    }

    private static final Map<String, String> EXPECTED_ROOTS = new LinkedHashMap<>();

    static {
        EXPECTED_ROOTS.put("ReportCategoryController", "/gad/report/category");
        EXPECTED_ROOTS.put("ReportDefinitionController", "/gad/report/definition");
        EXPECTED_ROOTS.put("ReportDefinitionVersionController",
                "/gad/report/definition-version");
        EXPECTED_ROOTS.put("ReportDatasetController", "/gad/report/dataset");
        EXPECTED_ROOTS.put("ReportDatasetFieldController", "/gad/report/dataset-field");
        EXPECTED_ROOTS.put("ReportMetricController", "/gad/report/metric");
    }

    private static final List<String> EXPECTED_TABLES = List.of(
            "gad_report_category",
            "gad_report_definition",
            "gad_report_definition_version",
            "gad_report_dataset",
            "gad_report_dataset_field",
            "gad_report_metric");

    private static final List<String> EXPECTED_UNIQUE_KEYS = List.of(
            "uk_gad_report_category",
            "uk_gad_report_definition",
            "uk_gad_report_definition_version",
            "uk_gad_report_dataset",
            "uk_gad_report_dataset_field",
            "uk_gad_report_metric");

    private static Path repoRoot() {
        Path dir = Paths.get("").toAbsolutePath();
        for (int i = 0; i < 6 && dir != null; i++) {
            if (Files.exists(dir.resolve("sql/migration/20261217_gad11_catalog_menu.sql"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException(
                "未找到仓库根目录（sql/migration/20261217_gad11_catalog_menu.sql）");
    }

    private static String read(Path relative) {
        try {
            String text = Files.readString(repoRoot().resolve(relative), StandardCharsets.UTF_8);
            return text.replace("\r\n", "\n");
        } catch (IOException ex) {
            throw new IllegalStateException("读取文件失败：" + relative, ex);
        }
    }

    private static int countOccurrences(String text, String token) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(token, index)) >= 0) {
            count++;
            index += token.length();
        }
        return count;
    }

    private static Set<String> permissionConstants() {
        Set<String> values = new LinkedHashSet<>();
        for (Class<?> type : PERMISSION_CLASSES) {
            for (Field field : type.getDeclaredFields()) {
                int modifiers = field.getModifiers();
                if (Modifier.isStatic(modifiers) && Modifier.isFinal(modifiers)
                        && field.getType() == String.class) {
                    field.setAccessible(true);
                    try {
                        values.add((String) field.get(null));
                    } catch (IllegalAccessException ex) {
                        throw new IllegalStateException(ex);
                    }
                }
            }
        }
        return values;
    }

    private static Map<String, String> permissionRefs() {
        Map<String, String> refs = new LinkedHashMap<>();
        for (Class<?> type : PERMISSION_CLASSES) {
            for (Field field : type.getDeclaredFields()) {
                int modifiers = field.getModifiers();
                if (Modifier.isStatic(modifiers) && Modifier.isFinal(modifiers)
                        && field.getType() == String.class) {
                    field.setAccessible(true);
                    try {
                        refs.put(type.getSimpleName() + "." + field.getName(),
                                (String) field.get(null));
                    } catch (IllegalAccessException ex) {
                        throw new IllegalStateException(ex);
                    }
                }
            }
        }
        return refs;
    }

    private static List<String> matchGroups(String text, String regex, int group) {
        Matcher matcher = Pattern.compile(regex).matcher(text);
        List<String> values = new ArrayList<>();
        while (matcher.find()) {
            values.add(matcher.group(group));
        }
        return values;
    }

    private static String entityTable(Class<?> entity) {
        TableName annotation = entity.getAnnotation(TableName.class);
        assertNotNull(annotation, entity.getName() + " 缺少 @TableName");
        return annotation.value();
    }

    private static String ddlBlock(String source, String table) {
        String startToken = "CREATE TABLE IF NOT EXISTS " + table + " (";
        int start = source.indexOf(startToken);
        assertTrue(start >= 0, "原文 DDL 缺少建表块：" + table);
        int end = source.indexOf(";", start);
        assertTrue(end > start, "原文 DDL 建表块缺少分号结尾：" + table);
        return source.substring(start, end + 1);
    }

    @Test
    void permissionConstants_are29UniqueReportCodesWithExpectedDomainCounts() {
        Set<String> permissions = permissionConstants();
        assertEquals(29, permissions.size(), "权限常量必须为 29 个且不重复");
        Pattern pattern = Pattern.compile("^gad:report:[a-z-]+:[a-z-]+$");
        for (String permission : permissions) {
            assertTrue(pattern.matcher(permission).matches(), "权限码格式不正确：" + permission);
            assertTrue(permission.startsWith("gad:report:"), "权限码必须属于 gad:report 域");
        }
        Map<String, Integer> perDomain = new LinkedHashMap<>();
        for (String permission : permissions) {
            perDomain.merge(permission.split(":")[2], 1, Integer::sum);
        }
        assertEquals(5, perDomain.get("category"));
        assertEquals(7, perDomain.get("definition"));
        assertEquals(2, perDomain.get("definition-version"));
        assertEquals(5, perDomain.get("dataset"));
        assertEquals(5, perDomain.get("dataset-field"));
        assertEquals(5, perDomain.get("metric"));
        assertEquals(6, perDomain.size(), "权限域必须为 6 个");
        assertTrue(permissions.contains("gad:report:definition:new-version"),
                "缺少版本升级权限码");
        assertTrue(permissions.contains("gad:report:definition-version:query"),
                "缺少版本历史查询权限码");
    }

    @Test
    void entities_mapToSixTablesWithAssignedIdAnnotations() {
        Set<String> tables = new TreeSet<>(List.of(
                entityTable(ReportCategory.class),
                entityTable(ReportDefinition.class),
                entityTable(ReportDefinitionVersion.class),
                entityTable(ReportDataset.class),
                entityTable(ReportDatasetField.class),
                entityTable(ReportMetric.class)));
        assertEquals(new TreeSet<>(EXPECTED_TABLES), tables, "6 个实体应映射到本批规定的 6 张表");
        for (String entity : List.of("ReportCategory", "ReportDefinition",
                "ReportDefinitionVersion", "ReportDataset", "ReportDatasetField",
                "ReportMetric")) {
            String source = read(Path.of(
                    "bory-gad/src/main/java/com/bory/gad/report/catalog/domain/" + entity + ".java"));
            assertTrue(source.contains("@TableId(value = \"id\", type = IdType.ASSIGN_ID)"),
                    entity + " 主键必须为 @TableId(value=\"id\", type=IdType.ASSIGN_ID)");
            assertTrue(source.contains("@TableField(") || source.contains("@TableId"),
                    entity + " 必须显式声明字段映射");
        }
        String fieldSource = read(Path.of(
                "bory-gad/src/main/java/com/bory/gad/report/catalog/domain/ReportDatasetField.java"));
        assertFalse(fieldSource.contains("companyId"),
                "数据集字段表无 company_id，不应声明 companyId 字段");
    }

    @Test
    void schemaSql_matchesSixTablesUniqueKeysAndVerbatimDdl() {
        String sql = read(Path.of("sql/migration/20261217_gad11_catalog_schema.sql"));
        assertEquals(6, matchGroups(sql, "(?m)^CREATE TABLE IF NOT EXISTS ", 0).size(),
                "建表脚本应包含 6 张表");
        assertTrue(sql.contains("SET NAMES utf8mb4"));
        assertTrue(sql.contains("回滚"), "建表脚本头部应包含回滚说明");
        for (String table : EXPECTED_TABLES) {
            assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS " + table + " ("),
                    "建表脚本缺少表：" + table);
            assertTrue(sql.contains("DROP TABLE IF EXISTS " + table + ";"),
                    "回滚脚本缺少表：" + table);
        }
        for (String key : EXPECTED_UNIQUE_KEYS) {
            assertTrue(sql.contains(key), "建表脚本缺少唯一键：" + key);
        }
        assertTrue(sql.indexOf("DROP TABLE IF EXISTS gad_report_metric;")
                        < sql.indexOf("DROP TABLE IF EXISTS gad_report_category;"),
                "回滚顺序应与建表顺序相反");

        String source = read(Path.of("deploy/gad/02-DDL/原文/批次12-GAD-11行政报表中心.sql"));
        for (String table : EXPECTED_TABLES) {
            String block = ddlBlock(source, table);
            assertTrue(block.contains("ENGINE=InnoDB DEFAULT CHARSET=utf8mb4"),
                    "原文建表块缺少引擎/字符集：" + table);
            assertTrue(sql.contains(block),
                    "建表脚本未逐字照抄原文 CREATE TABLE 完整块（含索引与注释）：" + table);
        }
    }

    @Test
    void menuSql_hasSixCAndTwentyThreeFMenusMatchingPermissions() {
        String sql = read(Path.of("sql/migration/20261217_gad11_catalog_menu.sql"));
        Set<String> permissions = permissionConstants();

        List<String> menuPermissions = matchGroups(sql, "'(gad:report:[a-z-]+:[a-z-]+)'", 1);
        assertEquals(29, menuPermissions.size(), "菜单种子权限码行数必须等于 29");
        assertEquals(permissions, new LinkedHashSet<>(menuPermissions),
                "菜单权限码必须与 Java 常量一一对应");

        List<String> pagePermissions = matchGroups(sql, "'(gad:report:[a-z-]+:list)'", 1);
        assertEquals(List.of(
                        "gad:report:category:list",
                        "gad:report:definition:list",
                        "gad:report:definition-version:list",
                        "gad:report:dataset:list",
                        "gad:report:dataset-field:list",
                        "gad:report:metric:list"),
                pagePermissions, "6 个 C 页面权限顺序必须为 category/definition/definition-version/dataset/dataset-field/metric");
        assertEquals(6, pagePermissions.size(), "C 页面权限应为 6 个");
        assertEquals(23, menuPermissions.size() - pagePermissions.size(), "F 按钮权限应为 23 个");

        List<String> menuIds = matchGroups(sql, "(?:SELECT|UNION ALL SELECT) (74\\d\\d)\\b", 1);
        assertEquals(29, menuIds.size(), "菜单行数必须为 29（6 C + 23 F）");
        TreeSet<Integer> distinctIds = new TreeSet<>();
        for (String menuId : menuIds) {
            distinctIds.add(Integer.parseInt(menuId));
        }
        assertEquals(29, distinctIds.size(), "菜单 ID 不可重复");
        assertEquals(7400, distinctIds.first());
        assertEquals(7454, distinctIds.last());
        Set<Integer> expectedIds = new TreeSet<>(List.of(
                7400, 7401, 7402, 7403, 7404,
                7410, 7411, 7412, 7413, 7414, 7415, 7416,
                7420, 7421,
                7430, 7431, 7432, 7433, 7434,
                7440, 7441, 7442, 7443, 7444,
                7450, 7451, 7452, 7453, 7454));
        assertEquals(expectedIds, distinctIds, "菜单 ID 必须落在 7400-7454 规定段内");
        for (Integer id : distinctIds) {
            assertTrue(id >= 7400 && id <= 7499, "菜单 ID 必须在 7400-7499 段内：" + id);
        }

        List<String> orders = matchGroups(sql, "(21[2-7])(?: AS order_num|, 'report-)", 1);
        assertEquals(List.of("212", "213", "214", "215", "216", "217"), orders,
                "C 页面 order_num 必须按域顺序从 212 连续递增至 217");

        List<String> paths = new ArrayList<>(
                new LinkedHashSet<>(matchGroups(sql, "'(report-[a-z-]+)'", 1)));
        assertEquals(Set.of(
                        "report-category",
                        "report-definition",
                        "report-definition-version",
                        "report-dataset",
                        "report-dataset-field",
                        "report-metric"),
                new LinkedHashSet<>(paths), "C 页面路径应为 6 个规定的域路径");
        Set<String> components = new LinkedHashSet<>(
                matchGroups(sql, "'(gad/report/catalog/[a-z-]+/index)'", 1));
        assertEquals(Set.of(
                        "gad/report/catalog/category/index",
                        "gad/report/catalog/definition/index",
                        "gad/report/catalog/definition-version/index",
                        "gad/report/catalog/dataset/index",
                        "gad/report/catalog/dataset-field/index",
                        "gad/report/catalog/metric/index"),
                components, "C 页面组件路径应为 6 个规定值");

        assertTrue(sql.contains("SELECT x.menu_id, x.menu_name, 4653, x.order_num"),
                "C 页面父目录必须为 4653");
        assertTrue(sql.contains("SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num"),
                "F 按钮父菜单应取子查询中的 parent_id");
        assertTrue(sql.contains("7414, '报表定义发布', 7410, 4, 'gad:report:definition:publish'"),
                "发布按钮必须挂在报表定义菜单(7410)下");
        assertTrue(sql.contains("7416, '报表定义版本升级', 7410, 6, 'gad:report:definition:new-version'"),
                "版本升级按钮必须挂在报表定义菜单(7410)下");
        assertTrue(sql.contains("7421, '报表版本历史查询', 7420, 1, 'gad:report:definition-version:query'"),
                "版本历史查询按钮必须挂在版本历史菜单(7420)下");
        assertTrue(sql.contains("m.menu_id = x.menu_id OR m.perms = x.perms"),
                "菜单必须按 menu_id/perms 双键 NOT EXISTS 幂等");
        assertEquals(2, countOccurrences(sql, "WHERE NOT EXISTS (SELECT 1 FROM sys_menu m"),
                "C/F 两类菜单均需 NOT EXISTS 幂等守卫");
        assertTrue(sql.contains("AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm"),
                "角色授权需 NOT EXISTS 幂等守卫");
        assertTrue(sql.contains("m.menu_id BETWEEN 7400 AND 7499"),
                "角色授权应限定 7400-7499 菜单段");
        assertTrue(sql.contains("rm.role_id = 1 AND rm.menu_id = m.menu_id"));
        assertTrue(sql.contains("AS menus_added") && sql.contains("AS grants_added"),
                "结尾需输出新增数量统计");
    }

    @Test
    void controllers_haveExpectedEndpointsPreAuthorizeAndPermissions() {
        Path controllerDir = repoRoot()
                .resolve("bory-admin/src/main/java/com/bory/web/controller/gad/report");
        Set<String> permissions = permissionConstants();
        Map<String, String> permissionRefs = permissionRefs();
        Set<String> usedPermissions = new LinkedHashSet<>();
        int totalEndpoints = 0;
        int totalPreAuthorize = 0;
        Pattern mappingPattern = Pattern.compile("@(GetMapping|PostMapping|PutMapping|DeleteMapping)");
        Pattern constantPermiPattern = Pattern.compile(
                "@PreAuthorize\\(\"@ss\\.hasPermi\\('\" \\+ ([A-Za-z]+Permissions)\\.([A-Z_]+)"
                        + " \\+ \"'\\)\"\\)");
        Pattern literalPermiPattern = Pattern.compile(
                "@PreAuthorize\\(\"@ss\\.hasPermi\\('(gad:[^']+)'\\)\"\\)");

        for (Map.Entry<String, Integer> entry : EXPECTED_ENDPOINTS.entrySet()) {
            String fileName = entry.getKey() + ".java";
            Path file = controllerDir.resolve(fileName);
            assertTrue(Files.exists(file), "缺少控制器：" + file);
            String source = read(Path.of(
                    "bory-admin/src/main/java/com/bory/web/controller/gad/report").resolve(fileName));
            assertTrue(source.contains("extends BaseController"),
                    entry.getKey() + " 必须继承 BaseController");
            assertTrue(source.contains("@RestController"),
                    entry.getKey() + " 必须为 @RestController");
            assertTrue(source.contains("@RequestMapping(\"" + EXPECTED_ROOTS.get(entry.getKey())
                            + "\")"),
                    entry.getKey() + " 路由前缀不正确");
            int mappings = matchGroups(source, mappingPattern.pattern(), 1).size();
            int preAuthorize = matchGroups(source, "@PreAuthorize", 0).size();
            assertEquals(entry.getValue().intValue(), mappings,
                    entry.getKey() + " 端点数不正确");
            assertEquals(entry.getValue().intValue(), preAuthorize,
                    entry.getKey() + " @PreAuthorize 数不正确");
            List<String> literalPerms = matchGroups(source, literalPermiPattern.pattern(), 1);
            Matcher refMatcher = constantPermiPattern.matcher(source);
            List<String> resolved = new ArrayList<>(literalPerms);
            while (refMatcher.find()) {
                String ref = refMatcher.group(1) + "." + refMatcher.group(2);
                assertTrue(permissionRefs.containsKey(ref),
                        entry.getKey() + " 引用了未登记的权限常量：" + ref);
                resolved.add(permissionRefs.get(ref));
            }
            assertEquals(preAuthorize, resolved.size(),
                    entry.getKey() + " 存在无法解析的 @PreAuthorize 权限表达式");
            for (String permission : resolved) {
                assertTrue(permissions.contains(permission),
                        entry.getKey() + " 引用了未登记的权限码：" + permission);
                usedPermissions.add(permission);
            }
            totalEndpoints += mappings;
            totalPreAuthorize += preAuthorize;
        }
        assertEquals(29, totalEndpoints, "总端点数应为 29");
        assertEquals(29, totalPreAuthorize, "@PreAuthorize 总数应为 29");
        assertEquals(permissions, usedPermissions, "控制器权限码应完整覆盖 29 个权限常量");
    }

    @Test
    void controllers_writeEndpointsHaveLogRepeatSubmitAndIdempotencyKey() {
        Map<String, Integer> expectedWrites = new LinkedHashMap<>();
        expectedWrites.put("ReportCategoryController", 3);
        expectedWrites.put("ReportDefinitionController", 5);
        expectedWrites.put("ReportDefinitionVersionController", 0);
        expectedWrites.put("ReportDatasetController", 3);
        expectedWrites.put("ReportDatasetFieldController", 3);
        expectedWrites.put("ReportMetricController", 3);
        int totalWrites = 0;
        for (Map.Entry<String, Integer> entry : expectedWrites.entrySet()) {
            String source = read(Path.of(
                    "bory-admin/src/main/java/com/bory/web/controller/gad/report/"
                            + entry.getKey() + ".java"));
            int writes = entry.getValue();
            assertEquals(writes, countOccurrences(source, "@Log("),
                    entry.getKey() + " @Log 数量应与写端点数量一致");
            assertEquals(writes, countOccurrences(source, "@RepeatSubmit"),
                    entry.getKey() + " @RepeatSubmit 数量应与写端点数量一致");
            assertEquals(writes, countOccurrences(source, "Idempotency-Key"),
                    entry.getKey() + " 写端点必须声明可选 Idempotency-Key 请求头");
            assertEquals(1, countOccurrences(source, "getDataTable("),
                    entry.getKey() + " 列表端点必须使用 getDataTable 返回分页");
            assertTrue(source.contains("@GetMapping(\"/list\")"),
                    entry.getKey() + " 必须提供 GET /list 列表端点");
            totalWrites += writes;
        }
        assertEquals(17, totalWrites, "写端点总数应为 17");
        String versionSource = read(Path.of(
                "bory-admin/src/main/java/com/bory/web/controller/gad/report/"
                        + "ReportDefinitionVersionController.java"));
        assertFalse(versionSource.contains("@Log("), "版本历史控制器必须为纯只读无 @Log");
        assertFalse(versionSource.contains("@RepeatSubmit"), "版本历史控制器不应有写提交注解");
        assertFalse(versionSource.contains("Idempotency-Key"), "版本历史控制器不应有幂等键请求头");
    }

    @Test
    void serviceInterfaces_forbidDeleteAndVersionServiceIsReadOnly() {
        Pattern deleteMethod = Pattern.compile("\\b(delete|remove)[A-Za-z]*\\s*\\(");
        Path serviceDir = repoRoot()
                .resolve("bory-gad/src/main/java/com/bory/gad/report/catalog/service");
        for (String name : List.of(
                "IReportCategoryService.java",
                "IReportDefinitionService.java",
                "IReportDefinitionVersionService.java",
                "IReportDatasetService.java",
                "IReportDatasetFieldService.java",
                "IReportMetricService.java")) {
            String source = read(Path.of("bory-gad/src/main/java/com/bory/gad/report/catalog/service")
                    .resolve(name));
            assertFalse(deleteMethod.matcher(source).find(),
                    name + " 不允许提供物理删除方法");
        }
        Path implDir = serviceDir.resolve("impl");
        try (var stream = Files.list(repoRoot().resolve(
                "bory-gad/src/main/java/com/bory/gad/report/catalog/service/impl"))) {
            for (Path file : stream.toList()) {
                String source = read(Path.of(
                        "bory-gad/src/main/java/com/bory/gad/report/catalog/service/impl")
                        .resolve(file.getFileName().toString()));
                assertFalse(deleteMethod.matcher(source).find(),
                        file.getFileName() + " 不允许提供物理删除方法");
            }
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }

        String versionService = read(Path.of(
                "bory-gad/src/main/java/com/bory/gad/report/catalog/service/"
                        + "IReportDefinitionVersionService.java"));
        assertTrue(versionService.contains("IPage<ReportDefinitionVersionVO> page("));
        assertTrue(versionService.contains("ReportDefinitionVersionVO detail("));
        assertFalse(versionService.contains("create("), "版本历史服务不允许 create");
        assertFalse(versionService.contains("update("), "版本历史服务不允许 update");
        assertFalse(versionService.contains("changeStatus("), "版本历史服务不允许 changeStatus");
        assertFalse(versionService.contains("publish("), "版本历史服务不允许 publish");
        assertFalse(versionService.contains("newVersion("), "版本历史服务不允许 newVersion");

        String versionTx = read(Path.of(
                "bory-gad/src/main/java/com/bory/gad/report/catalog/service/impl/"
                        + "ReportDefinitionVersionTxService.java"));
        assertTrue(versionTx.contains("upsertSnapshot("));
        assertTrue(versionTx.contains("insertSnapshot("));
        assertFalse(versionTx.contains("delete"), "版本历史写事务只能新增/刷新当前版本快照");
        assertFalse(versionTx.contains("remove"), "版本历史写事务不允许移除版本记录");
    }
}
