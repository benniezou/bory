package com.bory.mold.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.mold.domain.Mold;
import com.bory.mold.domain.MoldProduct;
import com.bory.mold.domain.dto.MoldAvailableQuery;
import com.bory.mold.mapper.MoldMapper;
import com.bory.mold.mapper.MoldProductMapper;
import com.bory.mold.service.impl.MoldServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 可用模具查询单测（design §7.1 / §5.1 第 4 步同一口径）：
 * 停用/非 AVAILABLE/USING 由 SQL 条件兜住；本层锁定适用产品过滤的 Java 分支
 * （未配置放行、命中且在有效期保留、过期或 BOM 不符剔除）。
 * <p>
 * Mapper 用动态代理替身，服务实例反射注入，不依赖数据库与 Spring 容器。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
class MoldAvailableServiceTest
{
    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        TableInfoHelper.initTableInfo(assistant, Mold.class);
        TableInfoHelper.initTableInfo(assistant, MoldProduct.class);
    }

    @Test
    @DisplayName("无物料/BOM 过滤：直接返回候选，且 SQL 带停用/状态/USING 条件")
    void noProductFilterSkipsProductQuery()
    {
        Fixture fx = new Fixture();
        fx.candidates.add(mold(5001L, "M-001"));
        fx.candidates.add(mold(5002L, "M-002"));
        MoldAvailableQuery query = new MoldAvailableQuery();
        query.setTypeCode("INJECTION");

        List<Mold> result = fx.service().selectAvailableMolds(query);

        assertEquals(List.of(5001L, 5002L), result.stream().map(Mold::getId).toList());
        assertFalse(fx.productQueried);
        String sql = fx.moldWrapper.getSqlSegment();
        assertTrue(sql.contains("NOT EXISTS (SELECT 1 FROM mold_usage"));
        assertTrue(sql.contains("USING"));
        assertTrue(fx.moldWrapper.getParamNameValuePairs().containsValue(1));
        assertTrue(fx.moldWrapper.getParamNameValuePairs().containsValue("AVAILABLE"));
        assertTrue(fx.moldWrapper.getParamNameValuePairs().containsValue("INJECTION"));
    }

    @Test
    @DisplayName("物料过滤：命中且在有效期保留，过期剔除，未配置适用产品放行")
    void filtersByMaterialAndValidity()
    {
        Fixture fx = new Fixture();
        fx.candidates.add(mold(5001L, "M-001"));
        fx.candidates.add(mold(5002L, "M-002"));
        fx.candidates.add(mold(5003L, "M-003"));
        fx.candidates.add(mold(5004L, "M-004"));
        // 5001：命中且有效；5002：命中但已过期；5003：未配置；5004：其他物料
        fx.configs.add(config(5001L, 2001L, 3001L, LocalDate.now().minusDays(1), LocalDate.now().plusDays(1)));
        fx.configs.add(config(5002L, 2001L, 3001L, LocalDate.now().minusDays(30), LocalDate.now().minusDays(1)));
        fx.configs.add(config(5004L, 2002L, 3002L, null, null));
        MoldAvailableQuery query = new MoldAvailableQuery();
        query.setMaterialId(2001L);
        query.setBomId(3001L);

        List<Mold> result = fx.service().selectAvailableMolds(query);

        assertEquals(List.of(5001L, 5003L), result.stream().map(Mold::getId).toList());
        assertTrue(fx.productQueried);
    }

    @Test
    @DisplayName("物料+BOM 过滤：BOM 不一致剔除")
    void filtersByBomWhenProvided()
    {
        Fixture fx = new Fixture();
        fx.candidates.add(mold(5001L, "M-001"));
        fx.configs.add(config(5001L, 2001L, 3002L, null, null));
        MoldAvailableQuery query = new MoldAvailableQuery();
        query.setMaterialId(2001L);
        query.setBomId(3001L);

        List<Mold> result = fx.service().selectAvailableMolds(query);

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("只给物料：BOM 维度不参与比较，空 BOM 配置命中")
    void materialOnlyIgnoresBom()
    {
        Fixture fx = new Fixture();
        fx.candidates.add(mold(5001L, "M-001"));
        fx.configs.add(config(5001L, 2001L, null, null, null));
        MoldAvailableQuery query = new MoldAvailableQuery();
        query.setMaterialId(2001L);

        List<Mold> result = fx.service().selectAvailableMolds(query);

        assertEquals(List.of(5001L), result.stream().map(Mold::getId).toList());
    }

    @Test
    @DisplayName("候选为空：不再查适用产品")
    void emptyCandidatesSkipsProductQuery()
    {
        Fixture fx = new Fixture();
        MoldAvailableQuery query = new MoldAvailableQuery();
        query.setMaterialId(2001L);

        List<Mold> result = fx.service().selectAvailableMolds(query);

        assertTrue(result.isEmpty());
        assertFalse(fx.productQueried);
    }

    // ---------- 夹具 ----------

    private static Mold mold(Long id, String code)
    {
        Mold mold = new Mold();
        mold.setId(id);
        mold.setMoldCode(code);
        mold.setMoldName(code + " 模具");
        mold.setTypeCode("INJECTION");
        mold.setStatus("AVAILABLE");
        mold.setEnabled(1);
        return mold;
    }

    private static MoldProduct config(Long moldId, Long materialId, Long bomId,
            LocalDate effective, LocalDate expiry)
    {
        MoldProduct config = new MoldProduct();
        config.setMoldId(moldId);
        config.setMaterialId(materialId);
        config.setBomId(bomId);
        config.setEnabled(1);
        config.setEffectiveDate(effective);
        config.setExpiryDate(expiry);
        return config;
    }

    /** 用例内可变状态：Mapper 替身返回这里的数据，并记录收到的 wrapper */
    private static class Fixture
    {
        private final List<Mold> candidates = new ArrayList<>();
        private final List<MoldProduct> configs = new ArrayList<>();
        private AbstractWrapper<?, ?, ?> moldWrapper;
        private boolean productQueried;

        private MoldServiceImpl service()
        {
            MoldServiceImpl service = new MoldServiceImpl();
            inject(service, "moldMapper", proxy(MoldMapper.class, (name, args) -> {
                if ("selectList".equals(name))
                {
                    moldWrapper = (AbstractWrapper<?, ?, ?>) args[0];
                    return candidates;
                }
                throw new UnsupportedOperationException("未预期的 Mapper 调用: " + name);
            }));
            inject(service, "moldProductMapper", proxy(MoldProductMapper.class, (name, args) -> {
                if ("selectList".equals(name))
                {
                    productQueried = true;
                    return configs;
                }
                throw new UnsupportedOperationException("未预期的 Mapper 调用: " + name);
            }));
            return service;
        }
    }

    private static void inject(Object target, String fieldName, Object value)
    {
        try
        {
            Field field = MoldServiceImpl.class.getDeclaredField(fieldName);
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
            return handler.invoke(method.getName(), args == null ? new Object[0] : args);
        };
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, invocationHandler));
    }
}
