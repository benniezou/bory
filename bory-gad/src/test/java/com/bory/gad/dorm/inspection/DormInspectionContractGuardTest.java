package com.bory.gad.dorm.inspection;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.gad.dorm.inspection.constants.DormInspectionItemPermissions;
import com.bory.gad.dorm.inspection.constants.DormInspectionPermissions;
import com.bory.gad.dorm.inspection.constants.DormInspectionPlanPermissions;
import com.bory.gad.dorm.inspection.constants.DormInspectionResultPermissions;
import com.bory.gad.dorm.inspection.constants.DormRectificationPermissions;
import com.bory.gad.dorm.inspection.domain.DormInspection;
import com.bory.gad.dorm.inspection.domain.DormInspectionItem;
import com.bory.gad.dorm.inspection.domain.DormInspectionPlan;
import com.bory.gad.dorm.inspection.domain.DormInspectionResult;
import com.bory.gad.dorm.inspection.domain.DormRectification;
import com.bory.gad.dorm.maintenance.constants.DormMaintenanceLinePermissions;
import com.bory.gad.dorm.maintenance.constants.DormMaintenancePermissions;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 6C 检查/整改契约守卫：检查域 33 个权限常量与菜单/控制器一一对应、检查域 3 条发号规则与 6 个号段、
 * 检查域 5 张建表（6C 合计 7 张）、检查域 5 个控制器共 34 个端点（6C 合计 49 个）。
 */
class DormInspectionContractGuardTest {

    private static final List<Class<?>> INSPECTION_PERMISSION_CLASSES = List.of(
            DormInspectionPlanPermissions.class,
            DormInspectionItemPermissions.class,
            DormInspectionPermissions.class,
            DormInspectionResultPermissions.class,
            DormRectificationPermissions.class);

    private static final List<Class<?>> ALL_PERMISSION_CLASSES = List.of(
            DormMaintenancePermissions.class,
            DormMaintenanceLinePermissions.class,
            DormInspectionPlanPermissions.class,
            DormInspectionItemPermissions.class,
            DormInspectionPermissions.class,
            DormInspectionResultPermissions.class,
            DormRectificationPermissions.class);

    private static final Map<String, Integer> INSPECTION_CONTROLLERS = new LinkedHashMap<>();

    private static final Map<String, Integer> ALL_CONTROLLERS = new LinkedHashMap<>();

    static {
        INSPECTION_CONTROLLERS.put("DormInspectionPlanController", 5);
        INSPECTION_CONTROLLERS.put("DormInspectionItemController", 6);
        INSPECTION_CONTROLLERS.put("DormInspectionController", 7);
        INSPECTION_CONTROLLERS.put("DormInspectionResultController", 6);
        INSPECTION_CONTROLLERS.put("DormRectificationController", 10);

        ALL_CONTROLLERS.put("DormMaintenanceController", 9);
        ALL_CONTROLLERS.put("DormMaintenanceLineController", 6);
        ALL_CONTROLLERS.putAll(INSPECTION_CONTROLLERS);
    }

    private static final Map<String, String> INSPECTION_CONTROLLER_PERM_PREFIX = new LinkedHashMap<>();

    static {
        INSPECTION_CONTROLLER_PERM_PREFIX.put("DormInspectionPlanController", "inspection-plan");
        INSPECTION_CONTROLLER_PERM_PREFIX.put("DormInspectionItemController", "inspection-item");
        INSPECTION_CONTROLLER_PERM_PREFIX.put("DormInspectionController", "inspection");
        INSPECTION_CONTROLLER_PERM_PREFIX.put("DormInspectionResultController", "inspection-result");
        INSPECTION_CONTROLLER_PERM_PREFIX.put("DormRectificationController", "rectification");
    }

    private static Path repoRoot() {
        Path dir = Paths.get("").toAbsolutePath();
        for (int i = 0; i < 6 && dir != null; i++) {
            if (Files.exists(dir.resolve("sql/migration/20261217_gad06_maintenance_inspection_menu.sql"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException(
                "未找到仓库根目录（sql/migration/20261217_gad06_maintenance_inspection_menu.sql）");
    }

    private static String read(Path relative) {
        try {
            return Files.readString(repoRoot().resolve(relative), StandardCharsets.UTF_8);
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

    private static Set<String> permissionConstants(List<Class<?>> classes) {
        Set<String> values = new LinkedHashSet<>();
        for (Class<?> type : classes) {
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
        for (Class<?> type : ALL_PERMISSION_CLASSES) {
            for (Field field : type.getDeclaredFields()) {
                int modifiers = field.getModifiers();
                if (Modifier.isStatic(modifiers) && Modifier.isFinal(modifiers)
                        && field.getType() == String.class) {
                    field.setAccessible(true);
                    try {
                        refs.put(type.getSimpleName() + "." + field.getName(), (String) field.get(null));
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

    @Test
    void inspectionPermissionConstants_are33UniqueCodesWithExpectedDomainCounts() {
        Set<String> inspectionPermissions = permissionConstants(INSPECTION_PERMISSION_CLASSES);
        assertEquals(33, inspectionPermissions.size(), "检查/整改域权限常量必须为 33 个且不重复");
        Pattern pattern = Pattern.compile("^gad:dorm:[a-z-]+:[a-z-]+$");
        Map<String, Integer> perDomain = new LinkedHashMap<>();
        for (String permission : inspectionPermissions) {
            assertTrue(pattern.matcher(permission).matches(), "权限码格式不正确：" + permission);
            perDomain.merge(permission.split(":")[2], 1, Integer::sum);
        }
        assertEquals(5, perDomain.get("inspection-plan"));
        assertEquals(6, perDomain.get("inspection-item"));
        assertEquals(7, perDomain.get("inspection"));
        assertEquals(5, perDomain.get("inspection-result"));
        assertEquals(10, perDomain.get("rectification"));
        assertEquals(33, perDomain.values().stream().mapToInt(Integer::intValue).sum());

        Set<String> allPermissions = permissionConstants(ALL_PERMISSION_CLASSES);
        assertEquals(47, allPermissions.size(), "6C 合计权限常量必须为 47 个且不重复");
        assertTrue(allPermissions.containsAll(inspectionPermissions));
        long inspectionListCount = inspectionPermissions.stream().filter(p -> p.endsWith(":list")).count();
        assertEquals(5, inspectionListCount, "检查/整改域页面权限应为 5 个");
        assertEquals(28, inspectionPermissions.size() - inspectionListCount, "检查/整改域按钮权限应为 28 个");
    }

    @Test
    void menuSql_coversInspectionPermissionsAndPages() {
        String sql = read(Path.of("sql/migration/20261217_gad06_maintenance_inspection_menu.sql"));
        Set<String> inspectionPermissions = permissionConstants(INSPECTION_PERMISSION_CLASSES);
        List<String> menuPermissions = matchGroups(sql, "'(gad:dorm:[a-z-]+:[a-z-]+)'", 1);
        assertEquals(47, menuPermissions.size(), "菜单种子权限码行数必须等于 47");
        Set<String> distinctMenuPermissions = new LinkedHashSet<>(menuPermissions);
        assertEquals(47, distinctMenuPermissions.size(), "菜单权限码不可重复");
        assertEquals(permissionConstants(ALL_PERMISSION_CLASSES), distinctMenuPermissions,
                "菜单权限码必须与 Java 常量一一对应");
        assertTrue(distinctMenuPermissions.containsAll(inspectionPermissions),
                "菜单必须覆盖检查/整改域 33 个权限码");
        long listPermissions = menuPermissions.stream().filter(p -> p.endsWith(":list")).count();
        assertEquals(7, listPermissions, "C 页面权限应为 7 个");
        assertEquals(40, menuPermissions.size() - listPermissions, "F 按钮权限应为 40 个");

        List<String> menuIds = matchGroups(sql, "SELECT\\s+(65\\d\\d)\\b", 1);
        assertEquals(47, menuIds.size(), "菜单行数必须为 47");
        Set<String> distinctIds = new TreeSet<>(menuIds);
        assertEquals(47, distinctIds.size(), "菜单 ID 不可重复");
        assertEquals("6500", distinctIds.iterator().next());
        assertEquals("6569", ((TreeSet<String>) distinctIds).last());
        Set<String> expectedInspectionIds = new TreeSet<>(List.of(
                "6520", "6521", "6522", "6523", "6524",
                "6530", "6531", "6532", "6533", "6534", "6535",
                "6540", "6541", "6542", "6543", "6544", "6545", "6546",
                "6550", "6551", "6552", "6553", "6554",
                "6560", "6561", "6562", "6563", "6564", "6565", "6566", "6567", "6568", "6569"));
        assertEquals(33, expectedInspectionIds.size());
        assertTrue(distinctIds.containsAll(expectedInspectionIds),
                "检查/整改域菜单 ID 6520-6569 必须全部存在");

        Map<String, String> orders = new LinkedHashMap<>();
        Matcher orderMatcher = Pattern.compile(
                "SELECT\\s+(65\\d\\d)(?: AS menu_id)?, '[^']+'(?: AS menu_name)?, (\\d+)(?: AS order_num)?,"
                        + "\\s+'[a-z-]+'").matcher(sql);
        while (orderMatcher.find()) {
            String id = orderMatcher.group(1);
            if (id.endsWith("0")) {
                orders.put(id, orderMatcher.group(2));
            }
        }
        assertEquals(7, orders.size(), "C 页面行数必须为 7");
        assertEquals("141", orders.get("6510"));
        assertEquals("142", orders.get("6520"));
        assertEquals("143", orders.get("6530"));
        assertEquals("144", orders.get("6540"));
        assertEquals("145", orders.get("6550"));
        assertEquals("146", orders.get("6560"));
        assertEquals(List.of("140", "141", "142", "143", "144", "145", "146"),
                new ArrayList<>(new TreeSet<>(orders.values())),
                "C 页面 order_num 必须为 140-146");

        Set<String> inspectionComponents = new LinkedHashSet<>(
                matchGroups(sql, "'(gad/dorm/inspection/[a-z-]+/index)'", 1));
        assertEquals(Set.of(
                        "gad/dorm/inspection/plan/index",
                        "gad/dorm/inspection/item/index",
                        "gad/dorm/inspection/inspection/index",
                        "gad/dorm/inspection/result/index",
                        "gad/dorm/inspection/rectification/index"),
                inspectionComponents, "检查/整改域 C 页面组件必须为 5 个固定路径");

        Map<String, String> fRows = new LinkedHashMap<>();
        Matcher fMatcher = Pattern.compile(
                "SELECT (65\\d\\d)(?: AS menu_id)?, '[^']+'(?: AS menu_name)?, (65\\d\\d)(?: AS parent_id)?,"
                        + " \\d+(?: AS order_num)?, 'gad:dorm:").matcher(sql);
        while (fMatcher.find()) {
            fRows.put(fMatcher.group(1), fMatcher.group(2));
        }
        assertEquals(40, fRows.size(), "F 按钮行数必须为 40");
        Map<String, String> expectedInspectionF = new LinkedHashMap<>();
        for (int i = 1; i <= 4; i++) {
            expectedInspectionF.put(String.valueOf(6520 + i), "6520");
        }
        for (int i = 1; i <= 5; i++) {
            expectedInspectionF.put(String.valueOf(6530 + i), "6530");
        }
        for (int i = 1; i <= 6; i++) {
            expectedInspectionF.put(String.valueOf(6540 + i), "6540");
        }
        for (int i = 1; i <= 4; i++) {
            expectedInspectionF.put(String.valueOf(6550 + i), "6550");
        }
        for (int i = 1; i <= 9; i++) {
            expectedInspectionF.put(String.valueOf(6560 + i), "6560");
        }
        assertEquals(28, expectedInspectionF.size());
        for (Map.Entry<String, String> entry : expectedInspectionF.entrySet()) {
            assertEquals(entry.getValue(), fRows.get(entry.getKey()),
                    "F 按钮 " + entry.getKey() + " 必须存在且挂载到正确父菜单");
        }

        assertTrue(sql.contains("SELECT x.menu_id, x.menu_name, 4653, x.order_num"),
                "C 页面父目录必须为 4653");
        assertTrue(sql.contains("m.menu_id = x.menu_id OR m.perms = x.perms"),
                "菜单必须按 menu_id/perms 双键 NOT EXISTS 幂等");
        assertEquals(2, countOccurrences(sql, "WHERE NOT EXISTS (SELECT 1 FROM sys_menu m"),
                "C/F 两类菜单均需 NOT EXISTS 幂等守卫");
        assertTrue(sql.contains("AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm"),
                "角色授权需 NOT EXISTS 幂等守卫");
        assertTrue(sql.contains("m.menu_id BETWEEN 6500 AND 6599"));
        assertTrue(sql.contains("rm.role_id = 1 AND rm.menu_id = m.menu_id"));
        assertTrue(sql.contains("AS menus_added") && sql.contains("AS grants_added"),
                "结尾需输出新增菜单/授权数量统计");
    }

    @Test
    void numberRulesSql_hasInspectionRulesAndSegments() {
        String sql = read(Path.of("sql/migration/20261217_gad06_maintenance_inspection_number_rules.sql"));
        for (String ruleId : List.of("202612171600000079", "202612171600000080",
                "202612171600000081", "202612171600000082")) {
            assertTrue(sql.contains(ruleId), "缺少规则 ID：" + ruleId);
        }
        String[][] inspectionRules = {
                {"GAD_DORM_INSPECTION_PLAN", "GAD-DIP"},
                {"GAD_DORM_INSPECTION", "GAD-DI"},
                {"GAD_DORM_RECTIFICATION", "GAD-DR"}};
        for (String[] rule : inspectionRules) {
            assertTrue(countOccurrences(sql, "'" + rule[0] + "'") >= 2,
                    "检查域规则编码与 business_type 均需出现：" + rule[0]);
            assertTrue(sql.contains("'" + rule[1] + "'"), "缺少检查域固定前缀：" + rule[1]);
            assertTrue(sql.contains(rule[1] + "XXXXXX"), "缺少检查域编号格式说明：" + rule[1] + "XXXXXX");
        }
        String[] segmentIds = {"202612171600000337", "202612171600000338", "202612171600000339",
                "202612171600000340", "202612171600000341", "202612171600000342",
                "202612171600000343", "202612171600000344"};
        for (String segmentId : segmentIds) {
            assertTrue(sql.contains(segmentId), "缺少号段 ID：" + segmentId);
        }
        for (String segmentCode : List.of("'dip_prefix'", "'dip_seq'", "'di_prefix'", "'di_seq'",
                "'dr_prefix'", "'dr_seq'")) {
            assertTrue(sql.contains(segmentCode), "缺少检查域号段编码：" + segmentCode);
        }
        assertEquals(4, countOccurrences(sql, "'FIXED'"), "应有 4 个固定前缀号段");
        assertEquals(4, countOccurrences(sql, "'SEQUENCE'"), "应有 4 个顺序号段");
        assertTrue(sql.contains("'NEVER'"));
        assertTrue(sql.contains("'GLOBAL'"));
        assertTrue(sql.contains("'EXPAND'"));
        assertTrue(sql.contains("1, 100, NULL"));
        assertTrue(sql.contains("1, 1, 6"));
        assertTrue(sql.contains("'admin'"));
        assertTrue(sql.contains("'0'"));
        assertTrue(sql.contains("WHERE r.rule_code = x.rule_code"));
        assertTrue(sql.contains("WHERE s.id = x.id"));
        assertTrue(sql.contains("JOIN sys_number_rule r ON r.rule_code = x.rule_code"));
        assertTrue(sql.contains("AS rules_added") && sql.contains("AS segments_added"));
    }

    @Test
    void schemaSql_hasInspectionTables() {
        String sql = read(Path.of("sql/migration/20261217_gad06_maintenance_inspection_schema.sql"));
        Set<String> inspectionTables = new TreeSet<>(List.of(
                entityTable(DormInspectionPlan.class),
                entityTable(DormInspectionItem.class),
                entityTable(DormInspection.class),
                entityTable(DormInspectionResult.class),
                entityTable(DormRectification.class)));
        assertEquals(5, inspectionTables.size(), "检查/整改域 5 个实体应映射 5 张独立表");
        for (String table : inspectionTables) {
            assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS " + table + " ("),
                    "建表脚本缺少检查/整改域表：" + table);
        }
        assertEquals(7, countOccurrences(sql, "CREATE TABLE IF NOT EXISTS "),
                "建表脚本应包含 6C 合计 7 张表（维修 2 + 检查/整改 5）");
        assertTrue(sql.contains("SET NAMES utf8mb4"));
    }

    @Test
    void inspectionControllers_haveExpectedEndpointsAndPermissions() {
        String controllerRelDir = "bory-admin/src/main/java/com/bory/web/controller/gad/dorm";
        Path controllerDir = repoRoot().resolve(controllerRelDir);
        Set<String> inspectionPermissions = permissionConstants(INSPECTION_PERMISSION_CLASSES);
        Set<String> allPermissions = permissionConstants(ALL_PERMISSION_CLASSES);
        Map<String, String> permissionRefs = permissionRefs();
        Pattern mappingPattern = Pattern.compile("@(GetMapping|PostMapping|PutMapping|DeleteMapping)");
        Pattern constantPermiPattern = Pattern.compile(
                "@PreAuthorize\\(\"@ss\\.hasPermi\\('\" \\+ ([A-Za-z]+Permissions)\\.([A-Z_]+)"
                        + " \\+ \"'\\)\"\\)");
        Pattern literalPermiPattern = Pattern.compile(
                "@PreAuthorize\\(\"@ss\\.hasPermi\\('(gad:[^']+)'\\)\"\\)");

        Set<String> usedInspectionPermissions = new LinkedHashSet<>();
        int inspectionEndpoints = 0;
        int inspectionPreAuthorize = 0;
        for (String controller : INSPECTION_CONTROLLERS.keySet()) {
            String source = read(Path.of(controllerRelDir).resolve(controller + ".java"));
            int mappings = matchGroups(source, mappingPattern.pattern(), 1).size();
            int preAuthorize = matchGroups(source, "@PreAuthorize", 0).size();
            assertEquals(INSPECTION_CONTROLLERS.get(controller).intValue(), mappings,
                    controller + " 端点数不正确");
            assertEquals(INSPECTION_CONTROLLERS.get(controller).intValue(), preAuthorize,
                    controller + " @PreAuthorize 数不正确");
            List<String> resolved = new ArrayList<>(matchGroups(source, literalPermiPattern.pattern(), 1));
            Matcher refMatcher = constantPermiPattern.matcher(source);
            while (refMatcher.find()) {
                String ref = refMatcher.group(1) + "." + refMatcher.group(2);
                assertTrue(permissionRefs.containsKey(ref),
                        controller + " 引用了未登记的权限常量：" + ref);
                resolved.add(permissionRefs.get(ref));
            }
            assertEquals(preAuthorize, resolved.size(),
                    controller + " 存在无法解析的 @PreAuthorize 权限表达式");
            String expectedDomain = INSPECTION_CONTROLLER_PERM_PREFIX.get(controller);
            for (String permission : resolved) {
                assertTrue(inspectionPermissions.contains(permission),
                        controller + " 引用了非检查/整改域权限码：" + permission);
                assertEquals(expectedDomain, permission.split(":")[2],
                        controller + " 权限码业务域与控制器不一致：" + permission);
                usedInspectionPermissions.add(permission);
            }
            inspectionEndpoints += mappings;
            inspectionPreAuthorize += preAuthorize;
        }
        assertEquals(34, inspectionEndpoints, "检查/整改域 5 个控制器总端点数应为 34");
        assertEquals(34, inspectionPreAuthorize, "检查/整改域 @PreAuthorize 总数应为 34");
        assertEquals(inspectionPermissions, usedInspectionPermissions,
                "检查/整改域控制器权限码应完整覆盖 33 个权限常量");

        Set<String> usedAllPermissions = new LinkedHashSet<>(usedInspectionPermissions);
        int totalEndpoints = inspectionEndpoints;
        int totalPreAuthorize = inspectionPreAuthorize;
        for (Map.Entry<String, Integer> entry : ALL_CONTROLLERS.entrySet()) {
            if (INSPECTION_CONTROLLERS.containsKey(entry.getKey())) {
                continue;
            }
            Path file = controllerDir.resolve(entry.getKey() + ".java");
            assertTrue(Files.exists(file), "缺少控制器：" + file);
            String source = read(Path.of(controllerRelDir).resolve(entry.getKey() + ".java"));
            int mappings = matchGroups(source, mappingPattern.pattern(), 1).size();
            int preAuthorize = matchGroups(source, "@PreAuthorize", 0).size();
            assertEquals(entry.getValue().intValue(), mappings, entry.getKey() + " 端点数不正确");
            assertEquals(entry.getValue().intValue(), preAuthorize,
                    entry.getKey() + " @PreAuthorize 数不正确");
            List<String> resolved = new ArrayList<>(matchGroups(source, literalPermiPattern.pattern(), 1));
            Matcher refMatcher = constantPermiPattern.matcher(source);
            while (refMatcher.find()) {
                String ref = refMatcher.group(1) + "." + refMatcher.group(2);
                assertTrue(permissionRefs.containsKey(ref),
                        entry.getKey() + " 引用了未登记的权限常量：" + ref);
                resolved.add(permissionRefs.get(ref));
            }
            assertEquals(preAuthorize, resolved.size(),
                    entry.getKey() + " 存在无法解析的 @PreAuthorize 权限表达式");
            for (String permission : resolved) {
                assertTrue(allPermissions.contains(permission),
                        entry.getKey() + " 引用了未登记的权限码：" + permission);
                usedAllPermissions.add(permission);
            }
            totalEndpoints += mappings;
            totalPreAuthorize += preAuthorize;
        }
        assertEquals(49, totalEndpoints, "6C 合计 7 个控制器总端点数应为 49");
        assertEquals(49, totalPreAuthorize, "6C 合计 @PreAuthorize 总数应为 49");
        assertEquals(allPermissions, usedAllPermissions, "6C 控制器权限码应完整覆盖 47 个权限常量");
    }
}
