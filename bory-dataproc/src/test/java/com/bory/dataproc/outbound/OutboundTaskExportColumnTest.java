package com.bory.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.common.annotation.Excel;
import com.bory.common.annotation.Excel.ColumnType;
import com.bory.dataproc.outbound.domain.ApiOutboundTask;
import com.bory.dataproc.outbound.domain.OutboundStatus;

/**
 * 台账导出的列口径（{@code system:outbound:export} 能看到什么）。
 *
 * <p>导出的用途是给业务方对账，不是排障转储。一旦 {@code requestBody} 这类列被顺手标上
 * {@code @Excel}，任何有导出权限的角色就能批量拉走对端报文原文（可能含个人信息、合同价），
 * 权限模型里「能下载表格」和「能读报文」就成了同一件事。所以列集合要当契约锁，
 * 而不是靠 review 时肉眼盯。
 *
 * <p>{@code ExcelUtil} 只导出标了 {@code @Excel} 的字段，且会把父类字段一起收进来 ——
 * 因此这里只扫本类声明字段：给 {@code BaseEntity} 加注解会全仓生效，那属于另一个决定。
 *
 * @author bory
 */
@DisplayName("外呼台账导出列：敏感字段不入表、枚举有中文、长 ID 不降精度")
class OutboundTaskExportColumnTest
{
    /** 报文与凭证类字段：对账用不上，泄露了却是实打实的数据出口 */
    private static final List<String> NEVER_EXPORTED = List.of("requestBody", "requestHeaders",
            "bodySha256", "credentialKey", "authType", "queryParams", "responseBytes",
            "lastRetryAfterMs", "leaseToken", "lockOwner", "lockUntil", "targetScheme", "targetPort",
            "timeoutMs", "maxAttempts");

    /** 对账最少要能对上行：任务号 + 定位列 + 结局列 */
    private static final List<String> MUST_EXPORT = List.of("taskId", "tenantId", "idempotencyKey",
            "bizType", "bizTraceId", "targetHost", "targetPath", "httpMethod", "status",
            "attemptNo", "nextRetryTime", "lastStatusCode", "lastOutcome", "lastErrorCode",
            "lastErrorMsg", "responseTruncated", "durationMs");

    @Test
    @DisplayName("导出列集合 = 台账清单，敏感列一条都不在")
    void exportedColumnsAreExactlyTheLedgerSet()
    {
        Set<String> exported = new LinkedHashSet<>();
        for (Field f : annotated())
        {
            exported.add(f.getName());
        }
        assertTrue(exported.size() >= 17, "导出列采集范围异常: " + exported.size());
        assertEquals(new TreeSet<>(MUST_EXPORT), new TreeSet<>(exported),
                "导出列与台账口径不一致（多了要说明为什么，少了前端对不上账）");
        for (String forbidden : NEVER_EXPORTED)
        {
            assertFalse(exported.contains(forbidden), "导出列里混进了敏感字段: " + forbidden);
        }
    }

    @Test
    @DisplayName("列名与顺序唯一：重名会被 Excel 表头合并，sort 断号说明有人在中间插队")
    void headerNamesAndOrderAreUnique()
    {
        Set<String> names = new TreeSet<>();
        Set<Integer> sorts = new TreeSet<>();
        for (Field f : annotated())
        {
            Excel excel = f.getAnnotation(Excel.class);
            assertFalse(excel.name().isBlank(), f.getName() + " 的列名为空，表头会成一串空格");
            assertTrue(names.add(excel.name()), "列名重复: " + excel.name());
            assertTrue(sorts.add(excel.sort()), "列顺序值重复: " + excel.sort());
        }
        assertEquals(new TreeSet<>(range(1, sorts.size())), sorts,
                "列顺序不是连续的 1..n，多半是插列时忘了顺延");
    }

    @Test
    @DisplayName("长 ID 不许落进数值单元格：19 位雪花 ID 会被按 double 精度写丢尾数")
    void longIdsStayTextTyped()
    {
        int guarded = 0;
        for (Field f : annotated())
        {
            if (long.class.equals(f.getType()) || Long.class.equals(f.getType())
                    || int.class.equals(f.getType()) || Integer.class.equals(f.getType()))
            {
                guarded++;
                assertNotEquals(ColumnType.NUMERIC, f.getAnnotation(Excel.class).cellType(),
                        f.getName() + " 是整型列却标了 NUMERIC；雪花 ID 超过 double 有效位，导出即失真");
            }
        }
        assertTrue(guarded >= 4, "整型导出列采集范围异常: " + guarded);
    }

    /** 状态/启停这类枚举列必须带中文映射：导出物是给业务方看的，不是给日志检索用的 */
    @Test
    @DisplayName("状态列的中文映射覆盖 OutboundStatus 全集，新增状态不会静默漏译")
    void statusColumnTranslatesEveryEnumValue()
    {
        Excel status = field("status").getAnnotation(Excel.class);
        Set<String> mapped = new TreeSet<>();
        for (String pair : status.readConverterExp().split(","))
        {
            int at = pair.indexOf('=');
            assertTrue(at > 0, "映射串形态异常: " + pair);
            mapped.add(pair.substring(0, at).trim());
            assertFalse(pair.substring(at + 1).trim().isEmpty(), pair + " 没有中文译名");
        }
        Set<String> declared = new TreeSet<>();
        for (OutboundStatus s : OutboundStatus.values())
        {
            declared.add(s.name());
        }
        assertEquals(declared, mapped, "状态列映射与枚举不同步（导出会露出原始码）");
        assertTrue(OutboundStatus.values().length >= 7, "状态枚举采集范围异常");
    }

    @Test
    @DisplayName("时间列带显式格式：不带的话各区域设置读出来的时刻不一样")
    void dateColumnsCarryFormat()
    {
        for (Field f : annotated())
        {
            if (Date.class.isAssignableFrom(f.getType()))
            {
                assertEquals("yyyy-MM-dd HH:mm:ss", f.getAnnotation(Excel.class).dateFormat(),
                        f.getName() + " 是时刻列却没写格式");
            }
        }
        assertTrue(Arrays.stream(annotated()).anyMatch(f -> Date.class.isAssignableFrom(f.getType())),
                "时刻列采集为空，断言成了空跑");
    }

    // ==========================================================================
    private static Field[] annotated()
    {
        return Arrays.stream(ApiOutboundTask.class.getDeclaredFields())
                .filter(f -> !f.isSynthetic() && !Modifier.isStatic(f.getModifiers()))
                .filter(f -> f.isAnnotationPresent(Excel.class))
                .toArray(Field[]::new);
    }

    private static Field field(String name)
    {
        for (Field f : ApiOutboundTask.class.getDeclaredFields())
        {
            if (f.getName().equals(name))
            {
                return f;
            }
        }
        throw new AssertionError("字段不存在: " + name);
    }

    private static Set<Integer> range(int from, int to)
    {
        Set<Integer> out = new TreeSet<>();
        for (int i = from; i <= to; i++)
        {
            out.add(i);
        }
        return out;
    }
}
