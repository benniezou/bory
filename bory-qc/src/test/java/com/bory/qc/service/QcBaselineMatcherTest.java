package com.bory.qc.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.material.domain.Material;
import com.bory.material.mapper.MaterialMapper;
import com.bory.qc.domain.QcBaseline;
import com.bory.qc.mapper.QcBaselineMapper;
import com.bory.qc.mapper.QcItemMapper;
import com.bory.qc.service.impl.QcBaselineServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 检验基线匹配单测：供应商/物料/分类/通用优先级、停用与过期排除、生效日期与版本次序、批量匹配。
 * <p>
 * 基线 Mapper 用动态代理直接返回候选行（不经过 MyBatis），服务实例通过反射注入替身，
 * 启用与生效期判定全部走 Java 逻辑，因此不依赖数据库。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
class QcBaselineMatcherTest
{
    private static final LocalDate TODAY = LocalDate.now();

    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), QcBaseline.class);
    }

    @Test
    @DisplayName("匹配优先级：供应商+物料 > 物料 > 分类 > 通用")
    void matchesByScopePriority()
    {
        QcBaseline supplierScoped = baseline(1L, 9001L, 301L, null, "0", null, null, "V1.0");
        QcBaseline materialScoped = baseline(2L, null, 301L, null, "0", null, null, "V1.0");
        QcBaseline categoryScoped = baseline(3L, null, null, 77L, "0", null, null, "V1.0");
        QcBaseline generic = baseline(4L, null, null, null, "0", null, null, "V1.0");
        QcBaselineServiceImpl service = service(List.of(generic, categoryScoped, materialScoped, supplierScoped));

        assertEquals(1L, service.resolveIqcBaseline(301L, 77L, 9001L).getId().longValue());
        // 换一个供应商：供应商+物料基线不命中，回落到物料基线
        assertEquals(2L, service.resolveIqcBaseline(301L, 77L, 9002L).getId().longValue());
        // 换一个物料：物料基线不命中，回落到分类基线
        assertEquals(3L, service.resolveIqcBaseline(399L, 77L, 9001L).getId().longValue());
        // 物料与分类都不命中，回落到通用基线
        assertEquals(4L, service.resolveIqcBaseline(399L, 88L, 9001L).getId().longValue());
    }

    @Test
    @DisplayName("范围无法确认时不误命中：供应商未知不命中指定供应商基线，分类未知不命中分类基线")
    void unknownScopeNeverMatchesNarrowBaseline()
    {
        QcBaseline supplierScoped = baseline(1L, 9001L, 301L, null, "0", null, null, "V1.0");
        QcBaseline categoryScoped = baseline(2L, null, null, 77L, "0", null, null, "V1.0");

        assertNull(service(List.of(supplierScoped)).resolveIqcBaseline(301L, null, null));
        assertNull(service(List.of(categoryScoped)).resolveIqcBaseline(399L, null, 9001L));
        assertNull(service(List.of(supplierScoped, categoryScoped)).resolveIqcBaseline(399L, 88L, 9002L));
    }

    @Test
    @DisplayName("停用、未生效与已过期基线不参与匹配；生效/失效当天仍有效")
    void disabledAndOutOfEffectExcluded()
    {
        QcBaseline active = baseline(1L, null, 301L, null, "0", TODAY.minusDays(10), null, "V1.0");
        QcBaseline disabled = baseline(2L, null, 301L, null, "1", TODAY.minusDays(1), null, "V9.0");
        QcBaseline expired = baseline(3L, null, 301L, null, "0", TODAY.minusDays(10), TODAY.minusDays(1), "V2.0");
        QcBaseline future = baseline(4L, null, 301L, null, "0", TODAY.plusDays(1), null, "V3.0");
        QcBaseline boundary = baseline(5L, null, 301L, null, "0", TODAY, TODAY, "V4.0");

        assertEquals(1L, service(List.of(disabled, expired, future, active)).resolveIqcBaseline(301L, null, null).getId().longValue());
        assertNull(service(List.of(disabled, expired, future)).resolveIqcBaseline(301L, null, null));
        // 次日生效的基线与当天失效的基线在当天都算有效，日期边界不提前排除
        assertEquals(5L, service(List.of(future, boundary)).resolveIqcBaseline(301L, null, null).getId().longValue());
    }

    @Test
    @DisplayName("同范围内先比生效日期再比版本：生效新的优先，同日取版本高")
    void newerEffectAndVersionWin()
    {
        QcBaseline older = baseline(1L, null, 301L, null, "0", TODAY.minusDays(30), null, "V9.0");
        QcBaseline newer = baseline(2L, null, 301L, null, "0", TODAY.minusDays(10), null, "V1.0");
        QcBaseline v1 = baseline(3L, null, 301L, null, "0", TODAY.minusDays(10), null, "V1.0");
        QcBaseline v2 = baseline(4L, null, 301L, null, "0", TODAY.minusDays(10), null, "V2.0");

        assertEquals(2L, service(List.of(older, newer)).resolveIqcBaseline(301L, null, null).getId().longValue());
        assertEquals(4L, service(List.of(v1, v2)).resolveIqcBaseline(301L, null, null).getId().longValue());
    }

    @Test
    @DisplayName("批量匹配：按物料主档补分类后逐物料匹配，未命中的物料不出现在结果里")
    void batchResolveUsesMaterialCategory()
    {
        QcBaseline categoryScoped = baseline(1L, null, null, 77L, "0", null, null, "V1.0");
        QcBaseline generic = baseline(2L, null, null, null, "0", null, null, "V1.0");
        QcBaselineServiceImpl service = service(List.of(categoryScoped, generic),
                List.of(material(301L, 77L), material(302L, 88L)));

        Map<Long, QcBaseline> matched = service.resolveIqcBaselines(List.of(301L, 302L), null);

        assertEquals(2, matched.size());
        assertEquals(1L, matched.get(301L).getId().longValue());
        assertEquals(2L, matched.get(302L).getId().longValue());
        assertTrue(service.resolveIqcBaselines(List.of(), null).isEmpty());
    }

    private static QcBaseline baseline(long id, Long supplierId, Long materialId, Long categoryId, String status,
            LocalDate effectiveDate, LocalDate expiryDate, String version)
    {
        QcBaseline baseline = new QcBaseline();
        baseline.setId(id);
        baseline.setBaselineCode("QB-" + id);
        baseline.setBaselineName("标准" + id);
        baseline.setInspType("IQC");
        baseline.setSupplierId(supplierId);
        baseline.setMaterialId(materialId);
        baseline.setCategoryId(categoryId);
        baseline.setStatus(status);
        baseline.setEffectiveDate(effectiveDate);
        baseline.setExpiryDate(expiryDate);
        baseline.setVersion(version);
        return baseline;
    }

    private static Material material(long id, long categoryId)
    {
        Material material = new Material();
        material.setId(id);
        material.setCategoryId(categoryId);
        return material;
    }

    private static QcBaselineServiceImpl service(List<QcBaseline> baselines)
    {
        return service(baselines, List.of());
    }

    private static QcBaselineServiceImpl service(List<QcBaseline> baselines, List<Material> materials)
    {
        QcBaselineServiceImpl service = new QcBaselineServiceImpl();
        inject(service, "baselineMapper", proxy(QcBaselineMapper.class, (methodName, args) -> {
            if ("selectList".equals(methodName))
            {
                return baselines;
            }
            throw new UnsupportedOperationException("未预期的基线 Mapper 调用: " + methodName);
        }));
        inject(service, "itemMapper", unused(QcItemMapper.class));
        inject(service, "materialMapper", proxy(MaterialMapper.class, (methodName, args) -> {
            if ("selectBatchIds".equals(methodName))
            {
                return materials;
            }
            throw new UnsupportedOperationException("未预期的物料 Mapper 调用: " + methodName);
        }));
        return service;
    }

    private static void inject(Object target, String fieldName, Object value)
    {
        try
        {
            Field field = QcBaselineServiceImpl.class.getDeclaredField(fieldName);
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

    private static <T> T unused(Class<T> type)
    {
        return proxy(type, (methodName, args) -> {
            throw new UnsupportedOperationException("未预期调用: " + type.getSimpleName() + "." + methodName);
        });
    }
}
