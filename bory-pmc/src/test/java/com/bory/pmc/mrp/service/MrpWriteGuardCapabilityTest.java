package com.bory.pmc.mrp.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.bory.common.exception.ServiceException;
import com.bory.mes.production.service.ProductionOrderMrpPort;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

/**
 * MRP 写闸门分位化（M-01）。
 * <p>
 * 原来一个 {@code bory.mrp.write-enabled} 布尔管住"重算一次就能清理"的计划运算和
 * "跨模块建单、回退要作废工单/采购申请"的下推与转换。分位之后必须同时钉住两件事：
 * ①没登记分位键时行为与单个布尔完全一致（否则本轮改动会静默改变现网灰度范围）；
 * ②每个写入口都真的接了自己的位（否则"有枚举"只是文档，实际仍由总开关一把抓）。
 * </p>
 *
 * @author bory
 * @date 2026-12-23
 */
class MrpWriteGuardCapabilityTest
{
    /**
     * 写入口扫描清单：这些文件必须逐个调 {@code writeGuard.check(MrpCapability.XXX)}。
     * 豁免端口不在此列，也不要求接闸门。
     */
    private static final List<String> WRITE_ENTRY_FILES = List.of(
            "bory-pmc/src/main/java/com/bory/pmc/mrp/service/impl/MrpPlanServiceImpl.java",
            "bory-admin/src/main/java/com/bory/web/controller/production/mrp/ProductionMrpController.java",
            "bory-admin/src/main/java/com/bory/web/controller/production/mrp/ProductionSuggestionController.java");

    /** PMC-01：工单 MRP 出口豁免端口路径 */
    private static final String PRODUCTION_ORDER_MRP_PORT_PATH =
            "bory-pmc/src/main/java/com/bory/pmc/mrp/support/ProductionOrderMrpPortAdapter.java";

    /** 单个 MRP 写闸门豁免端口的登记项：文件位置、类名、端口接口、写入口方法与豁免原因。 */
    private record ExemptWritePort(String relativePath, String className, String interfaceName,
            List<String> writeMethods, String reason)
    {
    }

    /**
     * MRP 写闸门豁免端口登记。
     * <p>
     * {@code ProductionOrderMrpPortAdapter} 由 MES 工单下达/作废事务同步调用，须在同一事务内联动写
     * MRP 建议表，不能按灰度位独立拒绝（否则工单状态与建议表会跨事务撕裂），因此不接
     * {@code writeGuard.check}；新增豁免必须在此登记并写明原因。
     * </p>
     */
    private static final Map<String, ExemptWritePort> EXEMPT_WRITE_PORTS = Map.of(
            PRODUCTION_ORDER_MRP_PORT_PATH,
            new ExemptWritePort(
                    PRODUCTION_ORDER_MRP_PORT_PATH,
                    "com.bory.pmc.mrp.support.ProductionOrderMrpPortAdapter",
                    "ProductionOrderMrpPort",
                    List.of("applyReleaseShortage", "ignorePurchaseSuggestion", "restoreConvertedSuggestions"),
                    "工单下达/作废事务内联动写 MRP 建议表，须与工单状态同事务提交或回滚"));

    @Test
    void defaultsToReadOnlyForEveryCapability()
    {
        MrpWriteGuard guard = guard(new HashMap<>());
        for (MrpCapability capability : MrpCapability.values())
        {
            assertFalse(guard.isEnabled(capability), capability + " 默认必须关闭");
            assertThrows(ServiceException.class, () -> guard.check(capability), capability + " 默认必须拦截");
        }
    }

    /** 总开关是唯一登记项时，四个位必须一起开 —— 保证本轮不改变既有灰度语义。 */
    @Test
    void unsetCapabilityKeysInheritMasterSwitch()
    {
        Map<String, Object> props = new HashMap<>();
        props.put(MrpWriteGuard.MASTER_KEY, true);
        MrpWriteGuard guard = guard(props);
        for (MrpCapability capability : MrpCapability.values())
        {
            assertTrue(guard.isEnabled(capability), capability + " 未登记分位键时应继承总开关");
        }
    }

    @Test
    void singleCapabilityKeyOpensOnlyThatBit()
    {
        Map<String, Object> props = new HashMap<>();
        props.put(MrpCapability.WORK_ORDER_PUSH.propertyKey(), true);
        MrpWriteGuard guard = guard(props);

        assertTrue(guard.isEnabled(MrpCapability.WORK_ORDER_PUSH));
        guard.check(MrpCapability.WORK_ORDER_PUSH);
        for (MrpCapability capability : MrpCapability.values())
        {
            if (capability != MrpCapability.WORK_ORDER_PUSH)
            {
                assertFalse(guard.isEnabled(capability), capability + " 不该被别人的分位键带开");
            }
        }
    }

    /** 分位键显式 false 要从总开关里抠出来 —— 这是"先只放开重算"的实际用法。 */
    @Test
    void capabilityFalseOverridesMasterTrue()
    {
        Map<String, Object> props = new HashMap<>();
        props.put(MrpWriteGuard.MASTER_KEY, true);
        props.put(MrpCapability.REQUISITION_CONVERT.propertyKey(), false);
        MrpWriteGuard guard = guard(props);

        assertFalse(guard.isEnabled(MrpCapability.REQUISITION_CONVERT));
        assertTrue(guard.isEnabled(MrpCapability.PLAN_RUN));
        assertTrue(guard.isEnabled(MrpCapability.SUGGESTION_IGNORE));
    }

    /** 提示要写清该动哪个键，否则运维只能看到"灰度中"。 */
    @Test
    void rejectionNamesThePropertyToSet()
    {
        MrpWriteGuard guard = guard(new HashMap<>());
        for (MrpCapability capability : MrpCapability.values())
        {
            ServiceException ex = assertThrows(ServiceException.class, () -> guard.check(capability));
            assertTrue(ex.getMessage().contains(capability.propertyKey()),
                    capability + " → " + ex.getMessage());
            assertTrue(ex.getMessage().contains(capability.label()),
                    capability + " → " + ex.getMessage());
        }
    }

    @Test
    void propertyKeysAreDistinctAndShareOnePrefix()
    {
        Set<String> keys = new LinkedHashSet<>();
        for (MrpCapability capability : MrpCapability.values())
        {
            assertTrue(capability.propertyKey().startsWith("bory.mrp.write."), capability.propertyKey());
            assertTrue(capability.propertyKey().endsWith("-enabled"), capability.propertyKey());
            keys.add(capability.propertyKey());
        }
        assertEquals(4, MrpCapability.values().length, "分位数量与本用例断言范围不符");
        assertEquals(MrpCapability.values().length, keys.size(), "两个能力共用一个键会互相串闸");
    }

    /**
     * 接线核对：写入口必须逐个挂上自己的位，且旧的单布尔入口不再存在。
     * <p>
     * 判据取"调用点参数名"而不是"文件里出现过枚举名"——只在注释里提到 {@code PLAN_RUN}
     * 同样会让断言通过，所以按 {@code writeGuard.check(<CAP>)} 的形状匹配并回验参数。
     * </p>
     */
    @Test
    void everyWriteEntryPointIsRoutedThroughItsOwnCapability() throws IOException
    {
        Path repo = repoRoot();
        List<String> files = WRITE_ENTRY_FILES;
        Pattern call = Pattern.compile("writeGuard\\.check\\(MrpCapability\\.([A-Z_]+)\\)");
        Set<String> wired = new LinkedHashSet<>();
        int sites = 0;
        for (String rel : files)
        {
            String text = Files.readString(repo.resolve(rel));
            assertFalse(text.contains("checkWritable("), rel + " 仍在调旧单布尔入口");
            Matcher matcher = call.matcher(text);
            while (matcher.find())
            {
                sites++;
                wired.add(matcher.group(1));
            }
        }
        assertTrue(sites >= 5, "只识别到 " + sites + " 个闸门调用，采集范围异常，本用例将空转通过");
        assertEquals(Set.of("PLAN_RUN", "SUGGESTION_IGNORE", "WORK_ORDER_PUSH", "REQUISITION_CONVERT"),
                wired, "写入口与能力位不是一一对应，实际接线=" + wired + "（调用点 " + sites + " 处）");
    }

    /** yml 里的键名注释若与枚举漂移，运维照抄会以为开关生效（实际读不到）。 */
    @Test
    void documentedKeysInYamlMatchEnumPropertyKeys() throws IOException
    {
        String yml = Files.readString(repoRoot()
                .resolve("bory-admin/src/main/resources/application.yml"));
        for (MrpCapability capability : MrpCapability.values())
        {
            String leaf = capability.propertyKey().replace("bory.mrp.write.", "");
            assertTrue(yml.contains("#   " + leaf),
                    "application.yml 未登记 " + capability + " 的键名说明：" + capability.propertyKey());
        }
        assertTrue(yml.contains("write-enabled: false"), "总开关默认值不得随手改成 true");
    }

    /**
     * PMC-01：写闸门豁免端口登记契约。
     * <p>
     * 豁免仅限事务内业务端口：必须显式登记文件、实现接口、写入口方法与原因，
     * 且不得混入写入口扫描清单或被要求调用 {@code writeGuard.check}。
     * </p>
     */
    @Test
    void exemptWritePortsAreRegisteredAndMatchDeclaration() throws IOException, ClassNotFoundException
    {
        assertFalse(EXEMPT_WRITE_PORTS.isEmpty(), "豁免端口登记不得为空，否则本用例将空转通过");
        Path repo = repoRoot();
        for (ExemptWritePort exempt : EXEMPT_WRITE_PORTS.values())
        {
            assertFalse(exempt.reason().trim().isEmpty(), exempt.relativePath() + " 豁免原因不得留空");
            assertFalse(WRITE_ENTRY_FILES.contains(exempt.relativePath()),
                    "豁免端口不得混入写入口扫描清单，否则会被误判为漏接闸门：" + exempt.relativePath());

            Path source = repo.resolve(exempt.relativePath());
            assertTrue(Files.isRegularFile(source), "豁免端口文件不存在：" + exempt.relativePath());
            String text = Files.readString(source);
            String simpleName = exempt.className().substring(exempt.className().lastIndexOf('.') + 1);
            assertTrue(text.matches("(?s).*\\bclass\\s+" + Pattern.quote(simpleName)
                            + "\\b[^\\{]*\\bimplements\\b[^\\{]*\\b" + Pattern.quote(exempt.interfaceName()) + "\\b.*"),
                    exempt.relativePath() + " 类声明必须实现端口接口 " + exempt.interfaceName());
            assertFalse(text.contains("writeGuard.check("),
                    exempt.relativePath() + " 属事务内豁免端口，不应调用 writeGuard.check：" + exempt.reason());

            Class<?> portClass = Class.forName(exempt.className());
            assertTrue(ProductionOrderMrpPort.class.isAssignableFrom(portClass),
                    exempt.className() + " 必须实现 " + exempt.interfaceName());
            for (String method : exempt.writeMethods())
            {
                assertTrue(Arrays.stream(portClass.getDeclaredMethods())
                                .anyMatch(candidate -> candidate.getName().equals(method)),
                        exempt.className() + " 缺少登记的写入口方法：" + method);
            }
        }
    }

    private MrpWriteGuard guard(Map<String, Object> props)
    {
        StandardEnvironment environment = new StandardEnvironment();
        // 摘掉全部默认源（系统属性与环境变量），避免本机恰好设了同名键时结果随人变化
        List<String> defaults = new ArrayList<>();
        environment.getPropertySources().forEach(source -> defaults.add(source.getName()));
        defaults.forEach(name -> environment.getPropertySources().remove(name));
        environment.getPropertySources().addFirst(new MapPropertySource("test", props));
        return new MrpWriteGuard(environment);
    }

    private Path repoRoot()
    {
        Path dir = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (int i = 0; i < 4 && dir != null; i++, dir = dir.getParent())
        {
            if (Files.isDirectory(dir.resolve("bory-pmc/src/main/java"))
                    && Files.isRegularFile(dir.resolve("pom.xml")))
            {
                return dir;
            }
        }
        throw new IllegalStateException("未找到仓库根目录（自 " + System.getProperty("user.dir") + " 向上找）");
    }
}
