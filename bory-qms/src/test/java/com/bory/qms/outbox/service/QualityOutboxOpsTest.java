package com.bory.qms.outbox.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.bory.qms.outbox.domain.OutboxDeadLetterVo;
import com.bory.qms.outbox.mapper.IntegrationOutboxMapper;
import com.bory.qms.outbox.service.impl.QualityOutboxServiceImpl;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * N-182 剩余项：死信要有列表出口、人工重投要有写出口。
 *
 * <p>DEAD 是 N-182 引入的终态：触顶后 {@code next_retry_at} 被清空，行就此离开
 * {@code selectConsumable} 的视野。指标出口（N-183）只给一个 dead 计数，运维看得到有几条死信、
 * 看不到是哪几条，也没有任何把行放回队列的手段——只能人工改库，而改库没有留痕。</p>
 */
class QualityOutboxOpsTest
{
    /** 与消费者 selectConsumable 的 retry_count &lt; maxRetry 前提同口径 */
    private static final int CONSUMER_MAX_RETRY = 5;

    @Test
    void deadLetterQueryNeverSelectsPayloadJson()
    {
        String sql = selectSqlOf("selectDeadLetters").toLowerCase();

        assertTrue(!sql.contains("payload_json"),
                "死信列表一旦选出 payload_json，事件原文会随运维接口整批离开 QMS: " + sql);
        assertTrue(!sql.contains("select *") && !sql.contains("select o.*"),
                "死信列表要用显式列清单，SELECT * 会把后续新增的敏感列一起带出: " + sql);
    }

    /** 死信只可能是目标系统消费失败触顶的行；不限终态会把成功事件当死信重投。 */
    @Test
    void deadLetterQueryIsNarrowedToDeadRows()
    {
        String sql = selectSqlOf("selectDeadLetters");

        assertTrue(Pattern.compile("(?is)publish_status\\s*=\\s*'dead'").matcher(sql).find(),
                "死信列表缺 publish_status='DEAD' 过滤: " + sql);
        assertTrue(sql.contains("#{targetSystem}"),
                "死信列表要按目标系统收窄，与指标出口同口径: " + sql);
        assertTrue(Pattern.compile("(?is)\\blimit\\s+#\\{limit}").matcher(sql).find(),
                "死信列表必须带 LIMIT，死信积压时可以一次拉出整表: " + sql);
    }

    @Test
    void replayOnlyWritesFromDeadTerminalState()
    {
        String sql = updateSqlOf("requeueForReplay");
        String where = sql.substring(indexAfterWhere(sql));

        assertTrue(Pattern.compile("(?is)publish_status\\s*=\\s*'dead'").matcher(where).find(),
                "重投的 WHERE 必须只认 DEAD 终态，否则在途/已成功的事件会被改写重放: " + sql);
        for (String forbidden : List.of("'processing'", "'success'", "'pending'"))
        {
            assertTrue(!where.toLowerCase().contains(forbidden),
                    "重投条件放行了 " + forbidden + "，等于允许重复搬运同一条事件: " + sql);
        }
        assertTrue(where.contains("#{targetSystem}"),
                "重投必须限定有消费者的目标系统，否则行回到 PENDING 也无人取: " + sql);
    }

    /**
     * 只改状态不清计数是静默失败：消费者按 {@code retry_count < 5} 取单，触顶行回到 PENDING
     * 仍被同一条前提排除，运维看到「重投成功」但积压一动不动。
     */
    @Test
    void replayClearsRetryAndBackoffState()
    {
        String sql = updateSqlOf("requeueForReplay");
        String set = sql.substring(sql.toLowerCase().indexOf("set") + 3, indexAfterWhere(sql));

        assertTrue(Pattern.compile("(?is)publish_status\\s*=\\s*'pending'").matcher(set).find(),
                "重投要把状态放回 PENDING: " + sql);
        assertTrue(Pattern.compile("(?is)retry_count\\s*=\\s*0").matcher(set).find(),
                "重投不清零 retry_count，行回不到消费者的可取单集合（前提是 retry_count < "
                        + CONSUMER_MAX_RETRY + "）: " + sql);
        assertTrue(Pattern.compile("(?is)next_retry_at\\s*=\\s*null").matcher(set).find(),
                "重投不清空 next_retry_at，退避时间会把行挡在队列外: " + sql);
        assertTrue(Pattern.compile("(?is)updated_at\\s*=\\s*sysdate\\(\\)").matcher(set).find(),
                "写入口的时间必须与既有回写同用数据库时钟，否则 stale 判定混用两套时钟: " + sql);
    }

    @Test
    void deadLetterVoCarriesNoPayloadField()
    {
        List<String> fields = fieldNameList(OutboxDeadLetterVo.class);

        for (String forbidden : List.of("payloadJson", "payload"))
        {
            assertTrue(!fields.contains(forbidden),
                    "详情出口的类型层闸门失效：VO 含 " + forbidden + " 字段，SQL 加列就会直接外泄");
        }
        for (String required : List.of("id", "eventKey", "eventType", "publishStatus", "retryCount",
                "lastError", "createdAt", "updatedAt"))
        {
            assertTrue(fields.contains(required), "死信列表缺排障字段 " + required + "，运维无从定位事件");
        }
    }

    @Test
    void serviceCapsDeadLetterWindowAndUsesConsumerTargetSystem()
    {
        IntegrationOutboxMapper mapper = mock(IntegrationOutboxMapper.class);
        List<OutboxDeadLetterVo> page = List.of(new OutboxDeadLetterVo());
        when(mapper.selectDeadLetters(anyString(), anyInt())).thenReturn(page);
        QualityOutboxServiceImpl service = serviceWith(mapper);

        assertSame(page, service.selectDeadLetters(null));
        ArgumentCaptor<String> target = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Integer> limit = ArgumentCaptor.forClass(Integer.class);
        verify(mapper).selectDeadLetters(target.capture(), limit.capture());
        assertEquals(QualityOutboxServiceImpl.TARGET_SYSTEM, target.getValue());
        assertEquals(QualityOutboxServiceImpl.MAX_DEAD_LETTER_LIMIT, limit.getValue().intValue());

        service.selectDeadLetters(QualityOutboxServiceImpl.MAX_DEAD_LETTER_LIMIT * 25);
        ArgumentCaptor<Integer> oversize = ArgumentCaptor.forClass(Integer.class);
        verify(mapper, org.mockito.Mockito.times(2)).selectDeadLetters(anyString(), oversize.capture());
        assertEquals(QualityOutboxServiceImpl.MAX_DEAD_LETTER_LIMIT,
                oversize.getAllValues().get(1).intValue(), "调用方给的超窗口宽度没有被收窄");

        service.selectDeadLetters(20);
        ArgumentCaptor<Integer> narrow = ArgumentCaptor.forClass(Integer.class);
        verify(mapper, org.mockito.Mockito.times(3)).selectDeadLetters(anyString(), narrow.capture());
        assertEquals(20, narrow.getAllValues().get(2).intValue(), "调用方主动收窄的窗口被放大");
    }

    @Test
    void replayReturnsAffectedRowsForTheControllerToJudge()
    {
        IntegrationOutboxMapper mapper = mock(IntegrationOutboxMapper.class);
        when(mapper.requeueForReplay(7L, QualityOutboxServiceImpl.TARGET_SYSTEM)).thenReturn(1);
        QualityOutboxServiceImpl service = serviceWith(mapper);

        assertEquals(1, service.requeueForReplay(7L));
        verify(mapper).requeueForReplay(7L, QualityOutboxServiceImpl.TARGET_SYSTEM);
    }

    // ---------- 夹具 ----------

    private static QualityOutboxServiceImpl serviceWith(IntegrationOutboxMapper mapper)
    {
        QualityOutboxServiceImpl service = new QualityOutboxServiceImpl();
        try
        {
            Field field = QualityOutboxServiceImpl.class.getDeclaredField("outboxMapper");
            field.setAccessible(true);
            field.set(service, mapper);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException("QualityOutboxServiceImpl 缺 outboxMapper 字段，判据需复核", e);
        }
        return service;
    }

    private static List<String> fieldNameList(Class<?> type)
    {
        return java.util.Arrays.stream(type.getDeclaredFields())
                .filter(f -> !f.isSynthetic())
                .map(Field::getName)
                .toList();
    }

    private static int indexAfterWhere(String sql)
    {
        Matcher m = Pattern.compile("(?is)\\bwhere\\b").matcher(sql);
        assertTrue(m.find(), "语句没有 WHERE 条件，任何按 id 的改写都会波及全表: " + sql);
        return m.start();
    }

    private static String selectSqlOf(String methodName)
    {
        for (Method m : IntegrationOutboxMapper.class.getMethods())
        {
            if (m.getName().equals(methodName))
            {
                Select select = m.getAnnotation(Select.class);
                assertNotNull(select, methodName + " 缺 @Select 注解");
                return String.join(" ", select.value()).replaceAll("\\s+", " ");
            }
        }
        throw new AssertionError("IntegrationOutboxMapper 没有方法 " + methodName);
    }

    private static String updateSqlOf(String methodName)
    {
        for (Method m : IntegrationOutboxMapper.class.getMethods())
        {
            if (m.getName().equals(methodName))
            {
                Update update = m.getAnnotation(Update.class);
                assertNotNull(update, methodName + " 缺 @Update 注解");
                return String.join(" ", update.value()).replaceAll("\\s+", " ");
            }
        }
        throw new AssertionError("IntegrationOutboxMapper 没有方法 " + methodName);
    }
}
