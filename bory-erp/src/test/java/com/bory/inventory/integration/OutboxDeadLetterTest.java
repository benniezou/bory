package com.bory.inventory.integration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import com.bory.inventory.domain.OutboxEvent;
import com.bory.inventory.mapper.OutboxMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.junit.jupiter.api.Test;

/**
 * N-182：重试耗尽的发件箱事件必须有可见终态。
 *
 * <p>活路径是 ERP 侧 {@link OutboxMapper}（QMS 侧同名 markFailed 全仓 0 生产调用方）：
 * 上限本已存在（{@code selectConsumable} 的 {@code retry_count < maxRetry}），真实缺陷是耗尽后
 * 仍写 FAILED——这些行只是被过滤器隐藏，与「还能重试」的 FAILED 无法区分，运维看不到死信。
 * 判定放在同一条 UPDATE 里比较数据库当前的 retry_count，避免 Java 侧读到过期计数后误判。
 */
class OutboxDeadLetterTest
{
    @Test
    void markFailedTerminatesExhaustedRowsAsDead()
    {
        String sql = sqlOf("markFailed");

        assertTrue(Pattern.compile("(?is)publish_status\\s*=\\s*case\\s+when\\s+retry_count\\s*\\+\\s*1\\s*>=\\s*#\\{maxretry}"
                + "\\s*then\\s+'dead'\\s+else\\s+'failed'\\s+end").matcher(sql).find(),
                "markFailed 未按「自增后是否触顶」分叉终态，耗尽事件仍一律写 FAILED: " + sql);
    }

    @Test
    void deadRowsLoseTheirNextRetryTime()
    {
        String sql = sqlOf("markFailed");

        assertTrue(Pattern.compile("(?is)next_retry_at\\s*=\\s*case\\s+when.*?then\\s+null").matcher(sql).find(),
                "转 DEAD 时未清 next_retry_at，运维无法用「无下次重试」判定这条事件已停: " + sql);
    }

    /** MySQL 单表 UPDATE 的 SET 从左到右取已更新的值，自增必须晚于每一处旧计数判定。 */
    @Test
    void retryCountIsIncrementedAfterTheTerminalDecision()
    {
        String sql = sqlOf("markFailed").toLowerCase();
        int increment = sql.indexOf("retry_count = retry_count + 1");
        assertTrue(increment >= 0, "markFailed 缺少重试自增: " + sql);

        int reads = 0;
        for (int at = sql.indexOf("retry_count + 1 >= "); at >= 0; at = sql.indexOf("retry_count + 1 >= ", at + 1))
        {
            reads++;
            assertTrue(at < increment, "自增早于第 " + reads + " 处触顶判定，该处读到的是新计数（DEAD 会晚一轮）: " + sql);
        }
        assertTrue(reads >= 2, "触顶判定不足 2 处（终态 + 下次重试时间），判据需同步复核: " + sql);
    }

    @Test
    void markFailedTakesTheSameRetryCapAsSelection()
    {
        List<String> params = paramNames("markFailed");

        assertTrue(params.contains("maxRetry"),
                "markFailed 缺 maxRetry 参数，上限只能由 Java 侧算：并发丢增量时会把死信留在 FAILED: " + params);
    }

    /** DEAD 一旦可被领取或回写就等于没有终态。当前已成立，锁住防止后续改动把它放回轮询。 */
    @Test
    void deadRowsAreInvisibleToTheConsumer()
    {
        for (String name : List.of("selectConsumable", "claim"))
        {
            String sql = sqlOf(name);
            assertFalse(sql.contains("'DEAD'"), name + " 把 DEAD 纳入了可消费/可领取集合: " + sql);
            assertTrue(sql.contains("'FAILED'"), name + " 不再枚举 PENDING/FAILED，判据需同步复核: " + sql);
        }
    }

    /** 探针有效性 + 接线证明：失败回写确实发生，且带上与取数同源的 maxRetry。 */
    @Test
    void failureWriteBackCarriesTheCapUsedForSelection() throws Exception
    {
        List<String> names = new ArrayList<>();
        List<List<Object>> args = new ArrayList<>();
        OutboxConsumeTask task = new OutboxConsumeTask();
        setField(task, "outboxMapper", recordingMapper(names, args));

        task.consume();

        int selected = names.indexOf("selectConsumable");
        int failed = names.indexOf("markFailed");
        assertTrue(selected >= 0, "消费者未调用 selectConsumable，用例判据需复核");
        assertTrue(failed >= 0, "消费失败后没有回写 markFailed，死信永远不会出现");
        int cap = (Integer) args.get(selected).get(0);
        assertTrue(args.get(failed).contains(cap),
                "markFailed 没有带上与取数同源的 maxRetry，两处上限会各自漂移: " + args.get(failed));
    }

    private static OutboxMapper recordingMapper(List<String> names, List<List<Object>> args)
    {
        return (OutboxMapper) Proxy.newProxyInstance(OutboxMapper.class.getClassLoader(),
                new Class<?>[] { OutboxMapper.class }, (proxy, method, methodArgs) ->
                {
                    names.add(method.getName());
                    args.add(new ArrayList<>(Arrays.asList(methodArgs == null ? new Object[0] : methodArgs)));
                    return switch (method.getName())
                    {
                        case "selectConsumable" -> List.of(unknownEvent());
                        case "claim" -> 1;
                        default -> switch (method.getReturnType().getName())
                        {
                            case "int" -> 0;
                            case "long" -> 0L;
                            default -> null;
                        };
                    };
                });
    }

    /** 未落地的 eventType 让 sync 直接抛错，走最小失败路径，不牵入库存协作者。 */
    private static OutboxEvent unknownEvent()
    {
        OutboxEvent event = new OutboxEvent();
        event.setId(41L);
        event.setEventKey("QMS:UNKNOWN:41");
        event.setEventType("UNKNOWN_KIND");
        event.setRetryCount(4);
        return event;
    }

    private static List<String> paramNames(String methodName)
    {
        for (Method m : OutboxMapper.class.getMethods())
        {
            if (!m.getName().equals(methodName))
            {
                continue;
            }
            List<String> names = new ArrayList<>();
            for (Annotation[] annotations : m.getParameterAnnotations())
            {
                for (Annotation annotation : annotations)
                {
                    if (annotation instanceof Param param)
                    {
                        names.add(param.value());
                    }
                }
            }
            return names;
        }
        throw new AssertionError("OutboxMapper 没有方法 " + methodName);
    }

    private static String sqlOf(String methodName)
    {
        for (Method m : OutboxMapper.class.getMethods())
        {
            if (!m.getName().equals(methodName))
            {
                continue;
            }
            Update update = m.getAnnotation(Update.class);
            Select select = m.getAnnotation(Select.class);
            assertTrue(update != null || select != null, methodName + " 既无 @Update 也无 @Select");
            return String.join(" ", update != null ? update.value() : select.value()).replaceAll("\\s+", " ");
        }
        throw new AssertionError("OutboxMapper 没有方法 " + methodName);
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
