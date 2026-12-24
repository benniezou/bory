package com.bory.gad.canteen.finance;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.gad.canteen.finance.constants.CanteenDailyStatisticsPermissions;
import com.bory.gad.canteen.finance.constants.CanteenExpensePermissions;
import com.bory.gad.canteen.finance.constants.CanteenExpenseSyncPermissions;
import com.bory.gad.canteen.finance.domain.CanteenDailyStatistics;
import com.bory.gad.canteen.finance.domain.CanteenExpense;
import com.bory.gad.canteen.finance.domain.CanteenExpenseSyncLog;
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
 * GAD-07 批次7C 契约守卫：17 个权限常量（6+7+4）与菜单种子一一对应、菜单 ID 7000-7099 共 17 行（3 C + 14 F，
 * order_num 187-189）、1 条发号规则 GAD_CANTEEN_EXPENSE（GAD-CEX + 6 位顺序号）与 2 个号段、
 * 3 张建表与实体 @TableName 对齐、3 个控制器共 18 个端点且全部 @PreAuthorize，
 * 写端点具备 @Log/@RepeatSubmit/Idempotency-Key，列表端点返回 getDataTable。
 */
class CanteenFinanceContractGuardTest {

    private static final List<Class<?>> PERMISSION_CLASSES = List.of(
            CanteenExpensePermissions.class,
            CanteenExpenseSyncPermissions.class,
            CanteenDailyStatisticsPermissions.class);

    private static final Map<String, Integer> EXPECTED_ENDPOINTS = new LinkedHashMap<>();

    static {
        EXPECTED_ENDPOINTS.put("CanteenExpenseController", 6);
        EXPECTED_ENDPOINTS.put("CanteenExpenseSyncController", 7);
        EXPECTED_ENDPOINTS.put("CanteenDailyStatisticsController", 5);
    }

    private static Path repoRoot() {
        Path dir = Paths.get("").toAbsolutePath();
        for (int i = 0; i < 6 && dir != null; i++) {
            if (Files.exists(dir.resolve("sql/migration/20261217_gad07_finance_menu.sql"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException(
                "未找到仓库根目录（sql/migration/20261217_gad07_finance_menu.sql）");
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
    void permissionConstants_are17UniqueGadCanteenCodes() {
        Set<String> permissions = permissionConstants();
        assertEquals(17, permissions.size(), "权限常量必须为 17 个且不重复");
        Pattern pattern = Pattern.compile("^gad:canteen:[a-z-]+:[a-z-]+$");
        for (String permission : permissions) {
            assertTrue(pattern.matcher(permission).matches(), "权限码格式不正确：" + permission);
        }
        Map<String, Integer> perDomain = new LinkedHashMap<>();
        for (String permission : permissions) {
            perDomain.merge(permission.split(":")[2], 1, Integer::sum);
        }
        assertEquals(6, perDomain.get("expense"));
        assertEquals(7, perDomain.get("expense-sync"));
        assertEquals(4, perDomain.get("daily-statistics"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void menuSql_matchesPermissionConstantsAndIdRange() {
        String sql = read(Path.of("sql/migration/20261217_gad07_finance_menu.sql"));
        Set<String> permissions = permissionConstants();

        List<String> menuPermissions = matchGroups(sql, "'(gad:canteen:[a-z-]+:[a-z-]+)'", 1);
        assertEquals(17, menuPermissions.size(), "菜单种子权限码行数必须等于 17");
        assertEquals(permissions, new LinkedHashSet<>(menuPermissions), "菜单权限码必须与 Java 常量一一对应");

        long listPermissions = menuPermissions.stream().filter(p -> p.endsWith(":list")).count();
        assertEquals(3, listPermissions, "C 页面权限应为 3 个");
        assertEquals(14, menuPermissions.size() - listPermissions, "F 按钮权限应为 14 个");

        List<String> menuIds = matchGroups(sql, "SELECT\\s+(70\\d\\d)\\b", 1);
        assertEquals(17, menuIds.size(), "菜单行数必须为 17");
        Set<String> distinctIds = new TreeSet<>(menuIds);
        assertEquals(17, distinctIds.size(), "菜单 ID 不可重复");
        assertEquals("7000", ((TreeSet<String>) distinctIds).first());
        assertEquals("7023", ((TreeSet<String>) distinctIds).last());
        for (String menuId : distinctIds) {
            int id = Integer.parseInt(menuId);
            assertTrue(id >= 7000 && id <= 7099, "菜单 ID 超出 7000-7099：" + id);
        }

        List<String> orders = new ArrayList<>();
        Matcher orderMatcher = Pattern.compile(
                "SELECT 70\\d\\d AS menu_id, '[^']+' AS menu_name, (\\d+) AS order_num|"
                        + "SELECT 70\\d\\d, '[^']+', (\\d+), 'canteen-[a-z-]+'").matcher(sql);
        while (orderMatcher.find()) {
            orders.add(orderMatcher.group(1) != null ? orderMatcher.group(1) : orderMatcher.group(2));
        }
        assertEquals(List.of("187", "188", "189"), orders,
                "C 页面 order_num 必须按 187/188/189 递增");

        List<String> paths = matchGroups(sql, "'(canteen-[a-z-]+)'", 1);
        Set<String> distinctPaths = new LinkedHashSet<>(paths);
        assertEquals(3, distinctPaths.size(), "C 页面路径必须唯一且为 3 个");
        Set<String> components = new LinkedHashSet<>(
                matchGroups(sql, "'(gad/canteen/finance/[a-z-]+/index)'", 1));
        assertEquals(3, components.size(), "C 页面组件必须为 3 个");
        for (String component : components) {
            assertTrue(component.startsWith("gad/canteen/finance/"), "组件目录不正确：" + component);
            assertTrue(component.endsWith("/index"), "组件需以 /index 结尾：" + component);
        }
        assertTrue(sql.contains("SELECT x.menu_id, x.menu_name, 4653, x.order_num"),
                "C 页面父目录必须为 4653");
        assertTrue(sql.contains("m.menu_id = x.menu_id OR m.perms = x.perms"),
                "菜单必须按 menu_id/perms 双键 NOT EXISTS 幂等");
        assertEquals(2, countOccurrences(sql, "WHERE NOT EXISTS (SELECT 1 FROM sys_menu m"),
                "C/F 两类菜单均需 NOT EXISTS 幂等守卫");
        assertTrue(sql.contains("AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm"),
                "角色授权需 NOT EXISTS 幂等守卫");
        assertTrue(sql.contains("m.menu_id BETWEEN 7000 AND 7099"));
        assertTrue(sql.contains("rm.role_id = 1 AND rm.menu_id = m.menu_id"));
        assertTrue(sql.contains("AS menus_added") && sql.contains("AS grants_added"),
                "结尾需输出新增数量统计");
    }

    @Test
    void numberRulesSql_hasExpenseRuleAndTwoSegments() {
        String sql = read(Path.of("sql/migration/20261217_gad07_finance_number_rules.sql"));
        assertTrue(sql.contains("202612171600000091"), "缺少规则 ID：202612171600000091");
        assertTrue(sql.contains("'GAD_CANTEEN_EXPENSE'"), "缺少业务类型/规则编码：GAD_CANTEEN_EXPENSE");
        assertTrue(countOccurrences(sql, "'GAD_CANTEEN_EXPENSE'") >= 2,
                "规则编码与 business_type 均需出现");
        assertTrue(sql.contains("'员工餐厅费用编号'"), "缺少规则名称：员工餐厅费用编号");
        assertTrue(sql.contains("'GAD-CEX'"), "缺少固定前缀：GAD-CEX");
        assertTrue(sql.contains("202612171600000361"), "缺少号段 ID：202612171600000361");
        assertTrue(sql.contains("202612171600000362"), "缺少号段 ID：202612171600000362");
        assertEquals(1, countOccurrences(sql, "'FIXED'"), "应有 1 个固定前缀号段");
        assertEquals(1, countOccurrences(sql, "'SEQUENCE'"), "应有 1 个顺序号段");
        assertTrue(sql.contains("'FIXED' AS segment_type") || sql.contains("'FIXED'"));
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
    void schemaSql_matchesEntityTableNames() {
        String sql = read(Path.of("sql/migration/20261217_gad07_finance_schema.sql"));
        Set<String> expectedTables = new TreeSet<>(List.of(
                entityTable(CanteenExpense.class),
                entityTable(CanteenExpenseSyncLog.class),
                entityTable(CanteenDailyStatistics.class)));
        assertEquals(3, expectedTables.size(), "3 个实体应映射 3 张独立表");
        assertEquals(3, matchGroups(sql, "(?m)^CREATE TABLE IF NOT EXISTS ", 0).size(),
                "建表脚本应包含 3 张表");
        for (String table : expectedTables) {
            assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS " + table + " ("),
                    "建表脚本缺少表：" + table);
        }
        assertTrue(sql.contains("SET NAMES utf8mb4"));
    }

    @Test
    void controllers_haveExpectedEndpointsAndPermissions() {
        Path controllerDir = Path.of("bory-admin/src/main/java/com/bory/web/controller/gad/canteen");
        Set<String> permissions = permissionConstants();
        Map<String, String> permissionRefs = new LinkedHashMap<>();
        for (Class<?> type : PERMISSION_CLASSES) {
            for (Field field : type.getDeclaredFields()) {
                int modifiers = field.getModifiers();
                if (Modifier.isStatic(modifiers) && Modifier.isFinal(modifiers)
                        && field.getType() == String.class) {
                    field.setAccessible(true);
                    try {
                        permissionRefs.put(type.getSimpleName() + "." + field.getName(),
                                (String) field.get(null));
                    } catch (IllegalAccessException ex) {
                        throw new IllegalStateException(ex);
                    }
                }
            }
        }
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
            Path file = controllerDir.resolve(entry.getKey() + ".java");
            assertTrue(Files.exists(repoRoot().resolve(file)), "缺少控制器：" + file);
            String source = read(file);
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
        assertEquals(18, totalEndpoints, "总端点数应为 18");
        assertEquals(18, totalPreAuthorize, "@PreAuthorize 总数应为 18");
        assertEquals(permissions, usedPermissions, "控制器权限码应完整覆盖 17 个权限常量");
    }

    @Test
    void controllers_writeEndpointsHaveLogRepeatSubmitIdempotencyAndListUsesDataTable() {
        Path controllerDir = Path.of("bory-admin/src/main/java/com/bory/web/controller/gad/canteen");
        Map<String, String> requestMappings = new LinkedHashMap<>();
        requestMappings.put("CanteenExpenseController", "/gad/canteen/expense");
        requestMappings.put("CanteenExpenseSyncController", "/gad/canteen/expense-sync");
        requestMappings.put("CanteenDailyStatisticsController", "/gad/canteen/daily-statistics");
        Map<String, int[]> expectedWriteGuards = new LinkedHashMap<>();
        expectedWriteGuards.put("CanteenExpenseController", new int[]{4, 4, 4});
        expectedWriteGuards.put("CanteenExpenseSyncController", new int[]{4, 4, 4});
        expectedWriteGuards.put("CanteenDailyStatisticsController", new int[]{2, 2, 0});

        for (Map.Entry<String, String> entry : requestMappings.entrySet()) {
            String source = read(controllerDir.resolve(entry.getKey() + ".java"));
            assertTrue(source.contains("@RestController"), entry.getKey() + " 缺少 @RestController");
            assertTrue(source.contains("@RequestMapping(\"" + entry.getValue() + "\")"),
                    entry.getKey() + " 路由前缀不正确");
            assertTrue(source.contains("extends BaseController"), entry.getKey() + " 需继承 BaseController");
            int[] expected = expectedWriteGuards.get(entry.getKey());
            assertEquals(expected[0], countOccurrences(source, "@Log("),
                    entry.getKey() + " 写端点 @Log 数不正确");
            assertEquals(expected[1], countOccurrences(source, "@RepeatSubmit"),
                    entry.getKey() + " 写端点 @RepeatSubmit 数不正确");
            assertEquals(expected[2], countOccurrences(source, "@RequestHeader(value = \"Idempotency-Key\""),
                    entry.getKey() + " 写端点 Idempotency-Key 请求头数不正确");
            assertEquals(1, countOccurrences(source, "getDataTable("),
                    entry.getKey() + " 列表端点应返回 getDataTable");
        }
    }
}
