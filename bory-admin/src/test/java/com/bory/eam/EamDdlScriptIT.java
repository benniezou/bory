package com.bory.eam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;

/**
 * EAM 建表脚本验证：重复执行幂等 + 目标结构齐备。
 * <p>
 * 本机无 mysql CLI，DDL 验证改为在测试环境直接执行脚本；
 * 脚本全部 IF NOT EXISTS / information_schema 守卫，可安全重复执行。
 * </p>
 * 手工运行：{@code mvn -o -pl bory-admin -Dtest=EamDdlScriptIT test}
 *
 * @author bory
 * @date 2026-12-05
 */
@SpringBootTest
class EamDdlScriptIT
{
    /** DDL 脚本相对路径（兼容从仓库根或模块目录启动） */
    private static final String[] SCRIPT_CANDIDATES = {
        "sql/eam/01_eam_ddl.sql", "../sql/eam/01_eam_ddl.sql"
    };

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void ddlScriptIsIdempotentAndCreatesExpectedStructure() throws IOException
    {
        Path script = resolveScript();

        // 连续执行两遍：第一遍建结构，第二遍验证幂等
        execute(script);
        execute(script);

        Integer tables = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME IN ('eam_equipment','eam_maintenance_task','eam_calibration_record')",
            Integer.class);
        assertEquals(3, tables, "三张 EAM 表应全部存在");

        List<String> columns = jdbcTemplate.queryForList(
            "SELECT COLUMN_NAME FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = 'asset_repair_record' "
                + "AND COLUMN_NAME IN ('fault_type','start_time','downtime_minutes')",
            String.class);
        assertEquals(3, columns.size(), "asset_repair_record 应有 3 个新增列: " + columns);

        // 结构不变量：active_flag 虚拟生成列 + 含 active_flag 的唯一键组合
        assertEquals("VIRTUAL GENERATED", jdbcTemplate.queryForObject(
            "SELECT EXTRA FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = 'eam_equipment' AND COLUMN_NAME = 'active_flag'",
            String.class), "active_flag 应为 VIRTUAL 生成列");
        List<String> ukColumns = jdbcTemplate.queryForList(
            "SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) FROM information_schema.STATISTICS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'eam_equipment' "
                + "AND INDEX_NAME = 'uk_equip_asset_active' GROUP BY INDEX_NAME",
            String.class);
        assertEquals(List.of("asset_id,active_flag"), ukColumns, "一资产一设备唯一键应包含 active_flag");

        // 增量列的类型/可空/默认值
        List<String> columnDefs = jdbcTemplate.queryForList(
            "SELECT CONCAT(COLUMN_NAME,':',COLUMN_TYPE,':',IS_NULLABLE,':',IFNULL(COLUMN_DEFAULT,'NULL')) "
                + "FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = 'asset_repair_record' "
                + "AND COLUMN_NAME IN ('fault_type','start_time','downtime_minutes')",
            String.class);
        assertTrue(columnDefs.containsAll(List.of(
                "fault_type:varchar(64):YES:NULL",
                "start_time:datetime(3):YES:NULL",
                "downtime_minutes:int:NO:0")),
            "增量列类型/可空/默认值不符: " + columnDefs);

        // 雪花 ID：EAM 表不允许自增主键
        assertEquals(0, jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME LIKE 'eam\\_%' AND EXTRA LIKE '%auto_increment%'",
            Integer.class), "EAM 表不应存在自增列");
    }

    private void execute(Path script) throws IOException
    {
        EncodedResource resource = new EncodedResource(new FileSystemResource(script), StandardCharsets.UTF_8);
        try (Connection connection = jdbcTemplate.getDataSource().getConnection())
        {
            ScriptUtils.executeSqlScript(connection, resource);
        }
        catch (Exception e)
        {
            throw new IllegalStateException("执行 DDL 脚本失败: " + script, e);
        }
    }

    private Path resolveScript()
    {
        for (String candidate : SCRIPT_CANDIDATES)
        {
            Path path = Path.of(candidate);
            if (Files.exists(path))
            {
                return path;
            }
        }
        throw new IllegalStateException("找不到 sql/eam/01_eam_ddl.sql，当前目录: " + Path.of("").toAbsolutePath());
    }
}
