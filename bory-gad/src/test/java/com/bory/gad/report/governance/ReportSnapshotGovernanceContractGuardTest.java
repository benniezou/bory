package com.bory.gad.report.governance;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.gad.report.governance.constants.ReportAccessAuditPermissions;
import com.bory.gad.report.governance.constants.ReportDataQualityCheckPermissions;
import com.bory.gad.report.governance.constants.ReportPermissionPermissions;
import com.bory.gad.report.governance.domain.ReportAccessAudit;
import com.bory.gad.report.governance.domain.ReportDataQualityCheck;
import com.bory.gad.report.governance.domain.ReportPermission;
import com.bory.gad.report.snapshot.constants.ReportGroupSummaryBatchPermissions;
import com.bory.gad.report.snapshot.constants.ReportGroupSummaryLinePermissions;
import com.bory.gad.report.snapshot.constants.ReportSnapshotBatchPermissions;
import com.bory.gad.report.snapshot.constants.ReportSnapshotDataPermissions;
import com.bory.gad.report.snapshot.domain.ReportGroupSummaryBatch;
import com.bory.gad.report.snapshot.domain.ReportGroupSummaryLine;
import com.bory.gad.report.snapshot.domain.ReportSnapshotBatch;
import com.bory.gad.report.snapshot.domain.ReportSnapshotData;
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

/**
 * GAD-11 批次9C 契约守卫：26 权限常量 / 菜单 7C+19F / 7 表逐字 DDL / 3 条编号规则 6 号段 /
 * 7 控制器 26 端点与 @PreAuthorize / 12 写端点注解 / 只追加不回写源业务数据 / 禁物理删除。
 */
class ReportSnapshotGovernanceContractGuardTest {

    private static final List<Class<?>> PERMISSION_CLASSES = List.of(
            ReportSnapshotBatchPermissions.class,
            ReportSnapshotDataPermissions.class,
            ReportGroupSummaryBatchPermissions.class,
            ReportGroupSummaryLinePermissions.class,
            ReportPermissionPermissions.class,
            ReportAccessAuditPermissions.class,
            ReportDataQualityCheckPermissions.class);

    private static final Map<String, Integer> EXPECTED_ENDPOINTS = new LinkedHashMap<>();

    static {
        EXPECTED_ENDPOINTS.put("ReportSnapshotBatchController", 5);
        EXPECTED_ENDPOINTS.put("ReportSnapshotDataController", 3);
        EXPECTED_ENDPOINTS.put("ReportGroupSummaryBatchController", 5);
        EXPECTED_ENDPOINTS.put("ReportGroupSummaryLineController", 3);
        EXPECTED_ENDPOINTS.put("ReportPermissionController", 4);
        EXPECTED_ENDPOINTS.put("ReportAccessAuditController", 3);
        EXPECTED_ENDPOINTS.put("ReportDataQualityCheckController", 3);
    }

    private static final Map<String, String> EXPECTED_ROOTS = new LinkedHashMap<>();

    static {
        EXPECTED_ROOTS.put("ReportSnapshotBatchController", "/gad/report/snapshot-batch");
        EXPECTED_ROOTS.put("ReportSnapshotDataController", "/gad/report/snapshot-data");
        EXPECTED_ROOTS.put("ReportGroupSummaryBatchController",
                "/gad/report/group-summary-batch");
        EXPECTED_ROOTS.put("ReportGroupSummaryLineController",
                "/gad/report/group-summary-line");
        EXPECTED_ROOTS.put("ReportPermissionController", "/gad/report/permission");
        EXPECTED_ROOTS.put("ReportAccessAuditController", "/gad/report/access-audit");
        EXPECTED_ROOTS.put("ReportDataQualityCheckController",
                "/gad/report/data-quality-check");
    }

    private static final Map<String, Integer> EXPECTED_WRITES = new LinkedHashMap<>();

    static {
        EXPECTED_WRITES.put("ReportSnapshotBatchController", 3);
        EXPECTED_WRITES.put("ReportSnapshotDataController", 1);
        EXPECTED_WRITES.put("ReportGroupSummaryBatchController", 3);
        EXPECTED_WRITES.put("ReportGroupSummaryLineController", 1);
        EXPECTED_WRITES.put("ReportPermissionController", 2);
        EXPECTED_WRITES.put("ReportAccessAuditController", 1);
        EXPECTED_WRITES.put("ReportDataQualityCheckController", 1);
    }

    private static final List<String> EXPECTED_TABLES = List.of(
            "gad_report_snapshot_batch",
            "gad_report_snapshot_data",
            "gad_report_group_summary_batch",
            "gad_report_group_summary_line",
            "gad_report_permission",
            "gad_report_access_audit",
            "gad_report_data_quality_check");

    private static final List<String> EXPECTED_UNIQUE_KEYS = List.of(
            "uk_gad_report_snapshot_no",
            "uk_gad_report_snapshot_data",
            "uk_gad_report_group_summary_no",
            "uk_gad_report_group_summary_line",
            "uk_gad_report_permission",
            "uk_gad_report_quality_check");

    private static Path repoRoot() {
        Path dir = Paths.get("").toAbsolutePath();
        for (int i = 0; i < 6 && dir != null; i++) {
            if (Files.exists(
                    dir.resolve("sql/migration/20261217_gad11_snapshot_governance_menu.sql"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException(
                "未找到仓库根目录（sql/migration/20261217_gad11_snapshot_governance_menu.sql）");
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
    void permissionConstants_are26UniqueCodesWithExpectedDomainCounts() {
        Set<String> permissions = permissionConstants();
        assertEquals(26, permissions.size(), "权限常量必须为 26 个且不重复");
        Pattern pattern = Pattern.compile("^gad:report:[a-z-]+:[a-z-]+$");
        for (String permission : permissions) {
            assertTrue(pattern.matcher(permission).matches(), "权限码格式不正确：" + permission);
            assertTrue(permission.startsWith("gad:report:"), "权限码必须属于 gad:report 域");
        }
        Map<String, Integer> perDomain = new LinkedHashMap<>();
        for (String permission : permissions) {
            perDomain.merge(permission.split(":")[2], 1, Integer::sum);
        }
        assertEquals(5, perDomain.get("snapshot-batch"));
        assertEquals(3, perDomain.get("snapshot-data"));
        assertEquals(5, perDomain.get("group-summary-batch"));
        assertEquals(3, perDomain.get("group-summary-line"));
        assertEquals(4, perDomain.get("permission"));
        assertEquals(3, perDomain.get("access-audit"));
        assertEquals(3, perDomain.get("data-quality-check"));
        assertEquals(7, perDomain.size(), "权限域必须为 7 个");
        assertTrue(permissions.contains("gad:report:snapshot-batch:complete"),
                "缺少统计快照批次完成权限码");
        assertTrue(permissions.contains("gad:report:permission:revoke"),
                "缺少报表授权撤销权限码");
        assertTrue(permissions.contains("gad:report:data-quality-check:record"),
                "缺少数据质量检查登记权限码");
    }

    @Test
    void entities_mapToSevenTablesWithAssignedIdAnnotations() {
        Set<String> tables = new TreeSet<>(List.of(
                entityTable(ReportSnapshotBatch.class),
                entityTable(ReportSnapshotData.class),
                entityTable(ReportGroupSummaryBatch.class),
                entityTable(ReportGroupSummaryLine.class),
                entityTable(ReportPermission.class),
                entityTable(ReportAccessAudit.class),
                entityTable(ReportDataQualityCheck.class)));
        assertEquals(new TreeSet<>(EXPECTED_TABLES), tables, "7 个实体应映射到本批规定的 7 张表");
        Map<String, String> entitySources = new LinkedHashMap<>();
        entitySources.put("ReportSnapshotBatch",
                "bory-gad/src/main/java/com/bory/gad/report/snapshot/domain/ReportSnapshotBatch.java");
        entitySources.put("ReportSnapshotData",
                "bory-gad/src/main/java/com/bory/gad/report/snapshot/domain/ReportSnapshotData.java");
        entitySources.put("ReportGroupSummaryBatch",
                "bory-gad/src/main/java/com/bory/gad/report/snapshot/domain/ReportGroupSummaryBatch.java");
        entitySources.put("ReportGroupSummaryLine",
                "bory-gad/src/main/java/com/bory/gad/report/snapshot/domain/ReportGroupSummaryLine.java");
        entitySources.put("ReportPermission",
                "bory-gad/src/main/java/com/bory/gad/report/governance/domain/ReportPermission.java");
        entitySources.put("ReportAccessAudit",
                "bory-gad/src/main/java/com/bory/gad/report/governance/domain/ReportAccessAudit.java");
        entitySources.put("ReportDataQualityCheck",
                "bory-gad/src/main/java/com/bory/gad/report/governance/domain/ReportDataQualityCheck.java");
        for (Map.Entry<String, String> entry : entitySources.entrySet()) {
            String source = read(Path.of(entry.getValue()));
            assertTrue(source.contains("@TableId(value = \"id\", type = IdType.ASSIGN_ID)"),
                    entry.getKey() + " 主键必须为 @TableId(value=\"id\", type=IdType.ASSIGN_ID)");
            assertTrue(source.contains("@TableField(") || source.contains("@TableId"),
                    entry.getKey() + " 必须显式声明字段映射");
        }
    }

    @Test
    void schemaSql_matchesSevenTablesUniqueKeysAndVerbatimDdl() {
        String sql = read(Path.of("sql/migration/20261217_gad11_snapshot_governance_schema.sql"));
        assertEquals(7, matchGroups(sql, "(?m)^CREATE TABLE IF NOT EXISTS ", 0).size(),
                "建表脚本应包含 7 张表");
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
        assertTrue(sql.contains(
                        "uk_gad_report_snapshot_no (company_id, snapshot_no)"),
                "快照批次唯一键字段不正确");
        assertTrue(sql.contains(
                        "uk_gad_report_snapshot_data (snapshot_batch_id, company_id, dimension_key)"),
                "快照明细唯一键字段不正确");
        assertTrue(sql.contains("uk_gad_report_group_summary_no (summary_no)"),
                "集团汇总批次唯一键字段不正确");
        assertTrue(sql.contains(
                        "uk_gad_report_group_summary_line (summary_batch_id, company_id, currency_code)"),
                "集团汇总明细唯一键字段不正确");
        assertTrue(sql.contains(
                        "uk_gad_report_permission (company_id, report_id, principal_type, principal_id, permission_type)"),
                "报表授权唯一键字段不正确");
        assertTrue(sql.contains("uk_gad_report_quality_check (company_id, check_no)"),
                "数据质量检查唯一键字段不正确");
        int previous = -1;
        for (int i = EXPECTED_TABLES.size() - 1; i >= 0; i--) {
            int index = sql.indexOf("DROP TABLE IF EXISTS " + EXPECTED_TABLES.get(i) + ";");
            assertTrue(index > previous,
                    "回滚 DROP 必须按建表逆序排列：" + EXPECTED_TABLES.get(i));
            previous = index;
        }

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
    void menuSql_hasSevenCAndNineteenFMenusMatchingPermissions() {
        String sql = read(Path.of("sql/migration/20261217_gad11_snapshot_governance_menu.sql"));
        Set<String> permissions = permissionConstants();

        List<String> menuPermissions = matchGroups(sql, "'(gad:report:[a-z-]+:[a-z-]+)'", 1);
        assertEquals(26, menuPermissions.size(), "菜单种子权限码行数必须等于 26");
        assertEquals(permissions, new LinkedHashSet<>(menuPermissions),
                "菜单权限码必须与 Java 常量一一对应");

        List<String> pagePermissions = matchGroups(sql, "'(gad:report:[a-z-]+:list)'", 1);
        assertEquals(List.of(
                        "gad:report:snapshot-batch:list",
                        "gad:report:snapshot-data:list",
                        "gad:report:group-summary-batch:list",
                        "gad:report:group-summary-line:list",
                        "gad:report:permission:list",
                        "gad:report:access-audit:list",
                        "gad:report:data-quality-check:list"),
                pagePermissions,
                "7 个 C 页面权限顺序必须为 snapshot-batch/snapshot-data/group-summary-batch/group-summary-line/permission/access-audit/data-quality-check");
        assertEquals(7, pagePermissions.size(), "C 页面权限应为 7 个");
        assertEquals(19, menuPermissions.size() - pagePermissions.size(), "F 按钮权限应为 19 个");

        List<String> menuIds = matchGroups(sql, "(?:SELECT|UNION ALL SELECT) (76\\d\\d)\\b", 1);
        assertEquals(26, menuIds.size(), "菜单行数必须为 26（7 C + 19 F）");
        TreeSet<Integer> distinctIds = new TreeSet<>();
        for (String menuId : menuIds) {
            distinctIds.add(Integer.parseInt(menuId));
        }
        assertEquals(26, distinctIds.size(), "菜单 ID 不可重复");
        assertEquals(7600, distinctIds.first());
        assertEquals(7662, distinctIds.last());
        Set<Integer> expectedIds = new TreeSet<>(List.of(
                7600, 7601, 7602, 7603, 7604,
                7610, 7611, 7612,
                7620, 7621, 7622, 7623, 7624,
                7630, 7631, 7632,
                7640, 7641, 7642, 7643,
                7650, 7651, 7652,
                7660, 7661, 7662));
        assertEquals(expectedIds, distinctIds, "菜单 ID 必须落在 7600-7662 规定段内");
        for (Integer id : distinctIds) {
            assertTrue(id >= 7600 && id <= 7699, "菜单 ID 必须在 7600-7699 段内：" + id);
        }

        List<String> orders = matchGroups(sql,
                "(227|22[8-9]|23[0-3])(?: AS order_num|, 'report-)", 1);
        assertEquals(List.of("227", "228", "229", "230", "231", "232", "233"), orders,
                "C 页面 order_num 必须按域顺序从 227 连续递增至 233");

        Set<String> paths = new LinkedHashSet<>(matchGroups(sql, "'(report-[a-z-]+)'", 1));
        assertEquals(Set.of(
                        "report-snapshot-batch",
                        "report-snapshot-data",
                        "report-group-summary-batch",
                        "report-group-summary-line",
                        "report-permission",
                        "report-access-audit",
                        "report-data-quality-check"),
                paths, "C 页面路径应为 7 个规定的域路径");
        Set<String> components = new LinkedHashSet<>(
                matchGroups(sql, "'(gad/report/(?:snapshot|governance)/[a-z-]+/index)'", 1));
        assertEquals(Set.of(
                        "gad/report/snapshot/snapshot-batch/index",
                        "gad/report/snapshot/snapshot-data/index",
                        "gad/report/snapshot/group-summary-batch/index",
                        "gad/report/snapshot/group-summary-line/index",
                        "gad/report/governance/permission/index",
                        "gad/report/governance/access-audit/index",
                        "gad/report/governance/data-quality-check/index"),
                components, "C 页面组件路径应为 7 个规定值");

        assertTrue(sql.contains("SELECT x.menu_id, x.menu_name, 4653, x.order_num"),
                "C 页面父目录必须为 4653");
        assertTrue(sql.contains("SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num"),
                "F 按钮父菜单应取子查询中的 parent_id");
        assertTrue(sql.contains("7604, '统计快照批次失败', 7600, 4, 'gad:report:snapshot-batch:fail'"),
                "快照批次失败按钮必须挂在统计快照批次菜单(7600)下");
        assertTrue(sql.contains("7612, '统计快照明细追加', 7610, 2, 'gad:report:snapshot-data:append'"),
                "快照明细追加按钮必须挂在统计快照明细菜单(7610)下");
        assertTrue(sql.contains("7643, '报表访问授权撤销', 7640, 3, 'gad:report:permission:revoke'"),
                "撤销按钮必须挂在报表访问授权菜单(7640)下");
        assertTrue(sql.contains("7662, '报表数据质量检查登记', 7660, 2, 'gad:report:data-quality-check:record'"),
                "登记按钮必须挂在数据质量检查菜单(7660)下");
        assertTrue(sql.contains("m.menu_id = x.menu_id OR m.perms = x.perms"),
                "菜单必须按 menu_id/perms 双键 NOT EXISTS 幂等");
        assertEquals(2, countOccurrences(sql, "WHERE NOT EXISTS (SELECT 1 FROM sys_menu m"),
                "C/F 两类菜单均需 NOT EXISTS 幂等守卫");
        assertTrue(sql.contains("AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm"),
                "角色授权需 NOT EXISTS 幂等守卫");
        assertTrue(sql.contains("m.menu_id BETWEEN 7600 AND 7699"),
                "角色授权应限定 7600-7699 菜单段");
        assertTrue(sql.contains("rm.role_id = 1 AND rm.menu_id = m.menu_id"));
        assertTrue(sql.contains("AS menus_added") && sql.contains("AS grants_added"),
                "结尾需输出新增数量统计");
    }

    @Test
    void numberRulesSql_hasThreeRulesAndSixSegments() {
        String sql = read(Path.of(
                "sql/migration/20261217_gad11_snapshot_governance_number_rules.sql"));
        assertTrue(sql.contains("SET NAMES utf8mb4"));
        assertTrue(sql.contains("INSERT INTO sys_number_rule"));
        assertTrue(sql.contains("INSERT INTO sys_number_rule_segment"));
        assertTrue(sql.contains("SELECT 1 FROM sys_number_rule r WHERE r.rule_code = x.rule_code"),
                "编号规则需按 rule_code NOT EXISTS 幂等");
        assertTrue(sql.contains("SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id"),
                "编号号段需按主键 NOT EXISTS 幂等");
        assertTrue(sql.contains("JOIN sys_number_rule r ON r.rule_code = x.rule_code"),
                "号段必须按 rule_code 关联规则主键");

        List<String> ruleIds = matchGroups(sql,
                "(?:SELECT|UNION ALL SELECT) (20261217160000010[5-7])\\b", 1);
        assertEquals(List.of("202612171600000105", "202612171600000106",
                        "202612171600000107"), ruleIds,
                "应写入 3 条编号规则且 ID 为 202612171600000105-107");
        List<String> segmentIds = matchGroups(sql,
                "(?:SELECT|UNION ALL SELECT) (20261217160000039[0-4]|202612171600000389)\\b",
                1);
        assertEquals(6, segmentIds.size(), "应写入 6 个编号号段");
        assertEquals(6, new LinkedHashSet<>(segmentIds).size(), "号段 ID 不可重复");
        assertEquals("202612171600000389", segmentIds.get(0));
        assertEquals("202612171600000394", segmentIds.get(5));

        for (String code : List.of("GAD_REPORT_SNAPSHOT", "GAD_REPORT_GROUP_SUMMARY",
                "GAD_REPORT_QUALITY_CHECK")) {
            assertTrue(sql.contains("'" + code + "'"), "缺少编号规则：" + code);
        }
        for (String prefix : List.of("GAD-RSNP", "GAD-RGSM", "GAD-RCHK")) {
            assertTrue(sql.contains("'" + prefix + "'"), "缺少编号前缀：" + prefix);
        }
        for (String segment : List.of("rsnp_prefix", "rsnp_seq", "rgsm_prefix", "rgsm_seq",
                "rchk_prefix", "rchk_seq")) {
            assertTrue(sql.contains("'" + segment + "'"), "缺少号段编码：" + segment);
        }
        assertEquals(3, countOccurrences(sql, "'FIXED'"), "3 条规则各需 1 个 FIXED 前缀号段");
        assertEquals(3, countOccurrences(sql, "'SEQUENCE'"), "3 条规则各需 1 个 SEQUENCE 顺序号段");
        assertTrue(sql.contains("AS rules_added") && sql.contains("AS segments_added"),
                "结尾需输出规则与号段数量统计");
    }

    @Test
    void controllers_haveExpectedEndpointsPreAuthorizeAndPermissions() {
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
            Path relative = Path.of(
                    "bory-admin/src/main/java/com/bory/web/controller/gad/report", fileName);
            assertTrue(Files.exists(repoRoot().resolve(relative)), "缺少控制器：" + relative);
            String source = read(relative);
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
        assertEquals(26, totalEndpoints, "总端点数应为 26");
        assertEquals(26, totalPreAuthorize, "@PreAuthorize 总数应为 26");
        assertEquals(permissions, usedPermissions, "控制器权限码应完整覆盖 26 个权限常量");
    }

    @Test
    void controllers_writeEndpointsHaveLogRepeatSubmitAndIdempotencyKey() {
        int totalWrites = 0;
        Pattern deleteMapping = Pattern.compile("@DeleteMapping\\b");
        for (Map.Entry<String, Integer> entry : EXPECTED_WRITES.entrySet()) {
            String source = read(Path.of(
                    "bory-admin/src/main/java/com/bory/web/controller/gad/report/"
                            + entry.getKey() + ".java"));
            int writes = entry.getValue();
            assertFalse(deleteMapping.matcher(source).find(),
                    entry.getKey() + " 不允许提供 DELETE 端点");
            assertEquals(writes, countOccurrences(source, "@Log("),
                    entry.getKey() + " @Log 数量应与写端点数量一致");
            assertEquals(writes, countOccurrences(source, "@RepeatSubmit"),
                    entry.getKey() + " @RepeatSubmit 数量应与写端点数量一致");
            assertEquals(writes, countOccurrences(source, "Idempotency-Key"),
                    entry.getKey() + " 写端点必须声明可选 Idempotency-Key 请求头");
            assertEquals(writes,
                    countOccurrences(source,
                            "@RequestHeader(value = \"Idempotency-Key\", required = false)"),
                    entry.getKey() + " 幂等键请求头必须声明为可选");
            assertEquals(1, countOccurrences(source, "getDataTable("),
                    entry.getKey() + " 列表端点必须使用 getDataTable 返回分页");
            assertTrue(source.contains("@GetMapping(\"/list\")"),
                    entry.getKey() + " 必须提供 GET /list 列表端点");
            assertTrue(source.contains("@GetMapping(\"/{id}\")"),
                    entry.getKey() + " 必须提供 GET /{id} 详情端点");
            totalWrites += writes;
        }
        assertEquals(12, totalWrites, "写端点总数应为 12");
    }

    @Test
    void services_forbidPhysicalDeleteAndAppendOnlyWritesStayImmutable() {
        Pattern deleteMethod = Pattern.compile("\\b(delete|remove)[A-Za-z]*\\s*\\(");
        List<Path> files = new ArrayList<>();
        for (String dir : List.of(
                "bory-gad/src/main/java/com/bory/gad/report/snapshot/service",
                "bory-gad/src/main/java/com/bory/gad/report/governance/service")) {
            files.addAll(listJava(Path.of(dir)));
            files.addAll(listJava(Path.of(dir, "impl")));
        }
        assertEquals(23, files.size(),
                "9C 域应扫描到 7 接口 + 13 实现/写事务 + 2 支撑 + 1 重复计数外共 23 个源文件");
        for (Path relative : files) {
            String source = read(relative);
            assertFalse(deleteMethod.matcher(source).find(),
                    relative + " 不允许提供物理删除方法");
        }
        for (String name : List.of(
                "bory-gad/src/main/java/com/bory/gad/report/snapshot/service/IReportSnapshotBatchService.java",
                "bory-gad/src/main/java/com/bory/gad/report/snapshot/service/IReportSnapshotDataService.java",
                "bory-gad/src/main/java/com/bory/gad/report/snapshot/service/IReportGroupSummaryBatchService.java",
                "bory-gad/src/main/java/com/bory/gad/report/snapshot/service/IReportGroupSummaryLineService.java",
                "bory-gad/src/main/java/com/bory/gad/report/governance/service/IReportPermissionService.java",
                "bory-gad/src/main/java/com/bory/gad/report/governance/service/IReportAccessAuditService.java",
                "bory-gad/src/main/java/com/bory/gad/report/governance/service/IReportDataQualityCheckService.java")) {
            String source = read(Path.of(name));
            assertTrue(source.contains("page("), name + " 必须提供 page 查询");
            assertTrue(source.contains("detail("), name + " 必须提供 detail 查询");
        }
        for (String appendOnly : List.of(
                "bory-gad/src/main/java/com/bory/gad/report/snapshot/service/impl/ReportSnapshotDataTxService.java",
                "bory-gad/src/main/java/com/bory/gad/report/snapshot/service/impl/ReportGroupSummaryLineTxService.java",
                "bory-gad/src/main/java/com/bory/gad/report/governance/service/impl/ReportAccessAuditTxService.java",
                "bory-gad/src/main/java/com/bory/gad/report/governance/service/impl/ReportDataQualityCheckTxService.java")) {
            String source = read(Path.of(appendOnly));
            assertTrue(source.contains(".insert("), appendOnly + " 必须只做插入");
            assertFalse(source.contains(".update("), appendOnly + " 明细/审计/检查记录不允许更新");
        }
        String quality = read(Path.of(
                "bory-gad/src/main/java/com/bory/gad/report/governance/service/impl/ReportDataQualityCheckServiceImpl.java"));
        for (String forbidden : List.of("com.bory.gad.expense", "com.bory.gad.canteen",
                "com.bory.gad.visitor")) {
            assertFalse(quality.contains(forbidden),
                    "数据质量检查不得直接访问或回写源业务域：" + forbidden);
        }
    }

    private static List<Path> listJava(Path relativeDir) {
        Path dir = repoRoot().resolve(relativeDir);
        List<Path> result = new ArrayList<>();
        try (var stream = Files.list(dir)) {
            for (Path file : stream.toList()) {
                String fileName = file.getFileName().toString();
                if (fileName.endsWith(".java")) {
                    result.add(relativeDir.resolve(fileName));
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("列目录失败：" + relativeDir, ex);
        }
        return result;
    }
}
