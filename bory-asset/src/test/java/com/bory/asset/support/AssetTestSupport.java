package com.bory.asset.support;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;

/** 动态代理 Mapper 替身 + 反射注入（不引入 Mockito，与 QC 单测同风格）。 */
public final class AssetTestSupport
{
    @FunctionalInterface
    public interface FakeHandler
    {
        Object invoke(String methodName, Object[] args) throws Exception;
    }

    private AssetTestSupport()
    {
    }

    public static <T> T proxy(Class<T> type, FakeHandler handler)
    {
        InvocationHandler invocationHandler = (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class)
            {
                switch (method.getName())
                {
                    case "toString":
                        return type.getSimpleName() + "替身";
                    case "hashCode":
                        return System.identityHashCode(proxy);
                    case "equals":
                        return proxy == args[0];
                    default:
                        throw new UnsupportedOperationException(method.getName());
                }
            }
            return handler.invoke(method.getName(), args);
        };
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, invocationHandler));
    }

    public static <T> T unused(Class<T> type)
    {
        return proxy(type, (methodName, args) -> {
            throw new UnsupportedOperationException("未预期调用: " + type.getSimpleName() + "." + methodName);
        });
    }

    public static void inject(Object target, Class<?> declaringType, String fieldName, Object value)
    {
        try
        {
            Field field = declaringType.getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException("注入替身失败: " + fieldName, e);
        }
    }
}
