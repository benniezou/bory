package com.bory.arch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.bory.common.event.BoryDomainEventBus;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationEvent;

/**
 * 领域事件发布门面棘轮（A-13）。
 * <p>
 * "门面接管全部发布点"要改 5 个模块的字段类型，并连带改 9 个把 {@code ApplicationEventPublisher}
 * 注入进 Service 的测试——一轮做完的收益不抵把既有事件时序测试改坏的险。故按 A-16 的做法：
 * 门面先落地并接管零测试耦合的 bory-gad，其余发布点以"基线只减不增"钉住，逐轮搬。
 * </p>
 */
class DomainEventBusRatchetTest
{
    /** 仍直发容器发布器的位置（文件 -> 发布点数）。搬运一处即从表里删一行，新增即红。 */
    private static final Map<String, Integer> RAW_PUBLISHER_BASELINE = rawBaseline();

    /**
     * 已由门面接管的模块。
     * EAM-00-B B5：asset 域自 gad 析出归 fms，gad 仅有的两处门面发布点随代码移入 bory-fms，
     * gad 保留在表内继续接受"不得退回直发"检查（其发布点已清零，门面位置断言改为按站点归属判定）。
     */
    private static final List<String> MIGRATED_MODULES = List.of("bory-gad", "bory-fms", "bory-sop", "bory-plm");

    /**
     * 尚未整模块迁移、但已登记的门面适配器发布点（只减不增）。
     * bory-dataproc 仍有基线内的直发点，外呼 Outbox 适配器先行改走门面，不能把整模块误标为已迁移。
     */
    private static final List<String> FACADE_ADAPTER_SITES = List.of(
            "bory-dataproc/src/main/java/com/bory/dataproc/outbound/event/SpringOutboxEventPublisher.java");

    private static Map<String, Integer> rawBaseline()
    {
        Map<String, Integer> map = new LinkedHashMap<>();
        map.put("bory-dataproc/src/main/java/com/bory/dataproc/service/impl/DispatchInfoServiceImpl.java", 2);
        map.put("bory-dataproc/src/main/java/com/bory/wecom/callback/WecomCallbackEventPublishingListener.java", 1);
        map.put("bory-dataproc/src/main/java/com/bory/wecom/service/WecomScanResultHandler.java", 1);
        map.put("bory-erp/src/main/java/com/bory/inventory/service/impl/InventoryPostingServiceImpl.java", 1);
        map.put("bory-mes/src/main/java/com/bory/mes/production/service/impl/ProductionOrderServiceImpl.java", 1);
        return map;
    }

    @Test
    void busDelegatesToContextWithoutChangingSemantics()
    {
        ApplicationContext context = mock(ApplicationContext.class);
        BoryDomainEventBus bus = new BoryDomainEventBus(context);
        Object payload = "probe-event";
        ApplicationEvent event = new ApplicationEvent(this) {};
        bus.publishEvent(payload);
        bus.publishEvent(event);
        verify(context).publishEvent(payload);
        verify(context).publishEvent(event);
    }

    /** 门面必须仍是 ApplicationEventPublisher，否则增量迁移要改调用处。 */
    @Test
    void busStaysAssignableToApplicationEventPublisher()
    {
        assertTrue(ApplicationEventPublisherProbe.isPublisher(),
                "BoryDomainEventBus 须实现 ApplicationEventPublisher，使 Service 只换字段类型不换调用");
    }

    @Test
    void rawPublishSitesNeverGrow() throws IOException
    {
        Path root = locateRepoRoot();
        Map<String, Integer> observed = new LinkedHashMap<>();
        List<String> busSites = new ArrayList<>();
        for (Path module : modules(root))
        {
            Path java = module.resolve("src/main/java");
            if (!Files.isDirectory(java))
            {
                continue;
            }
            try (Stream<Path> stream = Files.walk(java))
            {
                List<Path> files = stream.filter(path -> path.toString().endsWith(".java"))
                        .filter(path -> !path.toString().contains("/com/bory/common/event/"))
                        .toList();
                for (Path file : files)
                {
                    String text;
                    try
                    {
                        text = Files.readString(file);
                    }
                    catch (IOException e)
                    {
                        continue;
                    }
                    int count = occurrences(text, Pattern.compile("\\bpublishEvent\\s*\\("));
                    if (count == 0)
                    {
                        continue;
                    }
                    String rel = root.relativize(file).toString().replace('\\', '/');
                    if (text.contains("BoryDomainEventBus"))
                    {
                        busSites.add(rel);
                    }
                    else
                    {
                        observed.put(rel, count);
                        assertTrue(text.contains("ApplicationEventPublisher"),
                                rel + " 既不用门面也不用容器发布器，publishEvent 计数口径需重新定义");
                    }
                }
            }
        }
        assertEquals(RAW_PUBLISHER_BASELINE, observed,
                "直发发布器的位置与基线不符：新增即违规，搬运完的要同步从基线删除");
        assertFalse(busSites.isEmpty(), "未采集到任何门面发布点，门面迁移断言将空转通过");
        List<String> facadesOutsideMigrated = busSites.stream()
                .filter(site -> MIGRATED_MODULES.stream().noneMatch(module -> site.startsWith(module + "/")))
                .filter(site -> !FACADE_ADAPTER_SITES.contains(site))
                .toList();
        assertTrue(facadesOutsideMigrated.isEmpty(),
                "门面发布点应全部位于已迁移模块或已登记适配器白名单，实际门面位置：" + busSites);
        int total = observed.values().stream().mapToInt(Integer::intValue).sum() + busSites.size();
        assertTrue(total >= 6, "仅识别到 " + total + " 个发布点，采集范围异常，本用例将空转通过");
    }

    /** 已迁移模块不得退回直发容器发布器。 */
    @Test
    void migratedModulesDoNotReintroduceRawPublisher() throws IOException
    {
        for (String module : MIGRATED_MODULES)
        {
            Path java = locateRepoRoot().resolve(module).resolve("src/main/java");
            if (!Files.isDirectory(java))
            {
                fail("模块目录不存在：" + module);
            }
            try (Stream<Path> stream = Files.walk(java))
            {
                List<String> hits = stream.filter(path -> path.toString().endsWith(".java"))
                        .filter(path -> {
                            try
                            {
                                return Files.readString(path).contains("ApplicationEventPublisher");
                            }
                            catch (IOException e)
                            {
                                return false;
                            }
                        })
                        .map(Path::toString)
                        .toList();
                assertTrue(hits.isEmpty(), module + " 已迁到门面，不应再出现 " + hits);
            }
        }
    }

    private static int occurrences(String text, Pattern pattern)
    {
        Matcher matcher = pattern.matcher(text);
        int count = 0;
        while (matcher.find())
        {
            count++;
        }
        return count;
    }

    /** 单独抽出来，避免把类型判断写进断言消息里造成误读。 */
    private static final class ApplicationEventPublisherProbe
    {
        static boolean isPublisher()
        {
            return org.springframework.context.ApplicationEventPublisher.class
                    .isAssignableFrom(BoryDomainEventBus.class);
        }
    }

    private static List<Path> modules(Path root) throws IOException
    {
        try (Stream<Path> stream = Files.list(root))
        {
            return stream.filter(Files::isDirectory)
                    .filter(path -> path.getFileName().toString().startsWith("bory-"))
                    .filter(path -> Files.isDirectory(path.resolve("src/main/java")))
                    .sorted()
                    .toList();
        }
    }

    private static Path locateRepoRoot()
    {
        Path current = Path.of("").toAbsolutePath();
        while (current != null)
        {
            if (Files.isDirectory(current.resolve("bory-dms")) && Files.isRegularFile(current.resolve("pom.xml")))
            {
                return current;
            }
            current = current.getParent();
        }
        return fail("未找到 BORY 仓库根目录");
    }
}
