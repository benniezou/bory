package com.bory.arch;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.apache.ibatis.annotations.Update;
import org.junit.jupiter.api.Test;

/**
 * 发件箱状态写入口径门禁（N-182 剩余项）。
 *
 * <p>{@code qm_integration_outbox.publish_status} 是一台多实例抢租约的状态机：领取（claim）用条件
 * UPDATE 定租约，回写必须再认一次租约归属。少一个 WHERE 状态前提，超时被别的实例回收的行就会被
 * 旧持有者改写——事件状态与库存实况分叉，积压与死信指标跟着失真。</p>
 *
 * <p>判据：任何改写 {@code publish_status} 的注解 UPDATE 语句，WHERE 必须同时约束行（{@code id}）
 * 与状态（{@code publish_status}）。新增写入口若不带前提，本用例直接红。</p>
 *
 * <p>范围声明：只覆盖两个 Mapper 的注解 SQL。MyBatis-Plus {@code BaseMapper.updateById} 绕得开本门禁，
 * 收口「谁能动这张表」属 N-184，不在本用例里伪造覆盖。</p>
 */
class OutboxStateWriteGuardTest
{
    private static final List<Class<?>> OUTBOX_MAPPERS = List.of(
            com.bory.inventory.mapper.OutboxMapper.class,
            com.bory.qms.outbox.mapper.IntegrationOutboxMapper.class);

    private static final Pattern WRITES_STATUS = Pattern.compile("(?is)\\bpublish_status\\s*=");

    private static final Pattern WHERE_STATUS = Pattern.compile("(?is)\\bpublish_status\\s*(=|\\bin\\b)");

    private static final Pattern WHERE_ROW = Pattern.compile("(?is)\\bid\\s*=");

    @Test
    void everyStatusWriteCarriesRowAndStatePrecondition()
    {
        List<String> statements = new ArrayList<>();
        for (Class<?> mapper : OUTBOX_MAPPERS)
        {
            for (Method method : mapper.getMethods())
            {
                Update update = method.getAnnotation(Update.class);
                if (update == null)
                {
                    continue;
                }
                String sql = String.join(" ", update.value()).replaceAll("\\s+", " ");
                if (!WRITES_STATUS.matcher(sql).find())
                {
                    continue;
                }
                statements.add(mapper.getSimpleName() + "#" + method.getName());
                assertFalse(violates(sql), mapper.getSimpleName() + "#" + method.getName()
                        + " 改写 publish_status 却没有租约/终态前提，过期持有者会覆盖新主人的行: " + sql);
            }
        }
        assertTrue(statements.size() >= 4,
                "受守卫的状态写入口少于 4 处，Mapper 被改写过？实测 " + statements);
    }

    /** 自检：判据必须能区分「带前提」与「不带前提」，否则上面那条断言恒绿。 */
    @Test
    void guardRejectsUnprotectedStatement()
    {
        assertTrue(violates("UPDATE t SET publish_status = 'SUCCESS' WHERE id = 1"),
                "缺状态前提的语句被放行，门禁是摆设");
        assertTrue(violates("UPDATE t SET publish_status = 'SUCCESS' WHERE publish_status = 'PROCESSING'"),
                "缺行约束的语句被放行，一次回写可以波及整表");
        assertFalse(violates("UPDATE t SET publish_status = 'SUCCESS' WHERE id = 1 AND publish_status = 'PROCESSING'"));
        assertFalse(violates("UPDATE t SET last_error = 'x' WHERE id = 1"),
                "不碰状态机的语句不该被拦");
    }

    /** SET 段改写了 publish_status 时，WHERE 段必须同时出现行约束与状态约束。 */
    private static boolean violates(String sql)
    {
        int setAt = sql.toLowerCase().indexOf(" set ");
        int whereAt = sql.toLowerCase().indexOf(" where ");
        if (setAt < 0 || whereAt < 0)
        {
            return WRITES_STATUS.matcher(sql).find();
        }
        String setPart = sql.substring(setAt, whereAt);
        if (!WRITES_STATUS.matcher(setPart).find())
        {
            return false;
        }
        String wherePart = sql.substring(whereAt);
        return !(WHERE_ROW.matcher(wherePart).find() && WHERE_STATUS.matcher(wherePart).find());
    }
}
