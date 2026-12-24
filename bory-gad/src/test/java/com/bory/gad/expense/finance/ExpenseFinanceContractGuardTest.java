package com.bory.gad.expense.finance;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.gad.expense.finance.constants.ExpenseExceptionPermissions;
import com.bory.gad.expense.finance.constants.ExpenseFilePermissions;
import com.bory.gad.expense.finance.constants.ExpenseFinanceBatchLinePermissions;
import com.bory.gad.expense.finance.constants.ExpenseFinanceBatchPermissions;
import com.bory.gad.expense.finance.constants.ExpenseReconciliationPermissions;
import com.bory.gad.expense.finance.domain.ExpenseException;
import com.bory.gad.expense.finance.domain.ExpenseFile;
import com.bory.gad.expense.finance.domain.ExpenseFinanceBatch;
import com.bory.gad.expense.finance.domain.ExpenseFinanceBatchLine;
import com.bory.gad.expense.finance.domain.ExpenseReconciliation;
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

/** GAD-10 批次8C 契约守卫：28 权限常量/菜单/3 发号规则/5 张建表逐字 DDL/5 控制器 28 端点/服务禁物理删除/事务注解。 */
class ExpenseFinanceContractGuardTest {

    private static final List<Class<?>> PERMISSION_CLASSES = List.of(
            ExpenseFinanceBatchPermissions.class,
            ExpenseFinanceBatchLinePermissions.class,
            ExpenseReconciliationPermissions.class,
            ExpenseExceptionPermissions.class,
            ExpenseFilePermissions.class);

    private static final Map<String, Integer> EXPECTED_ENDPOINTS = new LinkedHashMap<>();

    static {
        EXPECTED_ENDPOINTS.put("ExpenseFinanceBatchController", 8);
        EXPECTED_ENDPOINTS.put("ExpenseFinanceBatchLineController", 5);
        EXPECTED_ENDPOINTS.put("ExpenseReconciliationController", 5);
        EXPECTED_ENDPOINTS.put("ExpenseExceptionController", 6);
        EXPECTED_ENDPOINTS.put("ExpenseFileController", 4);
    }

    private static final List<String> EXPECTED_TABLES = List.of(
            "gad_expense_finance_batch",
            "gad_expense_finance_batch_line",
            "gad_expense_reconciliation",
            "gad_expense_exception",
            "gad_expense_file");

    private static Path repoRoot() {
        Path dir = Paths.get("").toAbsolutePath();
        for (int i = 0; i < 6 && dir != null; i++) {
            if (Files.exists(dir.resolve("sql/migration/20261217_gad10_finance_menu.sql"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException(
                "未找到仓库根目录（sql/migration/20261217_gad10_finance_menu.sql）");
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
    void permissionConstants_are28UniqueGadExpenseCodes() {
        Set<String> permissions = permissionConstants();
        assertEquals(28, permissions.size(), "权限常量必须为 28 个且不重复");
        Pattern pattern = Pattern.compile("^gad:expense:[a-z-]+:[a-z-]+$");
        for (String permission : permissions) {
            assertTrue(pattern.matcher(permission).matches(), "权限码格式不正确：" + permission);
        }
        Map<String, Integer> perDomain = new LinkedHashMap<>();
        for (String permission : permissions) {
            perDomain.merge(permission.split(":")[2], 1, Integer::sum);
        }
        assertEquals(8, perDomain.get("finance-batch"));
        assertEquals(5, perDomain.get("finance-batch-line"));
        assertEquals(5, perDomain.get("reconciliation"));
        assertEquals(6, perDomain.get("exception"));
        assertEquals(4, perDomain.get("file"));
        assertEquals(5, perDomain.size(), "权限域必须为 5 个");
    }

    @Test
    void menuSql_matchesPermissionConstantsAndIdRange() {
        String sql = read(Path.of("sql/migration/20261217_gad10_finance_menu.sql"));
        Set<String> permissions = permissionConstants();

        List<String> menuPermissions = matchGroups(sql, "'(gad:expense:[a-z-]+:[a-z-]+)'", 1);
        assertEquals(28, menuPermissions.size(), "菜单种子权限码行数必须等于 28");
        assertEquals(permissions, new LinkedHashSet<>(menuPermissions),
                "菜单权限码必须与 Java 常量一一对应");

        List<String> pagePermissions = matchGroups(sql, "'(gad:expense:[a-z-]+:list)'", 1);
        assertEquals(List.of(
                        "gad:expense:finance-batch:list",
                        "gad:expense:finance-batch-line:list",
                        "gad:expense:reconciliation:list",
                        "gad:expense:exception:list",
                        "gad:expense:file:list"),
                pagePermissions,
                "5 个 C 页面权限顺序必须为 finance-batch/finance-batch-line/reconciliation/exception/file");
        assertEquals(5, pagePermissions.size(), "C 页面权限应为 5 个");
        assertEquals(23, menuPermissions.size() - pagePermissions.size(), "F 按钮权限应为 23 个");

        List<String> menuIds = matchGroups(sql, "SELECT\\s+(73\\d\\d)\\b", 1);
        assertEquals(28, menuIds.size(), "菜单行数必须为 28");
        TreeSet<Integer> distinctIds = new TreeSet<>();
        for (String menuId : menuIds) {
            distinctIds.add(Integer.parseInt(menuId));
        }
        assertEquals(28, distinctIds.size(), "菜单 ID 不可重复");
        assertTrue(distinctIds.first() >= 7300 && distinctIds.last() <= 7343,
                "菜单 ID 必须落在 7300-7343 区间内");

        List<String> orders = new ArrayList<>();
        Matcher orderMatcher = Pattern.compile(
                "SELECT 73\\d\\d AS menu_id, '[^']+' AS menu_name, (\\d+) AS order_num|"
                        + "UNION ALL SELECT 73\\d\\d, '[^']+', (\\d+), 'expense-[a-z-]+'").matcher(sql);
        while (orderMatcher.find()) {
            orders.add(orderMatcher.group(1) != null ? orderMatcher.group(1) : orderMatcher.group(2));
        }
        assertEquals(List.of("206", "207", "208", "209", "210"), orders,
                "C 页面 order_num 必须按域顺序从 206 连续递增至 210");

        List<String> paths = matchGroups(sql, "'(expense-[a-z-]+)'", 1);
        Set<String> distinctPaths = new LinkedHashSet<>(paths);
        assertEquals(Set.of(
                        "expense-finance-batch",
                        "expense-finance-batch-line",
                        "expense-reconciliation",
                        "expense-exception",
                        "expense-file"),
                distinctPaths, "C 页面路径应为 5 个规定的域路径");
        Set<String> components = new LinkedHashSet<>(
                matchGroups(sql, "'(gad/expense/finance/[a-z-]+/index)'", 1));
        assertEquals(Set.of(
                        "gad/expense/finance/batch/index",
                        "gad/expense/finance/batch-line/index",
                        "gad/expense/finance/reconciliation/index",
                        "gad/expense/finance/exception/index",
                        "gad/expense/finance/file/index"),
                components, "C 页面组件路径应为 5 个规定值");
        assertTrue(sql.contains("SELECT x.menu_id, x.menu_name, 4653, x.order_num"),
                "C 页面父目录必须为 4653");
        assertTrue(sql.contains("m.menu_id = x.menu_id OR m.perms = x.perms"),
                "菜单必须按 menu_id/perms 双键 NOT EXISTS 幂等");
        assertEquals(2, countOccurrences(sql, "WHERE NOT EXISTS (SELECT 1 FROM sys_menu m"),
                "C/F 两类菜单均需 NOT EXISTS 幂等守卫");
        assertTrue(sql.contains("AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm"),
                "角色授权需 NOT EXISTS 幂等守卫");
        assertTrue(sql.contains("m.menu_id BETWEEN 7300 AND 7399"));
        assertTrue(sql.contains("rm.role_id = 1 AND rm.menu_id = m.menu_id"));
        assertTrue(sql.contains("AS menus_added") && sql.contains("AS grants_added"),
                "结尾需输出新增数量统计");
    }

    @Test
    void numberRulesSql_hasThreeRulesAndSixSegments() {
        String sql = read(Path.of("sql/migration/20261217_gad10_finance_number_rules.sql"));
        assertTrue(sql.contains("202612171600000098"), "缺少规则 ID：202612171600000098");
        assertTrue(sql.contains("202612171600000099"), "缺少规则 ID：202612171600000099");
        assertTrue(sql.contains("202612171600000100"), "缺少规则 ID：202612171600000100");
        for (int id = 375; id <= 380; id++) {
            String segmentId = "202612171600000" + id;
            assertTrue(sql.contains(segmentId), "缺少号段 ID：" + segmentId);
        }
        assertTrue(countOccurrences(sql, "'GAD_EXPENSE_FINANCE_BATCH'") >= 2,
                "交接批次规则编码/business_type 均需出现");
        assertTrue(countOccurrences(sql, "'GAD_EXPENSE_RECONCILIATION'") >= 2,
                "对账规则编码/business_type 均需出现");
        assertTrue(countOccurrences(sql, "'GAD_EXPENSE_EXCEPTION'") >= 2,
                "异常规则编码/business_type 均需出现");
        assertTrue(sql.contains("'GAD-EFB'"), "缺少交接批次固定前缀：GAD-EFB");
        assertTrue(sql.contains("'GAD-ERC'"), "缺少对账固定前缀：GAD-ERC");
        assertTrue(sql.contains("'GAD-EEX'"), "缺少异常固定前缀：GAD-EEX");
        assertEquals(3, countOccurrences(sql, "'FIXED'"), "应有 3 个固定前缀号段");
        assertEquals(3, countOccurrences(sql, "'SEQUENCE'"), "应有 3 个顺序号段");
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
        String sql = read(Path.of("sql/migration/20261217_gad10_finance_schema.sql"));
        Set<String> expectedTables = new TreeSet<>(List.of(
                entityTable(ExpenseFinanceBatch.class),
                entityTable(ExpenseFinanceBatchLine.class),
                entityTable(ExpenseReconciliation.class),
                entityTable(ExpenseException.class),
                entityTable(ExpenseFile.class)));
        assertEquals(new TreeSet<>(EXPECTED_TABLES), expectedTables,
                "5 个实体应映射到本批规定的 5 张表");
        assertEquals(5, matchGroups(sql, "(?m)^CREATE TABLE IF NOT EXISTS ", 0).size(),
                "建表脚本应包含 5 张表");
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
        expectedRoots.put("ExpenseFinanceBatchController", "/gad/expense/finance-batch");
        expectedRoots.put("ExpenseFinanceBatchLineController", "/gad/expense/finance-batch-line");
        expectedRoots.put("ExpenseReconciliationController", "/gad/expense/reconciliation");
        expectedRoots.put("ExpenseExceptionController", "/gad/expense/exception");
        expectedRoots.put("ExpenseFileController", "/gad/expense/file");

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
        assertEquals(28, totalEndpoints, "总端点数应为 28");
        assertEquals(28, totalPreAuthorize, "@PreAuthorize 总数应为 28");
        assertEquals(permissions, usedPermissions, "控制器权限码应完整覆盖 28 个权限常量");
    }

    @Test
    void serviceInterfaces_forbidPhysicalDelete() {
        Pattern deleteMethod = Pattern.compile("\\bdelete[A-Za-z]*\\s*\\(");
        for (String name : List.of(
                "IExpenseFinanceBatchService.java",
                "IExpenseFinanceBatchLineService.java",
                "IExpenseReconciliationService.java",
                "IExpenseExceptionService.java",
                "IExpenseFileService.java")) {
            String source = read(Path.of(
                    "bory-gad/src/main/java/com/bory/gad/expense/finance/service").resolve(name));
            assertFalse(deleteMethod.matcher(source).find(),
                    name + " 不允许提供物理删除方法");
        }
    }

    @Test
    void txServices_declareRollbackForExceptionTransactions() {
        Map<String, Integer> expected = new LinkedHashMap<>();
        expected.put("finance/service/impl/ExpenseFinanceBatchTxService.java", 6);
        expected.put("finance/service/impl/ExpenseFinanceBatchLineTxService.java", 3);
        expected.put("finance/service/impl/ExpenseReconciliationTxService.java", 3);
        expected.put("finance/service/impl/ExpenseExceptionTxService.java", 4);
        expected.put("finance/service/impl/ExpenseFileTxService.java", 3);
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
