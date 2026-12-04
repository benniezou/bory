package com.bory.mold.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.mold.domain.MoldTypeConfig;
import com.bory.mold.domain.vo.MoldTypeOptionVO;
import com.bory.mold.mapper.MoldTypeConfigMapper;
import com.bory.mold.service.impl.MoldTypeConfigServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 模具类型配置单测：type-options 的逗号串拆分、阈值递增校验、寿命方式白名单。
 * <p>
 * Mapper 用动态代理替身（selectList/selectById/updateById 直接返回），服务实例反射注入，
 * 因此不依赖数据库；enabled=1 的过滤由 SQL 承担，这里只验证 Java 侧的拆分与校验。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
class MoldTypeConfigServiceTest
{
    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), MoldTypeConfig.class);
    }

    @Test
    @DisplayName("type-options：5 类全部返回，allowedLifeMethods 由逗号串拆为数组")
    void typeOptionsSplitsAllowedMethods()
    {
        MoldTypeConfigServiceImpl service = service(seededConfigs(), null);

        List<MoldTypeOptionVO> options = service.selectTypeOptions();

        assertEquals(5, options.size());
        assertEquals("INJECTION", options.get(0).getTypeCode());
        assertEquals("注塑模具", options.get(0).getTypeName());
        assertEquals("COUNTER", options.get(0).getDefaultLifeMethod());
        assertEquals(List.of("COUNTER", "OUTPUT_QTY"), options.get(0).getAllowedLifeMethods());
        assertEquals(0, new BigDecimal("70.00").compareTo(options.get(0).getWarningRate()));
        assertEquals(0, new BigDecimal("95.00").compareTo(options.get(0).getCriticalRate()));
    }

    @Test
    @DisplayName("type-options：空白 allowed_life_methods 返回空数组而不是 null")
    void typeOptionsToleratesBlankAllowedMethods()
    {
        MoldTypeConfig config = config(9L, "FIXTURE", "工装夹具", "COUNTER", " ", 1, 9);

        List<MoldTypeOptionVO> options = service(List.of(config), null).selectTypeOptions();

        assertEquals(1, options.size());
        assertTrue(options.get(0).getAllowedLifeMethods().isEmpty());
    }

    @Test
    @DisplayName("修改阈值：合法输入只更新白名单字段，类型编码与名称不被覆盖")
    void updateKeepsFixedTypeIdentity()
    {
        MoldTypeConfig existing = config(1L, "INJECTION", "注塑模具", "COUNTER", "COUNTER,OUTPUT_QTY", 1, 1);
        List<MoldTypeConfig> updates = new ArrayList<>();
        MoldTypeConfigServiceImpl service = service(List.of(existing), updates);

        MoldTypeConfig request = new MoldTypeConfig();
        request.setId(1L);
        request.setTypeCode("HACKED");
        request.setTypeName("被改的名字");
        request.setLifeMethod("OUTPUT_QTY");
        request.setWarningRate(new BigDecimal("60"));
        request.setAlarmRate(new BigDecimal("80"));
        request.setCriticalRate(new BigDecimal("90"));
        request.setEnabled(0);
        request.setSortNo(2);
        request.setRemark("");
        service.updateTypeConfig(request, "tester");

        assertEquals(1, updates.size());
        MoldTypeConfig written = updates.get(0);
        assertEquals(1L, written.getId().longValue());
        assertEquals("OUTPUT_QTY", written.getLifeMethod());
        assertEquals(0, new BigDecimal("60").compareTo(written.getWarningRate()));
        assertEquals(0, new BigDecimal("90").compareTo(written.getCriticalRate()));
        assertEquals(0, written.getEnabled().intValue());
        assertEquals(2, written.getSortNo().intValue());
        assertEquals("", written.getRemark());
        assertEquals("tester", written.getUpdateBy());
        // 请求体的 typeCode/typeName 不进入更新实体，类型身份由种子固定
        assertNull(written.getTypeCode());
        assertNull(written.getTypeName());
    }

    @Test
    @DisplayName("修改阈值：非递增（提醒 >= 预警）被拒绝")
    void updateRejectsNonIncreasingRates()
    {
        MoldTypeConfig existing = config(1L, "INJECTION", "注塑模具", "COUNTER", "COUNTER,OUTPUT_QTY", 1, 1);
        MoldTypeConfigServiceImpl service = service(List.of(existing), new ArrayList<>());

        MoldTypeConfig request = new MoldTypeConfig();
        request.setId(1L);
        request.setWarningRate(new BigDecimal("85"));
        request.setAlarmRate(new BigDecimal("85"));
        request.setCriticalRate(new BigDecimal("95"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.updateTypeConfig(request, "tester"));
        assertTrue(ex.getMessage().contains("提醒 < 预警 < 高风险"));
    }

    @Test
    @DisplayName("修改阈值：高风险比例超过 100% 被拒绝")
    void updateRejectsRateAboveHundred()
    {
        MoldTypeConfig existing = config(1L, "INJECTION", "注塑模具", "COUNTER", "COUNTER,OUTPUT_QTY", 1, 1);
        MoldTypeConfigServiceImpl service = service(List.of(existing), new ArrayList<>());

        MoldTypeConfig request = new MoldTypeConfig();
        request.setId(1L);
        request.setWarningRate(new BigDecimal("70"));
        request.setAlarmRate(new BigDecimal("85"));
        request.setCriticalRate(new BigDecimal("120"));

        assertThrows(ServiceException.class, () -> service.updateTypeConfig(request, "tester"));
    }

    @Test
    @DisplayName("修改阈值：默认寿命方式不在允许列表时被拒绝")
    void updateRejectsLifeMethodOutsideAllowed()
    {
        MoldTypeConfig existing = config(1L, "FIXTURE", "工装夹具", "COUNTER", "COUNTER", 1, 5);
        MoldTypeConfigServiceImpl service = service(List.of(existing), new ArrayList<>());

        MoldTypeConfig request = new MoldTypeConfig();
        request.setId(1L);
        request.setLifeMethod("OUTPUT_QTY");
        request.setWarningRate(new BigDecimal("70"));
        request.setAlarmRate(new BigDecimal("85"));
        request.setCriticalRate(new BigDecimal("95"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.updateTypeConfig(request, "tester"));
        assertTrue(ex.getMessage().contains("必须在允许范围内"));
    }

    @Test
    @DisplayName("修改阈值：配置不存在时报业务异常")
    void updateRejectsMissingConfig()
    {
        MoldTypeConfigServiceImpl service = service(List.of(), new ArrayList<>());

        MoldTypeConfig request = new MoldTypeConfig();
        request.setId(999L);

        assertThrows(ServiceException.class, () -> service.updateTypeConfig(request, "tester"));
    }

    /**
     * 与迁移脚本二段种子一致的 5 行，阈值 70/85/95。
     */
    private static List<MoldTypeConfig> seededConfigs()
    {
        return List.of(
                config(2126460000000001001L, "INJECTION", "注塑模具", "COUNTER", "COUNTER,OUTPUT_QTY", 1, 1),
                config(2126460000000001002L, "STAMPING", "冲压模具", "COUNTER", "COUNTER,OUTPUT_QTY", 1, 2),
                config(2126460000000001003L, "DIE_CASTING", "压铸模具", "COUNTER", "COUNTER,OUTPUT_QTY", 1, 3),
                config(2126460000000001004L, "OTHER_MOLD", "其他模具", "COUNTER", "COUNTER,OUTPUT_QTY", 1, 4),
                config(2126460000000001005L, "FIXTURE", "工装夹具", "COUNTER", "COUNTER,OUTPUT_QTY", 1, 5));
    }

    private static MoldTypeConfig config(long id, String typeCode, String typeName, String lifeMethod,
            String allowedLifeMethods, int enabled, int sortNo)
    {
        MoldTypeConfig config = new MoldTypeConfig();
        config.setId(id);
        config.setTypeCode(typeCode);
        config.setTypeName(typeName);
        config.setLifeMethod(lifeMethod);
        config.setAllowedLifeMethods(allowedLifeMethods);
        config.setLifeUnit("次");
        config.setWarningRate(new BigDecimal("70.00"));
        config.setAlarmRate(new BigDecimal("85.00"));
        config.setCriticalRate(new BigDecimal("95.00"));
        config.setEnabled(enabled);
        config.setSortNo(sortNo);
        return config;
    }

    private static MoldTypeConfigServiceImpl service(List<MoldTypeConfig> configs, List<MoldTypeConfig> updates)
    {
        MoldTypeConfigServiceImpl service = new MoldTypeConfigServiceImpl();
        inject(service, "moldTypeConfigMapper", proxy(MoldTypeConfigMapper.class, (methodName, args) -> {
            switch (methodName)
            {
                case "selectList":
                    return configs;
                case "selectById":
                    return configs.stream()
                            .filter(item -> item.getId().equals(args[0]))
                            .findFirst()
                            .orElse(null);
                case "updateById":
                    if (updates == null)
                    {
                        throw new UnsupportedOperationException("本用例不应写入");
                    }
                    updates.add((MoldTypeConfig) args[0]);
                    return 1;
                default:
                    throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
            }
        }));
        return service;
    }

    private static void inject(Object target, String fieldName, Object value)
    {
        try
        {
            Field field = MoldTypeConfigServiceImpl.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException("注入替身失败: " + fieldName, e);
        }
    }

    @FunctionalInterface
    private interface FakeHandler
    {
        Object invoke(String methodName, Object[] args) throws Exception;
    }

    private static <T> T proxy(Class<T> type, FakeHandler handler)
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
}
