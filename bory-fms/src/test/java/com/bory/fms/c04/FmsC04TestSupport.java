package com.bory.fms.c04;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.read.ListAppender;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.mockito.Answers;
import org.mockito.Mockito;
import org.mockito.invocation.InvocationOnMock;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * C-04 异常吞噬守卫测试的反射工装（EAM-00-B B5：自 gad GadC04TestSupport 复制，
 * 供 fms 侧资产用例使用；两侧各自演进，避免跨模块 test 依赖形成环）。
 */
final class FmsC04TestSupport {

    @FunctionalInterface
    interface Stub {
        Object apply(InvocationOnMock invocation) throws Throwable;
    }

    private FmsC04TestSupport() {
    }

    static void initTableInfo(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("c04-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }

    static Object defaultValue(InvocationOnMock invocation) throws Throwable {
        return Answers.RETURNS_DEFAULTS.answer(invocation);
    }

    static Object newWithMockDeps(Class<?> type) throws Exception {
        Constructor<?> ctor = Arrays.stream(type.getDeclaredConstructors())
                .max(Comparator.comparingInt(Constructor::getParameterCount))
                .orElseThrow(() -> new IllegalStateException("no constructor for " + type.getName()));
        ctor.setAccessible(true);
        Class<?>[] paramTypes = ctor.getParameterTypes();
        Object[] args = new Object[paramTypes.length];
        for (int i = 0; i < paramTypes.length; i++) {
            args[i] = defaultMock(paramTypes[i]);
        }
        return ctor.newInstance(args);
    }

    private static Object defaultMock(Class<?> type) {
        if (!type.isPrimitive()) {
            return Mockito.mock(type);
        }
        if (type == boolean.class) {
            return Boolean.FALSE;
        }
        if (type == short.class) {
            return (short) 0;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == float.class) {
            return 0F;
        }
        if (type == double.class) {
            return 0D;
        }
        if (type == char.class) {
            return '\0';
        }
        return null;
    }

    static Object mockWith(Class<?> type, Stub stub) {
        return Mockito.mock(type, Mockito.withSettings().defaultAnswer(invocation -> stub.apply(invocation)));
    }

    static Object installMock(Object target, String fieldName, Stub stub) throws Exception {
        Field field = findField(target.getClass(), fieldName);
        field.setAccessible(true);
        Object mock = mockWith(field.getType(), stub);
        field.set(target, mock);
        return mock;
    }

    static void installDefaultMock(Object target, String fieldName) throws Exception {
        installMock(target, fieldName, FmsC04TestSupport::defaultValue);
    }

    static Object newDomain(String className) throws Exception {
        Class<?> type = Class.forName(className);
        Constructor<?> ctor = type.getDeclaredConstructor();
        ctor.setAccessible(true);
        return ctor.newInstance();
    }

    static void setProperty(Object target, String name, Object value) throws Exception {
        Field field = findField(target.getClass(), name);
        field.setAccessible(true);
        field.set(target, value);
    }

    static Object getProperty(Object target, String name) throws Exception {
        Field field = findField(target.getClass(), name);
        field.setAccessible(true);
        return field.get(target);
    }

    static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        Class<?> current = type;
        while (current != null) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        throw new NoSuchFieldException(type.getName() + "." + name);
    }

    static Object invoke(Object target, String methodName, Object... args) throws Exception {
        boolean staticCall = target instanceof Class;
        Class<?> type = staticCall ? (Class<?>) target : target.getClass();
        Method method = findMethod(type, methodName, args, staticCall);
        method.setAccessible(true);
        try {
            return method.invoke(staticCall ? null : target, args);
        } catch (InvocationTargetException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            if (cause instanceof Error) {
                throw (Error) cause;
            }
            throw new RuntimeException(cause);
        }
    }

    private static Method findMethod(Class<?> type, String name, Object[] args, boolean staticCall)
            throws NoSuchMethodException {
        Class<?> current = type;
        List<Method> candidates = new ArrayList<>();
        while (current != null) {
            for (Method method : current.getDeclaredMethods()) {
                if (!method.getName().equals(name)) {
                    continue;
                }
                if (Modifier.isStatic(method.getModifiers()) != staticCall) {
                    continue;
                }
                if (method.getParameterCount() != args.length) {
                    continue;
                }
                if (compatible(method.getParameterTypes(), args)) {
                    candidates.add(method);
                }
            }
            current = current.getSuperclass();
        }
        if (candidates.isEmpty()) {
            throw new NoSuchMethodException(type.getName() + "." + name + "/" + args.length);
        }
        return candidates.get(0);
    }

    private static boolean compatible(Class<?>[] paramTypes, Object[] args) {
        for (int i = 0; i < paramTypes.length; i++) {
            Class<?> pt = paramTypes[i];
            Object arg = args[i];
            if (arg == null) {
                if (pt.isPrimitive()) {
                    return false;
                }
                continue;
            }
            if (pt.isInstance(arg)) {
                continue;
            }
            if (!pt.isPrimitive() || !wrapperOf(pt).isInstance(arg)) {
                return false;
            }
        }
        return true;
    }

    private static Class<?> wrapperOf(Class<?> primitive) {
        if (primitive == boolean.class) {
            return Boolean.class;
        }
        if (primitive == byte.class) {
            return Byte.class;
        }
        if (primitive == short.class) {
            return Short.class;
        }
        if (primitive == int.class) {
            return Integer.class;
        }
        if (primitive == long.class) {
            return Long.class;
        }
        if (primitive == float.class) {
            return Float.class;
        }
        if (primitive == double.class) {
            return Double.class;
        }
        if (primitive == char.class) {
            return Character.class;
        }
        return Void.class;
    }

    static LogCapture capture(Class<?> type) {
        Logger logger = (Logger) LoggerFactory.getLogger(type);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        return new LogCapture(logger, appender);
    }

    static void assertWarn(LogCapture logs, String fragment, Class<? extends Throwable> causeType,
                           String... extraFragments) throws Exception {
        for (ILoggingEvent event : logs.events) {
            if (event.getLevel() != Level.WARN) {
                continue;
            }
            String message = event.getFormattedMessage();
            if (message == null || !message.contains(fragment)) {
                continue;
            }
            boolean allExtras = true;
            for (String extra : extraFragments) {
                if (!message.contains(extra)) {
                    allExtras = false;
                    break;
                }
            }
            if (!allExtras) {
                continue;
            }
            IThrowableProxy proxy = event.getThrowableProxy();
            if (proxy == null) {
                continue;
            }
            Class<?> actual = Class.forName(proxy.getClassName(),
                    false, FmsC04TestSupport.class.getClassLoader());
            if (causeType.isAssignableFrom(actual)) {
                return;
            }
            throw new AssertionError("日志异常类型不符，期望=" + causeType.getName()
                    + "，实际=" + actual.getName() + "，消息=" + message);
        }
        StringBuilder seen = new StringBuilder();
        for (ILoggingEvent event : logs.events) {
            seen.append(" [").append(event.getLevel()).append("] ")
                    .append(event.getFormattedMessage());
            if (event.getThrowableProxy() != null) {
                seen.append(" cause=").append(event.getThrowableProxy().getClassName());
            }
        }
        throw new AssertionError("未找到期望日志: fragment=" + fragment
                + " cause=" + causeType.getName() + " extra=" + Arrays.toString(extraFragments)
                + "，实际日志=" + seen);
    }

    static final class LogCapture implements AutoCloseable {

        private final Logger logger;
        private final ListAppender<ILoggingEvent> appender;
        private final List<ILoggingEvent> events;

        private LogCapture(Logger logger, ListAppender<ILoggingEvent> appender) {
            this.logger = logger;
            this.appender = appender;
            this.events = appender.list;
        }

        @Override
        public void close() {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
