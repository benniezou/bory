package com.bory.outsource.support;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;

/**
 * 委外模块单测支撑：Mapper 动态代理与私有字段注入。
 *
 * @author bory
 * @date 2026-12-02
 */
public final class OutsourceTestSupport
{
    private OutsourceTestSupport() { }

    /**
     * 用 InvocationHandler 代理 Mapper 接口，绕过 Spring/MyBatis。
     */
    public static <T> T proxy(Class<T> type, InvocationHandler handler)
    {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, handler));
    }

    /**
     * 反射注入字段，模拟 @Autowired。
     */
    public static void inject(Object target, String field, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }
}
