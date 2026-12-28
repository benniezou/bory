package com.bory.inventory.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.regex.Pattern;

import com.bory.inventory.domain.OutboxEvent;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.OutboxMapper;
import com.bory.inventory.service.IInventoryPostingService;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * ERP-01：{@code OutboxMapper.claim} 的领取 SQL 必须与 {@code selectConsumable} 同样带重试上限。
 *
 * <p>原实现只在取数 SQL 过滤 {@code retry_count < maxRetry}，领取 SQL 只认状态与租约，
 * PROCESSING 租约过期回收路径因此可以把已耗尽重试的事件重新领走。判据分两层：
 * 一是注解 SQL 自身带 {@code retry_count < #{maxRetry}} 且不破坏既有状态/租约前提；
 * 二是消费者调用 {@code claim} 时传入的上限与 {@code selectConsumable} 同源（均取任务
 * 的 {@code MAX_RETRY}），避免两处上限各自漂移。</p>
 */
@ExtendWith(MockitoExtension.class)
class OutboxClaimRetryCapTest
{
    @Mock
    private OutboxMapper outboxMapper;
    @Mock
    private InventoryBalanceMapper balanceMapper;
    @Mock
    private IInventoryPostingService postingService;

    @InjectMocks
    private OutboxConsumeTask task;

    @Test
    void claimTakesMaxRetryAsThirdParam()
    {
        List<String> params = paramNames("claim");

        assertEquals(List.of("id", "staleBefore", "maxRetry"), params,
                "claim 参数应为 id/staleBefore/maxRetry，缺少 maxRetry 时租约回收路径不受重试上限约束: " + params);
    }

    @Test
    void claimSqlGuardsRetryCapAlongsideStatusAndLease()
    {
        String sql = sqlOf("claim");

        assertTrue(Pattern.compile("(?is)\\bwhere\\s+id\\s*=\\s*#\\{id\\}.*?\\bretry_count\\s*<\\s*#\\{maxRetry\\}")
                .matcher(sql).find(),
                "claim 的 WHERE 缺 retry_count < #{maxRetry}，租约过期回收可把耗尽重试的事件重新领走: " + sql);
        assertTrue(Pattern.compile("(?is)publish_status\\s+in\\s*\\(\\s*'pending'\\s*,\\s*'failed'\\s*\\)")
                .matcher(sql).find(),
                "claim 丢失 PENDING/FAILED 状态前提，判据需同步复核: " + sql);
        assertTrue(Pattern.compile("(?is)publish_status\\s*=\\s*'processing'\\s+and\\s+updated_at\\s*<\\s*#\\{staleBefore\\}")
                .matcher(sql).find(),
                "claim 丢失 PROCESSING 租约超时前提，过期租约将无法回收: " + sql);
    }

    /**
     * 行为接线：消费者一次消费同时调用 selectConsumable 与 claim，两处传入的重试上限必须同为
     * 任务上的 MAX_RETRY（反射取值，不写死数字）。claim 返回 0 走跳过分支，不牵入其他协作者。
     */
    @Test
    void claimCarriesSameRetryCapAsSelection() throws Exception
    {
        int expectedMaxRetry = readMaxRetry();
        OutboxEvent event = new OutboxEvent();
        event.setId(99L);
        event.setEventType("QUALITY_HOLD");
        event.setPublishStatus("PENDING");
        event.setRetryCount(0);
        when(outboxMapper.selectConsumable(anyInt(), any(Date.class), anyInt())).thenReturn(List.of(event));
        when(outboxMapper.claim(eq(99L), any(Date.class), anyInt())).thenReturn(0);

        task.consume();

        verify(outboxMapper).selectConsumable(eq(expectedMaxRetry), any(Date.class), anyInt());
        verify(outboxMapper).claim(eq(99L), any(Date.class), eq(expectedMaxRetry));
    }

    private static int readMaxRetry() throws Exception
    {
        Field field = OutboxConsumeTask.class.getDeclaredField("MAX_RETRY");
        field.setAccessible(true);
        int value = field.getInt(null);
        assertTrue(value > 0, "MAX_RETRY 非法：" + value);
        return value;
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
            assertTrue(update != null, methodName + " 缺 @Update 注解");
            return String.join(" ", update.value()).replaceAll("\\s+", " ").trim();
        }
        throw new AssertionError("OutboxMapper 没有方法 " + methodName);
    }
}
