package com.bory.framework.idempotency;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

/**
 * erp_idempotency_record 迁移脚本契约：必填列、三索引与可重跑建表声明。
 */
class IdempotencyMigrationContractTest
{
    @Test
    void migrationDdlContainsRequiredColumnsIndexesAndStatusCheck() throws Exception
    {
        String ddl = Files.readString(migrationPath());

        for (String column : new String[] {
                "idem_key", "biz_type", "biz_id", "request_hash", "status", "response_code",
                "response_summary", "locked_until", "expires_at", "created_by", "created_time", "updated_time",
                "token", "http_status", "response_json" })
        {
            assertTrue(ddl.contains(column), "缺少列定义: " + column);
        }
        assertTrue(ddl.contains("pk_erp_idem_record"), ddl);
        assertTrue(ddl.contains("idx_erp_idem_expire"), ddl);
        assertTrue(ddl.contains("idx_erp_idem_lock"), ddl);
        assertTrue(ddl.contains("'IN_PROGRESS', 'COMPLETED', 'FAILED'"), ddl);
        assertTrue(ddl.toUpperCase().contains("CREATE TABLE IF NOT EXISTS"), ddl);
        assertFalse(ddl.toUpperCase().contains("FETCH FIRST"), "迁移脚本不应依赖 MySQL 不一定支持的 FETCH FIRST 子查询删除");
    }

    private static Path migrationPath()
    {
        Path inModule = Path.of("..", "sql", "migration", "20261228_erp_idempotency_record.sql");
        if (Files.exists(inModule))
        {
            return inModule;
        }
        return Path.of("sql", "migration", "20261228_erp_idempotency_record.sql");
    }
}
