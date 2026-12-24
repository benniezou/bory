package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.common.exception.ServiceException;
import com.bory.dataproc.domain.dto.FieldRuleDTO;
import com.bory.dataproc.service.IDispatchFunctionService;

/**
 * P4-018 抽样发现：字段处理函数库加载失败时旧实现返回空映射，
 * 规则里引用 FUNCTION 的行会按原值原样写入且整轮报成功（静默吞业务失败）。
 * 修正口径：加载失败与函数缺失都必须显式失败，不能以原值透传收场。
 */
class DispatchInfoFunctionMapFailClosedTest
{
    @Test
    @DisplayName("函数库加载失败 → 抛 ServiceException，不再返回空映射静默降级")
    void loadFunctionMapFailsClosed() throws Exception
    {
        DispatchInfoServiceImpl svc = new DispatchInfoServiceImpl();
        IDispatchFunctionService fnService = mock(IDispatchFunctionService.class);
        when(fnService.selectEnabledFunctionList()).thenThrow(new RuntimeException("db down"));
        setField(svc, "diFieldFunctionService", fnService);

        Method m = DispatchInfoServiceImpl.class.getDeclaredMethod("loadFunctionMap");
        m.setAccessible(true);
        InvocationTargetException ite = assertThrows(InvocationTargetException.class, () -> m.invoke(svc));
        assertInstanceOf(ServiceException.class, ite.getCause());
        assertTrue(ite.getCause().getMessage().contains("加载字段处理函数库失败"),
                "实际消息: " + ite.getCause().getMessage());
    }

    @Test
    @DisplayName("规则引用的函数已停用/不在函数库 → 抛 ServiceException，不再原值透传")
    void applyFunctionFailsClosedWhenFunctionMissing() throws Exception
    {
        DispatchInfoServiceImpl svc = new DispatchInfoServiceImpl();

        FieldRuleDTO rule = new FieldRuleDTO();
        rule.setSourceField("src_qty");
        rule.setTargetField("qty");
        rule.setOperationType("FUNCTION");
        rule.setFunctionId(99L);

        Class<?> ctxClass = Class.forName("com.bory.dataproc.service.impl.DispatchInfoServiceImpl$TransformCtx");
        var ctor = ctxClass.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object ctx = ctor.newInstance();
        Field fm = ctxClass.getDeclaredField("functionMap");
        fm.setAccessible(true);
        fm.set(ctx, Collections.emptyMap());

        Method m = DispatchInfoServiceImpl.class.getDeclaredMethod("applyFunction",
                Object.class, FieldRuleDTO.class, Map.class, ctxClass);
        m.setAccessible(true);
        InvocationTargetException ite = assertThrows(InvocationTargetException.class,
                () -> m.invoke(svc, 123, rule, Collections.emptyMap(), ctx));
        assertInstanceOf(ServiceException.class, ite.getCause());
        assertTrue(ite.getCause().getMessage().contains("99"),
                "实际消息: " + ite.getCause().getMessage());
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
