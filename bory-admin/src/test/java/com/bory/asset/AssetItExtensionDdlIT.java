package com.bory.asset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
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
 * IT 资产扩展建表脚本验证：重复执行幂等 + 目标结构齐备。
 * <p>
 * 本机无 mysql CLI，DDL 验证在测试环境直接执行脚本；
 * 脚本全部 CREATE TABLE IF NOT EXISTS，可安全重复执行。
 * 手工运行：{@code mvn -o -pl bory-admin -Dtest=AssetItExtensionDdlIT test}
 * </p>
 *
 * @author bory
 * @date 2026-12-06
 */
@SpringBootTest
class AssetItExtensionDdlIT
{
    /** DDL 脚本相对路径（兼容从仓库根或模块目录启动） */
    private static final String[] SCRIPT_CANDIDATES = {
        "sql/asset/08_asset_it_extension.sql", "../sql/asset/08_asset_it_extension.sql"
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
                + "AND TABLE_NAME IN ('asset_it_info_device','asset_it_computer','asset_it_server',"
                + "'asset_it_portable','asset_transfer_log')",
            Integer.class);
        assertEquals(5, tables, "五张 IT 扩展表应全部存在");

        // 结构不变量：active_flag 存储生成列 + 主档 1:1 唯一键含 active_flag
        for (String table : List.of("asset_it_info_device", "asset_it_computer", "asset_it_server", "asset_it_portable"))
        {
            assertEquals("STORED GENERATED", jdbcTemplate.queryForObject(
                "SELECT EXTRA FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() "
                    + "AND TABLE_NAME = ? AND COLUMN_NAME = 'active_flag'",
                String.class, table), table + ".active_flag 应为 STORED 生成列");
        }

        List<String> ukColumns = jdbcTemplate.queryForList(
            "SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) FROM information_schema.STATISTICS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_it_computer' "
                + "AND INDEX_NAME = 'uk_it_comp_asset_active' GROUP BY INDEX_NAME",
            String.class);
        assertEquals(List.of("asset_id,active_flag"), ukColumns, "一资产一电脑扩展唯一键应包含 active_flag");

        List<String> transferUk = jdbcTemplate.queryForList(
            "SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) FROM information_schema.STATISTICS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_transfer_log' "
                + "AND INDEX_NAME = 'uk_transfer_no_active' GROUP BY INDEX_NAME",
            String.class);
        assertEquals(List.of("transfer_no,active_flag"), transferUk, "流转单号唯一键应包含 active_flag");

        // 流转表关键列齐备
        List<String> columns = jdbcTemplate.queryForList(
            "SELECT COLUMN_NAME FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = 'asset_transfer_log' "
                + "AND COLUMN_NAME IN ('action_type','before_status','after_status','from_place_id','to_place_id')",
            String.class);
        assertEquals(5, columns.size(), "asset_transfer_log 关键列缺失: " + columns);
        assertTrue(columns.contains("action_type"));

        // 编码规则种子：ASSET_TRANSFER 规则头（status '0' = 启用）
        assertEquals(1, jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM sys_code_rule WHERE rule_code = 'ASSET_TRANSFER' AND status = '0'",
            Integer.class), "ASSET_TRANSFER 编码规则种子应存在且启用（sys_code_rule）");
        assertEquals(1, jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM sys_number_rule WHERE rule_code = 'ASSET_TRANSFER' AND version = 1 AND status = 1",
            Integer.class), "ASSET_TRANSFER 迁移预留规则应存在且启用（sys_number_rule.status=1）");
        assertEquals(5, jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id "
                + "WHERE r.rule_code = 'ASSET_TRANSFER' AND r.version = 1",
            Integer.class), "ASSET_TRANSFER 应有 5 个片段");
    }

    private Path resolveScript() throws IOException
    {
        for (String candidate : SCRIPT_CANDIDATES)
        {
            Path path = Path.of(candidate);
            if (Files.exists(path))
            {
                return path;
            }
        }
        throw new IOException("未找到建表脚本，候选路径: " + String.join(", ", SCRIPT_CANDIDATES));
    }

    private void execute(Path script)
    {
        jdbcTemplate.execute((Connection connection) -> {
            ScriptUtils.executeSqlScript(connection, new EncodedResource(new FileSystemResource(script), "UTF-8"));
            return null;
        });
    }
}
