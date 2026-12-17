package com.bory.gad.dorm.residence;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.gad.dorm.residence.constants.DormAllocationPermissions;
import com.bory.gad.dorm.residence.constants.DormApplicationPermissions;
import com.bory.gad.dorm.residence.constants.DormApplicationReviewPermissions;
import com.bory.gad.dorm.residence.constants.DormCheckoutItemPermissions;
import com.bory.gad.dorm.residence.constants.DormCheckoutPermissions;
import com.bory.gad.dorm.residence.constants.DormHandoverPermissions;
import com.bory.gad.dorm.residence.constants.DormResidentHistoryPermissions;
import com.bory.gad.dorm.residence.constants.DormTransferPermissions;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.domain.DormApplication;
import com.bory.gad.dorm.residence.domain.DormApplicationReview;
import com.bory.gad.dorm.residence.domain.DormCheckinHandover;
import com.bory.gad.dorm.residence.domain.DormCheckoutApplication;
import com.bory.gad.dorm.residence.domain.DormCheckoutItem;
import com.bory.gad.dorm.residence.domain.DormResidentHistory;
import com.bory.gad.dorm.residence.domain.DormTransfer;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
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

/** 契约校验：权限常量与菜单种子一一对应、发号规则 SQL、表结构与实体/Mapper、控制器端点与权限。 */
class DormResidenceContractGuardTest {

    private static final List<Class<?>> PERMISSION_CLASSES = List.of(
            DormApplicationPermissions.class,
            DormApplicationReviewPermissions.class,
            DormAllocationPermissions.class,
            DormResidentHistoryPermissions.class,
            DormHandoverPermissions.class,
            DormTransferPermissions.class,
            DormCheckoutPermissions.class,
            DormCheckoutItemPermissions.class);

    private static final Map<String, Integer> EXPECTED_ENDPOINTS = new LinkedHashMap<>();

    static {
        EXPECTED_ENDPOINTS.put("DormApplicationController", 7);
        EXPECTED_ENDPOINTS.put("DormApplicationReviewController", 2);
        EXPECTED_ENDPOINTS.put("DormAllocationController", 6);
        EXPECTED_ENDPOINTS.put("DormResidentHistoryController", 2);
        EXPECTED_ENDPOINTS.put("DormHandoverController", 4);
        EXPECTED_ENDPOINTS.put("DormTransferController", 8);
        EXPECTED_ENDPOINTS.put("DormCheckoutController", 8);
        EXPECTED_ENDPOINTS.put("DormCheckoutItemController", 5);
    }

    private static Path repoRoot() {
        Path dir = Paths.get("").toAbsolutePath();
        for (int i = 0; i < 6 && dir != null; i++) {
            if (Files.exists(dir.resolve("sql/migration/20261217_gad06_residence_menu.sql"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException("未找到仓库根目录（sql/migration/20261217_gad06_residence_menu.sql）");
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
    void permissionConstants_are42UniqueGadDormCodes() {
        Set<String> permissions = permissionConstants();
        assertEquals(42, permissions.size(), "权限常量必须为 42 个且不重复");
        Pattern pattern = Pattern.compile("^gad:dorm:[a-z-]+:[a-z]+$");
        for (String permission : permissions) {
            assertTrue(pattern.matcher(permission).matches(), "权限码格式不正确：" + permission);
        }
        Map<String, Integer> perDomain = new LinkedHashMap<>();
        for (String permission : permissions) {
            perDomain.merge(permission.split(":")[2], 1, Integer::sum);
        }
        assertEquals(7, perDomain.get("application"));
        assertEquals(2, perDomain.get("application-review"));
        assertEquals(6, perDomain.get("allocation"));
        assertEquals(2, perDomain.get("resident-history"));
        assertEquals(4, perDomain.get("handover"));
        assertEquals(8, perDomain.get("transfer"));
        assertEquals(8, perDomain.get("checkout"));
        assertEquals(5, perDomain.get("checkout-item"));
    }

    @Test
    void menuSql_matchesPermissionConstantsAndIdRange() {
        String sql = read(Path.of("sql/migration/20261217_gad06_residence_menu.sql"));
        Set<String> permissions = permissionConstants();

        List<String> menuPermissions = matchGroups(sql, "'(gad:dorm:[a-z-]+:[a-z]+)'", 1);
        assertEquals(42, menuPermissions.size(), "菜单种子权限码行数必须等于 42");
        assertEquals(permissions, new LinkedHashSet<>(menuPermissions), "菜单权限码必须与 Java 常量一一对应");

        long listPermissions = menuPermissions.stream().filter(p -> p.endsWith(":list")).count();
        assertEquals(8, listPermissions, "C 页面权限应为 8 个");
        assertEquals(34, menuPermissions.size() - listPermissions, "F 按钮权限应为 34 个");

        List<String> menuIds = matchGroups(sql, "SELECT\\s+(64\\d\\d)\\b", 1);
        assertEquals(42, menuIds.size(), "菜单行数必须为 42");
        Set<String> distinctIds = new TreeSet<>(menuIds);
        assertEquals(42, distinctIds.size(), "菜单 ID 不可重复");
        assertEquals("6400", distinctIds.iterator().next());
        assertEquals("6474", ((TreeSet<String>) distinctIds).last());
        for (String menuId : distinctIds) {
            int id = Integer.parseInt(menuId);
            assertTrue(id >= 6400 && id <= 6499, "菜单 ID 超出 6400-6499：" + id);
        }

        List<String> orders = new ArrayList<>();
        Matcher orderMatcher = Pattern.compile(
                "SELECT 64\\d\\d AS menu_id, '[^']+' AS menu_name, (\\d+) AS order_num|"
                        + "SELECT 64\\d\\d, '[^']+', (\\d+), 'dorm-[a-z-]+'").matcher(sql);
        while (orderMatcher.find()) {
            orders.add(orderMatcher.group(1) != null ? orderMatcher.group(1) : orderMatcher.group(2));
        }
        assertEquals(List.of("130", "131", "132", "133", "134", "135", "136", "137"), orders,
                "C 页面 order_num 必须从 130 连续递增");

        List<String> paths = matchGroups(sql, "'(dorm-[a-z-]+)'", 1);
        Set<String> distinctPaths = new LinkedHashSet<>(paths);
        assertEquals(8, distinctPaths.size(), "C 页面路径必须唯一且为 8 个");
        Set<String> components = new LinkedHashSet<>(
                matchGroups(sql, "'(gad/dorm/residence/[a-z-]+/index)'", 1));
        assertEquals(8, components.size(), "C 页面组件必须为 8 个");
        for (String component : components) {
            assertTrue(component.startsWith("gad/dorm/residence/") && component.endsWith("/index"));
        }
        assertTrue(sql.contains("SELECT x.menu_id, x.menu_name, 4653, x.order_num"),
                "C 页面父目录必须为 4653");
        assertTrue(sql.contains("m.menu_id = x.menu_id OR m.perms = x.perms"),
                "菜单必须按 menu_id/perms 双键 NOT EXISTS 幂等");
        assertEquals(2, countOccurrences(sql, "WHERE NOT EXISTS (SELECT 1 FROM sys_menu m"),
                "C/F 两类菜单均需 NOT EXISTS 幂等守卫");
        assertTrue(sql.contains("AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm"),
                "角色授权需 NOT EXISTS 幂等守卫");
        assertTrue(sql.contains("m.menu_id BETWEEN 6400 AND 6499"));
        assertTrue(sql.contains("rm.role_id = 1 AND rm.menu_id = m.menu_id"));
        assertTrue(sql.contains("AS menus_added") && sql.contains("AS grants_added"),
                "结尾需输出新增数量统计");
    }

    @Test
    void numberRulesSql_hasFiveRulesAndTenSegments() {
        String sql = read(Path.of("sql/migration/20261217_gad06_residence_number_rules.sql"));
        String[] ruleIds = {"202612171600000074", "202612171600000075", "202612171600000076",
                "202612171600000077", "202612171600000078"};
        String[][] rules = {
                {"GAD_DORM_APPLICATION", "GAD_DA", "GAD-DA"},
                {"GAD_DORM_ALLOCATION", "GAD_DAL", "GAD-DAL"},
                {"GAD_DORM_HANDOVER", "GAD_DH", "GAD-DH"},
                {"GAD_DORM_TRANSFER", "GAD_DT", "GAD-DT"},
                {"GAD_DORM_CHECKOUT", "GAD_DC", "GAD-DC"}};
        for (int i = 0; i < ruleIds.length; i++) {
            assertTrue(sql.contains(ruleIds[i]), "缺少规则 ID：" + ruleIds[i]);
            String code = rules[i][0];
            assertTrue(sql.contains("'" + code + "'"), "缺少业务类型/规则编码：" + code);
            assertTrue(countOccurrences(sql, "'" + code + "'") >= 2,
                    "规则编码与 business_type 均需出现：" + code);
            assertTrue(sql.contains("'" + rules[i][2] + "'"), "缺少固定前缀：" + rules[i][2]);
        }
        for (int id = 327; id <= 336; id++) {
            assertTrue(sql.contains("202612171600000" + id), "缺少号段 ID：" + id);
        }
        assertEquals(5, countOccurrences(sql, "'FIXED'"), "应有 5 个固定前缀号段");
        assertEquals(5, countOccurrences(sql, "'SEQUENCE'"), "应有 5 个顺序号段");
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
        String sql = read(Path.of("sql/migration/20261217_gad06_residence_schema.sql"));
        Set<String> expectedTables = new TreeSet<>(List.of(
                entityTable(DormApplication.class),
                entityTable(DormApplicationReview.class),
                entityTable(DormAllocation.class),
                entityTable(DormResidentHistory.class),
                entityTable(DormCheckinHandover.class),
                entityTable(DormTransfer.class),
                entityTable(DormCheckoutApplication.class),
                entityTable(DormCheckoutItem.class)));
        assertEquals(8, expectedTables.size(), "8 个实体应映射 8 张独立表");
        assertEquals(8, countOccurrences(sql, "CREATE TABLE IF NOT EXISTS "),
                "建表脚本应包含 8 张表");
        for (String table : expectedTables) {
            assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS " + table + " ("),
                    "建表脚本缺少表：" + table);
        }
        assertTrue(sql.contains("SET NAMES utf8mb4"));
    }

    @Test
    void allocationMapper_lockByIdUsesForUpdate() throws Exception {
        Method method = DormAllocationMapper.class.getMethod("lockById", Long.class);
        Select select = method.getAnnotation(Select.class);
        assertNotNull(select, "lockById 必须标注 @Select");
        assertEquals("SELECT * FROM gad_dormitory_allocation WHERE id = #{id} FOR UPDATE",
                String.join(" ", select.value()));
        Param param = method.getParameters()[0].getAnnotation(Param.class);
        assertNotNull(param, "lockById 参数必须标注 @Param");
        assertEquals("id", param.value());
    }

    @Test
    void controllers_haveExpectedEndpointsAndPermissions() {
        Path controllerDir = repoRoot()
                .resolve("bory-admin/src/main/java/com/bory/web/controller/gad/dorm");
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
            assertTrue(Files.exists(file), "缺少控制器：" + file);
            String source = read(Path.of("bory-admin/src/main/java/com/bory/web/controller/gad/dorm")
                    .resolve(entry.getKey() + ".java"));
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
        assertEquals(42, totalEndpoints, "总端点数应为 42");
        assertEquals(42, totalPreAuthorize, "@PreAuthorize 总数应为 42");
        assertEquals(permissions, usedPermissions, "控制器权限码应完整覆盖 42 个权限常量");
        assertTrue(new HashSet<>(permissions).size() == permissions.size());
    }
}
