package com.bory.gad.expense.allocation;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.gad.expense.allocation.constants.ExpenseAllocationLinePermissions;
import com.bory.gad.expense.allocation.constants.ExpenseAllocationPermissions;
import com.bory.gad.expense.allocation.constants.ExpenseAllocationRulePermissions;
import com.bory.gad.expense.allocation.domain.ExpenseAllocation;
import com.bory.gad.expense.allocation.domain.ExpenseAllocationLine;
import com.bory.gad.expense.allocation.domain.ExpenseAllocationRule;
import com.bory.gad.expense.budget.constants.ExpenseBudgetAdjustmentPermissions;
import com.bory.gad.expense.budget.constants.ExpenseBudgetPermissions;
import com.bory.gad.expense.budget.constants.ExpenseBudgetTransactionPermissions;
import com.bory.gad.expense.budget.domain.ExpenseBudget;
import com.bory.gad.expense.budget.domain.ExpenseBudgetAdjustment;
import com.bory.gad.expense.budget.domain.ExpenseBudgetTransaction;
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

/** GAD-10 批次8B 契约守卫：36 权限常量/菜单/4 发号规则/6 张建表逐字 DDL/6 控制器 36 端点/服务禁物理删除/事务注解。 */
class ExpenseAllocationBudgetContractGuardTest {

    private static final List<Class<?>> PERMISSION_CLASSES = List.of(
            ExpenseAllocationRulePermissions.class,
            ExpenseAllocationPermissions.class,
            ExpenseAllocationLinePermissions.class,
            ExpenseBudgetPermissions.class,
            ExpenseBudgetAdjustmentPermissions.class,
            ExpenseBudgetTransactionPermissions.class);

    private static final Map<String, Integer> EXPECTED_ENDPOINTS = new LinkedHashMap<>();

    static {
        EXPECTED_ENDPOINTS.put("ExpenseAllocationRuleController", 7);
        EXPECTED_ENDPOINTS.put("ExpenseAllocationController", 8);
        EXPECTED_ENDPOINTS.put("ExpenseAllocationLineController", 6);
        EXPECTED_ENDPOINTS.put("ExpenseBudgetController", 6);
        EXPECTED_ENDPOINTS.put("ExpenseBudgetAdjustmentController", 6);
        EXPECTED_ENDPOINTS.put("ExpenseBudgetTransactionController", 3);
    }

    private static final List<String> EXPECTED_TABLES = List.of(
            "gad_expense_allocation_rule",
            "gad_expense_allocation",
            "gad_expense_allocation_line",
            "gad_expense_budget",
            "gad_expense_budget_adjustment",
            "gad_expense_budget_transaction");

    private static Path repoRoot() {
        Path dir = Paths.get("").toAbsolutePath();
        for (int i = 0; i < 6 && dir != null; i++) {
            if (Files.exists(dir.resolve("sql/migration/20261217_gad10_allocation_budget_menu.sql"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException(
                "未找到仓库根目录（sql/migration/20261217_gad10_allocation_budget_menu.sql）");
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
    void permissionConstants_are36UniqueGadExpenseCodes() {
        Set<String> permissions = permissionConstants();
        assertEquals(36, permissions.size(), "权限常量必须为 36 个且不重复");
        Pattern pattern = Pattern.compile("^gad:expense:[a-z-]+:[a-z-]+$");
        for (String permission : permissions) {
            assertTrue(pattern.matcher(permission).matches(), "权限码格式不正确：" + permission);
        }
        Map<String, Integer> perDomain = new LinkedHashMap<>();
        for (String permission : permissions) {
            perDomain.merge(permission.split(":")[2], 1, Integer::sum);
        }
        assertEquals(7, perDomain.get("allocation-rule"));
        assertEquals(8, perDomain.get("allocation"));
        assertEquals(6, perDomain.get("allocation-line"));
        assertEquals(6, perDomain.get("budget"));
        assertEquals(6, perDomain.get("budget-adjustment"));
        assertEquals(3, perDomain.get("budget-transaction"));
        assertEquals(6, perDomain.size(), "权限域必须为 6 个");
    }

    @Test
    void menuSql_matchesPermissionConstantsAndIdRange() {
        String sql = read(Path.of("sql/migration/20261217_gad10_allocation_budget_menu.sql"));
        Set<String> permissions = permissionConstants();

        List<String> menuPermissions = matchGroups(sql, "'(gad:expense:[a-z-]+:[a-z-]+)'", 1);
        assertEquals(36, menuPermissions.size(), "菜单种子权限码行数必须等于 36");
        assertEquals(permissions, new LinkedHashSet<>(menuPermissions),
                "菜单权限码必须与 Java 常量一一对应");

        List<String> pagePermissions = matchGroups(sql, "'(gad:expense:[a-z-]+:list)'", 1);
        assertEquals(List.of(
                        "gad:expense:allocation-rule:list",
                        "gad:expense:allocation:list",
                        "gad:expense:allocation-line:list",
                        "gad:expense:budget:list",
                        "gad:expense:budget-adjustment:list",
                        "gad:expense:budget-transaction:list"),
                pagePermissions,
                "6 个 C 页面权限顺序必须为 allocation-rule/allocation/allocation-line/budget/budget-adjustment/budget-transaction");
        assertEquals(6, pagePermissions.size(), "C 页面权限应为 6 个");
        assertEquals(30, menuPermissions.size() - pagePermissions.size(), "F 按钮权限应为 30 个");

        List<String> menuIds = matchGroups(sql, "SELECT\\s+(72\\d\\d)\\b", 1);
        assertEquals(36, menuIds.size(), "菜单行数必须为 36");
        TreeSet<Integer> distinctIds = new TreeSet<>();
        for (String menuId : menuIds) {
            distinctIds.add(Integer.parseInt(menuId));
        }
        assertEquals(36, distinctIds.size(), "菜单 ID 不可重复");
        assertTrue(distinctIds.first() >= 7200 && distinctIds.last() <= 7252,
                "菜单 ID 必须落在 7200-7252 区间内");

        List<String> orders = new ArrayList<>();
        Matcher orderMatcher = Pattern.compile(
                "SELECT 72\\d\\d AS menu_id, '[^']+' AS menu_name, (\\d+) AS order_num|"
                        + "UNION ALL SELECT 72\\d\\d, '[^']+', (\\d+), 'expense-[a-z-]+'").matcher(sql);
        while (orderMatcher.find()) {
            orders.add(orderMatcher.group(1) != null ? orderMatcher.group(1) : orderMatcher.group(2));
        }
        assertEquals(List.of("199", "200", "201", "202", "203", "204"), orders,
                "C 页面 order_num 必须按域顺序从 199 连续递增至 204");

        List<String> paths = matchGroups(sql, "'(expense-[a-z-]+)'", 1);
        Set<String> distinctPaths = new LinkedHashSet<>(paths);
        assertEquals(Set.of(
                        "expense-allocation-rule",
                        "expense-allocation",
                        "expense-allocation-line",
                        "expense-budget",
                        "expense-budget-adjustment",
                        "expense-budget-transaction"),
                distinctPaths, "C 页面路径应为 6 个规定的域路径");
        Set<String> components = new LinkedHashSet<>(
                matchGroups(sql, "'(gad/expense/(?:allocation|budget)/[a-z-]+/index)'", 1));
        assertEquals(Set.of(
                        "gad/expense/allocation/rule/index",
                        "gad/expense/allocation/allocation/index",
                        "gad/expense/allocation/line/index",
                        "gad/expense/budget/budget/index",
                        "gad/expense/budget/adjustment/index",
                        "gad/expense/budget/transaction/index"),
                components, "C 页面组件路径应为 6 个规定值");
        assertTrue(sql.contains("SELECT x.menu_id, x.menu_name, 4653, x.order_num"),
                "C 页面父目录必须为 4653");
        assertTrue(sql.contains("m.menu_id = x.menu_id OR m.perms = x.perms"),
                "菜单必须按 menu_id/perms 双键 NOT EXISTS 幂等");
        assertEquals(2, countOccurrences(sql, "WHERE NOT EXISTS (SELECT 1 FROM sys_menu m"),
                "C/F 两类菜单均需 NOT EXISTS 幂等守卫");
        assertTrue(sql.contains("AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm"),
                "角色授权需 NOT EXISTS 幂等守卫");
        assertTrue(sql.contains("m.menu_id BETWEEN 7200 AND 7252"));
        assertTrue(sql.contains("rm.role_id = 1 AND rm.menu_id = m.menu_id"));
        assertTrue(sql.contains("AS menus_added") && sql.contains("AS grants_added"),
                "结尾需输出新增数量统计");
    }

    @Test
    void numberRulesSql_hasFourRulesAndEightSegments() {
        String sql = read(Path.of("sql/migration/20261217_gad10_allocation_budget_number_rules.sql"));
        assertTrue(sql.contains("202612171600000094"), "缺少规则 ID：202612171600000094");
        assertTrue(sql.contains("202612171600000095"), "缺少规则 ID：202612171600000095");
        assertTrue(sql.contains("202612171600000096"), "缺少规则 ID：202612171600000096");
        assertTrue(sql.contains("202612171600000097"), "缺少规则 ID：202612171600000097");
        assertTrue(sql.contains("202612171600000367"), "缺少号段 ID：202612171600000367");
        assertTrue(sql.contains("202612171600000368"), "缺少号段 ID：202612171600000368");
        assertTrue(sql.contains("202612171600000369"), "缺少号段 ID：202612171600000369");
        assertTrue(sql.contains("202612171600000370"), "缺少号段 ID：202612171600000370");
        assertTrue(sql.contains("202612171600000371"), "缺少号段 ID：202612171600000371");
        assertTrue(sql.contains("202612171600000372"), "缺少号段 ID：202612171600000372");
        assertTrue(sql.contains("202612171600000373"), "缺少号段 ID：202612171600000373");
        assertTrue(sql.contains("202612171600000374"), "缺少号段 ID：202612171600000374");
        assertTrue(countOccurrences(sql, "'GAD_EXPENSE_ALLOCATION'") >= 2,
                "费用分摊单规则编码/business_type 均需出现");
        assertTrue(countOccurrences(sql, "'GAD_EXPENSE_BUDGET'") >= 2,
                "预算规则编码/business_type 均需出现");
        assertTrue(countOccurrences(sql, "'GAD_EXPENSE_BUDGET_ADJUSTMENT'") >= 2,
                "预算调整单规则编码/business_type 均需出现");
        assertTrue(countOccurrences(sql, "'GAD_EXPENSE_BUDGET_TRANSACTION'") >= 2,
                "预算流水规则编码/business_type 均需出现");
        assertTrue(sql.contains("'GAD-EAL'"), "缺少费用分摊单固定前缀：GAD-EAL");
        assertTrue(sql.contains("'GAD-EBD'"), "缺少预算固定前缀：GAD-EBD");
        assertTrue(sql.contains("'GAD-EBA'"), "缺少预算调整单固定前缀：GAD-EBA");
        assertTrue(sql.contains("'GAD-EBT'"), "缺少预算流水固定前缀：GAD-EBT");
        assertEquals(4, countOccurrences(sql, "'FIXED'"), "应有 4 个固定前缀号段");
        assertEquals(4, countOccurrences(sql, "'SEQUENCE'"), "应有 4 个顺序号段");
        assertTrue(sql.contains("'NEVER'"));
        assertTrue(sql.contains("'GLOBAL'"));
        assertTrue(sql.contains("'EXPAND'"));
        assertTrue(sql.contains("1, 100, NULL"));
        assertTrue(sql.contains("1, 1, 6"));
        assertTrue(sql.contains("'admin'"));
        assertTrue(sql.contains("'0'"));
        assertEquals(2, countOccurrences(sql, "AS rule_code"), "规则与号段均应声明 rule_code");
        assertTrue(sql.contains("WHERE r.rule_code = x.rule_code AND r.id = x.id"));
        assertTrue(sql.contains("WHERE s.id = x.id"));
        assertTrue(sql.contains("JOIN sys_number_rule r ON r.rule_code = x.rule_code"));
        assertTrue(sql.contains("AS rules_added") && sql.contains("AS segments_added"));
    }

    @Test
    void schemaSql_matchesEntityTableNamesAndVerbatimDdl() {
        String sql = read(Path.of("sql/migration/20261217_gad10_allocation_budget_schema.sql"));
        Set<String> expectedTables = new TreeSet<>(List.of(
                entityTable(ExpenseAllocationRule.class),
                entityTable(ExpenseAllocation.class),
                entityTable(ExpenseAllocationLine.class),
                entityTable(ExpenseBudget.class),
                entityTable(ExpenseBudgetAdjustment.class),
                entityTable(ExpenseBudgetTransaction.class)));
        assertEquals(new TreeSet<>(EXPECTED_TABLES), expectedTables,
                "6 个实体应映射到本批规定的 6 张表");
        assertEquals(6, matchGroups(sql, "(?m)^CREATE TABLE IF NOT EXISTS ", 0).size(),
                "建表脚本应包含 6 张表");
        for (String table : EXPECTED_TABLES) {
            assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS " + table + " ("),
                    "建表脚本缺少表：" + table);
        }
        assertTrue(sql.contains("SET NAMES utf8mb4"));

        String source = read(Path.of("deploy/gad/02-DDL/原文/批次11-GAD-10行政费用管理.sql"));
        for (String table : EXPECTED_TABLES) {
            String block = ddlBlock(source, table);
            assertTrue(block.contains("ENGINE=InnoDB DEFAULT CHARSET=utf8mb4"),
                    "原文建表块缺少引擎/字符集：" + table);
            assertTrue(sql.contains(block),
                    "建表脚本未逐字照抄原文 CREATE TABLE 完整块（含索引与注释）：" + table);
        }
    }

    @Test
    void controllers_haveExpectedEndpointsAndPermissions() {
        Path controllerDir = repoRoot()
                .resolve("bory-admin/src/main/java/com/bory/web/controller/gad/expense");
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
        Map<String, String> expectedRoots = new LinkedHashMap<>();
        expectedRoots.put("ExpenseAllocationRuleController", "/gad/expense/allocation-rule");
        expectedRoots.put("ExpenseAllocationController", "/gad/expense/allocation");
        expectedRoots.put("ExpenseAllocationLineController", "/gad/expense/allocation-line");
        expectedRoots.put("ExpenseBudgetController", "/gad/expense/budget");
        expectedRoots.put("ExpenseBudgetAdjustmentController", "/gad/expense/budget-adjustment");
        expectedRoots.put("ExpenseBudgetTransactionController", "/gad/expense/budget-transaction");

        for (Map.Entry<String, Integer> entry : EXPECTED_ENDPOINTS.entrySet()) {
            String fileName = entry.getKey() + ".java";
            Path file = controllerDir.resolve(fileName);
            assertTrue(Files.exists(file), "缺少控制器：" + file);
            String source = read(Path.of(
                    "bory-admin/src/main/java/com/bory/web/controller/gad/expense").resolve(fileName));
            assertTrue(source.contains("extends BaseController"),
                    entry.getKey() + " 必须继承 BaseController");
            assertTrue(source.contains("@RequestMapping(\"" + expectedRoots.get(entry.getKey()) + "\")"),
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
        assertEquals(36, totalEndpoints, "总端点数应为 36");
        assertEquals(36, totalPreAuthorize, "@PreAuthorize 总数应为 36");
        assertEquals(permissions, usedPermissions, "控制器权限码应完整覆盖 36 个权限常量");
    }

    @Test
    void serviceInterfaces_forbidPhysicalDeleteExceptAllocationLine() {
        Pattern deleteMethod = Pattern.compile("\\bdelete[A-Za-z]*\\s*\\(");
        for (String name : List.of(
                "IExpenseAllocationRuleService.java",
                "IExpenseAllocationService.java")) {
            String source = read(Path.of(
                    "bory-gad/src/main/java/com/bory/gad/expense/allocation/service").resolve(name));
            assertFalse(deleteMethod.matcher(source).find(),
                    name + " 不允许提供物理删除方法");
        }
        for (String name : List.of(
                "IExpenseBudgetService.java",
                "IExpenseBudgetAdjustmentService.java",
                "IExpenseBudgetTransactionService.java")) {
            String source = read(Path.of(
                    "bory-gad/src/main/java/com/bory/gad/expense/budget/service").resolve(name));
            assertFalse(deleteMethod.matcher(source).find(),
                    name + " 不允许提供物理删除方法");
        }
        String lineSource = read(Path.of(
                "bory-gad/src/main/java/com/bory/gad/expense/allocation/service/IExpenseAllocationLineService.java"));
        assertTrue(deleteMethod.matcher(lineSource).find(),
                "IExpenseAllocationLineService 仅允许在 DRAFT 分摊单下删除明细行");
    }

    @Test
    void txServices_declareRollbackForExceptionTransactions() {
        Map<String, Integer> expected = new LinkedHashMap<>();
        expected.put("allocation/service/impl/ExpenseAllocationRuleTxService.java", 4);
        expected.put("allocation/service/impl/ExpenseAllocationTxService.java", 5);
        expected.put("allocation/service/impl/ExpenseAllocationLineTxService.java", 4);
        expected.put("budget/service/impl/ExpenseBudgetTxService.java", 4);
        expected.put("budget/service/impl/ExpenseBudgetAdjustmentTxService.java", 4);
        expected.put("budget/service/impl/ExpenseBudgetTransactionTxService.java", 1);
        for (Map.Entry<String, Integer> entry : expected.entrySet()) {
            String source = read(Path.of(
                    "bory-gad/src/main/java/com/bory/gad/expense").resolve(entry.getKey()));
            assertEquals(entry.getValue().intValue(),
                    countOccurrences(source, "@Transactional(rollbackFor = Exception.class)"),
                    entry.getKey() + " 事务方法数不正确");
            assertEquals(0, countOccurrences(source, "@Transactional\n")
                            + countOccurrences(source, "@Transactional(")
                            - entry.getValue().intValue(),
                    entry.getKey() + " 存在未声明 rollbackFor = Exception.class 的事务方法");
        }
    }
}
