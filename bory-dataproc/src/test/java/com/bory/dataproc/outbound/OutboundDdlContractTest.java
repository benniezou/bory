package com.bory.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.dataproc.outbound.domain.ApiOutboundAllowlist;
import com.bory.dataproc.outbound.domain.ApiOutboundAttempt;
import com.bory.dataproc.outbound.domain.ApiOutboundOutbox;
import com.bory.dataproc.outbound.domain.ApiOutboundTask;

/**
 * DDL / 实体 / 真库 三方对账（P-06 落库口径）。
 *
 * <p>三张表的结构只有一份来源（{@code src/main/resources/mapper/outbound/api_outbound_gateway.sql}），
 * 但「改了实体忘了改表」这类漂移在 MyBatis-Plus 下不会编译报错，只会在现网第一次写入时炸
 * Unknown column。所以这里同时比对：
 * <ul>
 *   <li>实体声明的列 ∈ DDL 文本；</li>
 *   <li>H2（由同一份 DDL 机械转换建出）实际列集 = 实体列集 —— 顺带证明转换没吃列；</li>
 *   <li>归档表与主表列集一致（{@code CREATE TABLE ... LIKE} 的语义）。</li>
 * </ul>
 *
 * @author bory
 */
@DisplayName("外呼网关 DDL 对账：实体、脚本、真库三方一致")
class OutboundDdlContractTest
{
    private static final String RAW_DDL = OutboundTestHarness.readDdl();

    private static OutboundTestHarness db;

    @BeforeAll
    static void boot()
    {
        db = OutboundTestHarness.open("ddl_" + System.nanoTime());
    }

    @AfterAll
    static void shutdown()
    {
        db.close();
    }

    @Test
    @DisplayName("DDL 资源可读且体量正常（防止脚本被清空）")
    void ddlResourceIsPresent()
    {
        assertTrue(RAW_DDL.length() > 4000, "DDL 体量异常，只有 " + RAW_DDL.length() + " 字符");
        for (String table : new String[] { "api_outbound_task", "api_outbound_task_history",
                "api_outbound_attempt", "api_outbound_attempt_history", "api_outbound_outbox",
                "api_outbound_allowlist" })
        {
            assertTrue(RAW_DDL.contains("CREATE TABLE IF NOT EXISTS " + table), "缺少建表语句: " + table);
        }
    }

    @Test
    @DisplayName("任务表列集：实体 ⊆ 脚本 == H2 实建")
    void taskColumnsAgree()
    {
        Set<String> entity = columns(ApiOutboundTask.class);
        assertTrue(entity.size() >= 38, "实体列采集范围异常: " + entity.size());
        Set<String> script = ddlColumns("api_outbound_task", 38);
        Set<String> actual = dbColumns("api_outbound_task");

        assertEquals(script, actual, "DDL 转 H2 后列集变了（转换吃列） -> 多出: " + diff(actual, script)
                + " / 缺少: " + diff(script, actual));
        assertAgree("api_outbound_task", entity, actual);
        assertTrue(actual.size() >= 38, "实建列数异常: " + actual.size());
        assertFalse(actual.contains("execution_id"), "参考实现的 execution_id 不该带过来（已并入 attempt 表）");
        assertFalse(actual.contains("payload_uuid"), "UUID 主键的痕迹不该存在");
    }

    /**
     * 实体有、表里没有 —— 现网第一次写入就 Unknown column，必须红。
     * 表里有、实体没有 —— 只允许 {@link #SQL_ONLY_COLUMNS}：那些列由状态机 SQL 显式写，
     * 故意不进实体，免得 MP 的自动填充和 SQL 里的 NOW(3) 抢同一个时钟。
     */
    private static final Set<String> SQL_ONLY_COLUMNS = Set.of("update_time");

    private static void assertAgree(String table, Set<String> entity, Set<String> actual)
    {
        Set<String> missing = diff(entity, actual);
        assertTrue(missing.isEmpty(), table + " 实体声明了但表里没有的列: " + missing);
        Set<String> extra = diff(actual, entity);
        assertTrue(SQL_ONLY_COLUMNS.containsAll(extra),
                table + " 表里多出了没人写的列（要么补实体，要么删列）: " + extra);
    }

    @Test
    @DisplayName("明细表列集：attempt / outbox 同样对账")
    void detailColumnsAgree()
    {
        for (Class<?> type : new Class<?>[] { ApiOutboundAttempt.class, ApiOutboundOutbox.class })
        {
            String table = tableOf(type);
            Set<String> entity = columns(type);
            Set<String> actual = dbColumns(table);
            assertAgree(table, entity, actual);
            assertEquals(ddlColumns(table, 10), actual, table + " 脚本与实建列集不一致");
            assertTrue(actual.size() >= 10, table + " 采集范围异常: " + actual.size());
        }
    }

    @Test
    @DisplayName("Outbox 租约列与索引：回收崩溃 PUBLISHING 并支持 attempt fencing")
    void outboxHasLeaseColumnsAndIndex()
    {
        Set<String> outbox = dbColumns("api_outbound_outbox");
        assertTrue(outbox.contains("lease_until") && outbox.contains("lease_owner"),
                "api_outbound_outbox 缺少租约列: " + outbox);
        assertTrue(columns(ApiOutboundOutbox.class).containsAll(Set.of("lease_until", "lease_owner")),
                "ApiOutboundOutbox 实体未映射租约列");
        String ddl = RAW_DDL.toLowerCase(Locale.ROOT);
        assertTrue(ddl.contains("lease_until") && ddl.contains("lease_owner"),
                "生产 DDL 缺少租约列");
        assertTrue(ddl.contains("idx_outbox_lease"), "生产 DDL 缺少租约回收索引 idx_outbox_lease");
    }

    @Test
    @DisplayName("归档表与主表同构（LIKE 语义等价实现）")
    void historyTableMirrorsTaskTable()
    {
        Set<String> task = dbColumns("api_outbound_task");
        Set<String> history = dbColumns("api_outbound_task_history");
        assertTrue(task.size() >= 38 && history.size() >= 38,
                "主表/归档表列数异常: task=" + task.size() + " history=" + history.size());
        assertEquals(task, history, "归档表列集必须与主表一致，否则 INSERT...SELECT 会静默掉列");
        assertTrue(RAW_DDL.toLowerCase(Locale.ROOT).contains("like api_outbound_task"),
                "归档表应靠 CREATE TABLE ... LIKE 保持同构");
        assertTrue(RAW_DDL.toLowerCase(Locale.ROOT).contains(
                        "alter table api_outbound_task_history drop index uk_outb_idempotency"),
                "归档表继承的幂等唯一索引必须移除，否则跨时间复用幂等键会让归档 INSERT 撞键");
    }

    @Test
    @DisplayName("尝试归档表与 attempt 主表同构，避免清理删除后尝试记录永久丢失")
    void attemptHistoryTableMirrorsAttemptTable()
    {
        Set<String> attempt = dbColumns("api_outbound_attempt");
        Set<String> history = dbColumns("api_outbound_attempt_history");
        assertTrue(attempt.size() >= 10 && history.size() >= 10,
                "attempt/归档表列数异常: attempt=" + attempt.size() + " history=" + history.size());
        assertEquals(attempt, history, "尝试归档表列集必须与 attempt 主表一致，否则 INSERT...SELECT 会静默掉列");
        assertTrue(RAW_DDL.toLowerCase(Locale.ROOT).contains("like api_outbound_attempt"),
                "尝试归档表应靠 CREATE TABLE ... LIKE 保持同构");
    }

    @Test
    @DisplayName("主键与幂等约束：雪花 BIGINT 主键 + (tenant_id, idempotency_key) 唯一")
    void identityAndIdempotencyConstraints()
    {
        TableId id = firstIdField();
        assertNotNull(id, "ApiOutboundTask 必须显式声明 @TableId");
        assertEquals(IdType.ASSIGN_ID, id.type(), "本仓口径是雪花 Long，不是 UUID/自增");
        assertEquals("task_id", id.value());

        Set<String> task = dbColumns("api_outbound_task");
        assertTrue(task.contains("lease_token") && task.contains("lock_owner") && task.contains("lock_until"),
                "租约三列缺一不可，否则 fencing 无凭据");
        assertTrue(task.contains("idempotency_key") && task.contains("tenant_id"));

        // 行为证明比抓元数据可靠：直接撞索引。幂等唯一键是投递去重的最后一道闸，
        // 服务层的预读在高并发下一定能被绕过，只有数据库约束是真的。
        ApiOutboundTask first = newRow("T_DDL", "KEY-DDL-1");
        db.taskMapper.insert(first);
        Throwable dup = catchThrowable(() -> db.taskMapper.insert(newRow("T_DDL", "KEY-DDL-1")));
        assertNotNull(dup, "同 (tenant_id, idempotency_key) 的第二行插进去了 —— 唯一索引没建");
        assertTrue(mentionsUnique(dup), "报的不是唯一冲突: " + dup);

        // 不同租户同 key 必须放行（幂等是租户内的，跨租户撞号不该互斥）
        db.taskMapper.insert(newRow("T_OTHER", "KEY-DDL-1"));

        Throwable pk = catchThrowable(() -> db.taskMapper.insert(again(first)));
        assertNotNull(pk, "主键约束缺失");
        assertTrue(mentionsUnique(pk), "报的不是主键冲突: " + pk);
    }

    /**
     * 白名单表单独对账。
     *
     * <p>「没有 del_flag」与「(tenant_id, host_pattern) 绝对唯一」是同一个决定的两面：
     * 留软删行就会挡后续登记，所以删除必须物理；物理删除又要求判定只认 status='0'，
     * 否则「停用」这个动作没有意义。动任何一边都会让判定口径与登记台账分叉。
     */
    @Test
    @DisplayName("白名单表：列集对账 + 绝对唯一 + 不留软删列")
    void allowlistTableIsHardUnique()
    {
        Set<String> entity = columns(ApiOutboundAllowlist.class);
        Set<String> actual = dbColumns("api_outbound_allowlist");
        assertEquals(ddlColumns("api_outbound_allowlist", 8), actual, "脚本与实建列集不一致（转换吃列）");
        assertAgree("api_outbound_allowlist", entity, actual);
        assertFalse(actual.contains("del_flag"), "这张表刻意不留软删列：软删行会占住唯一键");

        db.allowlistMapper.insert(allowRow("T_ALLOW", "api.partner-a.example.com", "0"));

        // 停用行也撞唯一键：索引不看 status —— 「先停再登记同一条」要走删除，而不是并存两行
        Throwable dup = catchThrowable(
                () -> db.allowlistMapper.insert(allowRow("T_ALLOW", "api.partner-a.example.com", "1")));
        assertNotNull(dup, "同租户同模式还能重复登记 —— 唯一索引没建");
        assertTrue(mentionsUnique(dup), "报的不是唯一冲突: " + dup);

        db.allowlistMapper.insert(allowRow("T_ALLOW_B", "api.partner-a.example.com", "0"));
        db.allowlistMapper.insert(allowRow("T_ALLOW_C", "oa.company.local", "1"));
        assertEquals(List.of("api.partner-a.example.com"), db.allowlistMapper.selectEnabledPatterns("T_ALLOW"),
                "读取路径混进了别的租户或没排序（缓存与排障都对不上）");
        assertTrue(db.allowlistMapper.selectEnabledPatterns("T_ALLOW_C").isEmpty(),
                "停用行仍在判定里 —— status 没被读取路径尊重");
        assertEquals(1L, db.allowlistMapper.selectCount(Wrappers.<ApiOutboundAllowlist>lambdaQuery()
                .eq(ApiOutboundAllowlist::getTenantId, "T_ALLOW_C")), "停用行被物理删掉了，收紧动作没有留痕");
        assertTrue(db.allowlistMapper.selectDistinctTenants()
                .containsAll(List.of("T_ALLOW", "T_ALLOW_B", "T_ALLOW_C")));
        assertNotNull(db.allowlistMapper.selectDbNow(), "库时钟取不到，审计列会退回应用时钟");
    }

    private static ApiOutboundAllowlist allowRow(String tenant, String pattern, String status)
    {
        ApiOutboundAllowlist row = new ApiOutboundAllowlist();
        row.setTenantId(tenant);
        row.setHostPattern(pattern);
        row.setStatus(status);
        java.util.Date now = new java.util.Date();
        row.setCreateBy("TEST");
        row.setGmtCreate(now);
        row.setUpdateBy("TEST");
        row.setGmtModified(now);
        return row;
    }

    private static boolean mentionsUnique(Throwable t)
    {
        for (Throwable c = t; c != null; c = c.getCause() == c ? null : c.getCause())
        {
            String m = String.valueOf(c.getMessage()).toLowerCase(Locale.ROOT);
            if (m.contains("unique") || m.contains("duplicate") || m.contains("primary"))
            {
                return true;
            }
        }
        return false;
    }

    private static Throwable catchThrowable(Runnable r)
    {
        try
        {
            r.run();
            return null;
        }
        catch (Throwable t)
        {
            return t;
        }
    }

    /** 复用同一主键、换个幂等键：只可能撞主键，用来区分两类约束 */
    private static ApiOutboundTask again(ApiOutboundTask src)
    {
        ApiOutboundTask t = newRow(src.getTenantId(), "KEY-DDL-REPLAY");
        t.setTaskId(src.getTaskId());
        return t;
    }

    private static ApiOutboundTask newRow(String tenant, String key)
    {
        ApiOutboundTask t = new ApiOutboundTask();
        t.setTenantId(tenant);
        t.setIdempotencyKey(key);
        t.setBizType("DDL");
        t.setBizTraceId("TRACE-" + key);
        t.setTargetScheme("https");
        t.setTargetHost("example.com");
        t.setTargetPort(443);
        t.setTargetPath("/");
        t.setHttpMethod("POST");
        t.setStatus("PENDING");
        t.setAttemptNo(0);
        t.setMaxAttempts(3);
        t.setTimeoutMs(5000);
        t.setNextRetryTime(new java.util.Date());
        t.setResponseTruncated(0);
        t.setCreateBy("TEST");
        java.util.Date now = new java.util.Date();
        t.setGmtCreate(now);
        t.setUpdateBy("TEST");
        t.setGmtModified(now);
        return t;
    }

    @Test
    @DisplayName("原始脚本是 MySQL 口径：保留注释、引擎与 NOW(3)")
    void rawScriptKeepsMysqlDialect()
    {
        String lower = RAW_DDL.toLowerCase(Locale.ROOT);
        assertTrue(lower.contains("engine = innodb"), "生产脚本被去掉了 MySQL 引擎子句");
        assertTrue(lower.contains("comment '"), "生产脚本被去掉了列注释");
        assertTrue(lower.contains("datetime(3)"), "时钟精度必须是毫秒级，见 P-06 的 NOW(3) 口径");
        // 转换后只应少掉这些子句，列名一个不能少（由上面三个用例保证）
        String h2 = OutboundTestHarness.toH2(RAW_DDL).toLowerCase(Locale.ROOT);
        assertFalse(h2.contains("engine ="), "H2 转换没清掉 MySQL 子句");
        assertFalse(h2.contains("drop index"), "H2 转换没清掉仅适配 MySQL 的归档索引 ALTER");
        assertTrue(h2.contains("create table") && h2.contains("api_outbound_outbox"));
    }

    // ==========================================================================
    // 辅助
    // ==========================================================================
    private static TableId firstIdField()
    {
        for (Field f : ApiOutboundTask.class.getDeclaredFields())
        {
            TableId ann = f.getAnnotation(TableId.class);
            if (ann != null)
            {
                return ann;
            }
        }
        return null;
    }

    private static String tableOf(Class<?> type)
    {
        TableName ann = type.getAnnotation(TableName.class);
        assertNotNull(ann, type + " 必须声明 @TableName");
        return ann.value();
    }

    /** 实体（含父类 BaseEntity）映射到的列名，规则与 MyBatis-Plus 默认一致 */
    private static Set<String> columns(Class<?> type)
    {
        Set<String> out = new LinkedHashSet<>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass())
        {
            for (Field f : c.getDeclaredFields())
            {
                if (f.isSynthetic() || Modifier.isStatic(f.getModifiers()) || Modifier.isTransient(f.getModifiers()))
                {
                    continue;
                }
                TableField tf = f.getAnnotation(TableField.class);
                if (tf != null && !tf.exist())
                {
                    continue;
                }
                if (tf != null && !tf.value().isEmpty())
                {
                    out.add(tf.value().toLowerCase(Locale.ROOT));
                    continue;
                }
                TableId tid = f.getAnnotation(TableId.class);
                if (tid != null)
                {
                    out.add(!tid.value().isEmpty() ? tid.value().toLowerCase(Locale.ROOT) : snake(f.getName()));
                    continue;
                }
                out.add(snake(f.getName()));
            }
        }
        return out;
    }

    private static String snake(String name)
    {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < name.length(); i++)
        {
            char c = name.charAt(i);
            if (Character.isUpperCase(c) && i > 0)
            {
                sb.append('_');
            }
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString();
    }

    /** 建表体里的列定义行：列名后紧跟已知类型关键字；约束续行（IN (...)/COMMENT）自然被排除 */
    private static final java.util.regex.Pattern COLUMN_LINE = java.util.regex.Pattern.compile(
            "^\\s*`?([a-z_][a-z0-9_]*)`?\\s+(BIGINT|INT|INTEGER|SMALLINT|TINYINT|DECIMAL|NUMERIC"
                    + "|VARCHAR|CHAR|TEXT|MEDIUMTEXT|LONGTEXT|DATETIME|DATE|TIMESTAMP|JSON|BLOB)\\b",
            java.util.regex.Pattern.CASE_INSENSITIVE);

    /** 从原始 DDL 文本里抠出某张表的列名（只做结构对账，不解析类型） */
    private static Set<String> ddlColumns(String table, int minColumns)
    {
        int start = findCreate(table);
        assertTrue(start >= 0, "找不到建表语句: " + table);
        int end = RAW_DDL.indexOf('(', start) + 1;
        int stop = RAW_DDL.indexOf("\n)", end);
        assertTrue(stop > end, "建表语句不完整: " + table);
        Set<String> cols = new LinkedHashSet<>();
        for (String line : RAW_DDL.substring(end, stop).split("\n"))
        {
            java.util.regex.Matcher m = COLUMN_LINE.matcher(line);
            if (m.find())
            {
                cols.add(m.group(1).toLowerCase(Locale.ROOT));
            }
        }
        assertTrue(cols.size() >= minColumns, table + " 的列采集范围异常: " + cols.size());
        return cols;
    }

    /** 定位建表语句起点：表名后必须是非标识符字符，避免 api_outbound_task 命中 _history */
    private static int findCreate(String table)
    {
        String needle = "CREATE TABLE IF NOT EXISTS " + table;
        int at = 0;
        while ((at = RAW_DDL.indexOf(needle, at)) >= 0)
        {
            int next = at + needle.length();
            char after = next < RAW_DDL.length() ? RAW_DDL.charAt(next) : ' ';
            if (!(Character.isLetterOrDigit(after) || after == '_'))
            {
                return at;
            }
            at = next;
        }
        return -1;
    }

    private static Set<String> dbColumns(String table)
    {
        Set<String> cols = new TreeSet<>();
        try (Connection c = db.newConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT LOWER(COLUMN_NAME) FROM INFORMATION_SCHEMA.COLUMNS WHERE LOWER(TABLE_NAME) = ?"))
        {
            ps.setString(1, table.toLowerCase(Locale.ROOT));
            try (ResultSet rs = ps.executeQuery())
            {
                while (rs.next())
                {
                    cols.add(rs.getString(1));
                }
            }
        }
        catch (Exception e)
        {
            throw new AssertionError("读取 " + table + " 列失败", e);
        }
        assertFalse(cols.isEmpty(), "表不存在或没列: " + table);
        return cols;
    }

    private static Set<String> diff(Set<String> a, Set<String> b)
    {
        Set<String> out = new TreeSet<>(a);
        out.removeAll(b);
        return out;
    }
}
