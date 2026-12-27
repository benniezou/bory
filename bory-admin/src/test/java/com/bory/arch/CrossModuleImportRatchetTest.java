package com.bory.arch;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * 模块隔离棘轮（v62 跨模块 SPI 与 ArchUnit 隔离 / v64 收官项）。
 * <p>
 * 全量解耦（91 处跨模块 import 清零）不是一轮能做完的事，但"边数只减不增、新边不出现"可以立刻固化：
 * 以本轮实测为基线，任何新增跨业务模块依赖或既有条数上涨都会在 {@code mvn test} 阶段变红。
 */
class CrossModuleImportRatchetTest
{
    /** 所有模块都可依赖的底座模块（bory-system 的 grandfather 边单独棘轮）。 */
    private static final Set<String> INFRA = Set.of("bory-common", "bory-framework", "bory-system");

    /** 业务与技术模块（bory-admin 是装配层，可依赖全部模块，故不入表）。 */
    private static final Set<String> SCOPED = Set.of(
            "bory-common", "bory-framework", "bory-system", "bory-quartz",
            "bory-crm", "bory-scm", "bory-qms", "bory-erp", "bory-mes", "bory-pmc",
            "bory-plm", "bory-fms", "bory-gad", "bory-eam", "bory-hrm", "bory-dms", "bory-print", "bory-dataproc",
            "bory-sop");

    private static final Set<String> BUSINESS = Set.of(
            "bory-crm", "bory-scm", "bory-qms", "bory-erp", "bory-mes", "bory-pmc",
            "bory-plm", "bory-fms", "bory-gad", "bory-eam", "bory-hrm", "bory-dms", "bory-print", "bory-dataproc",
            "bory-sop");

    /** 允许的跨业务模块边（其余业务对业务边必须保持 0）。 */
    private static final Map<String, Set<String>> ALLOWED_BUSINESS_EDGES = Map.ofEntries(
            Map.entry("bory-crm", Set.of("bory-dms", "bory-hrm")),
            Map.entry("bory-scm", Set.of()),
            Map.entry("bory-qms", Set.of()),
            Map.entry("bory-erp", Set.of("bory-plm", "bory-gad", "bory-eam", "bory-scm", "bory-fms")),
            Map.entry("bory-mes", Set.of("bory-plm", "bory-qms", "bory-erp", "bory-gad", "bory-eam", "bory-dms")),
            // EAM-02 端口化与物料端口化后 eam->gad/fms/plm 均已清零，无跨业务模块直接依赖
            Map.entry("bory-eam", Set.of()),
            Map.entry("bory-pmc", Set.of("bory-erp", "bory-mes", "bory-plm", "bory-gad", "bory-scm")),
            // A02-004（2026-12-28）：Q118 检验批次引用端口化后 plm -> qms 清零
            Map.entry("bory-plm", Set.of("bory-fms")),
            Map.entry("bory-fms", Set.of()),
            Map.entry("bory-gad", Set.of("bory-dms", "bory-plm")),
            Map.entry("bory-hrm", Set.of("bory-dms")),
            Map.entry("bory-dms", Set.of()),
            Map.entry("bory-print", Set.of()),
            Map.entry("bory-dataproc", Set.of()),
            // SOP-01：标准中心仅经 DMS 文件 SPI（FileBusinessHandler/FileProperties）接入
            Map.entry("bory-sop", Set.of("bory-dms")),
            Map.entry("bory-quartz", Set.of("bory-dataproc")),
            Map.entry("bory-common", Set.of()),
            Map.entry("bory-framework", Set.of()),
            Map.entry("bory-system", Set.of()));

    /** 2026-12-26 按当前代码实测刷新：条数只减不增。 */
    private static final Map<String, Integer> BASELINE = baseline();

    private static Map<String, Integer> baseline()
    {
        Map<String, Integer> map = new LinkedHashMap<>();
        map.put("bory-crm -> bory-dms", 2);
        map.put("bory-crm -> bory-hrm", 2);
        map.put("bory-erp -> bory-plm", 31);
        map.put("bory-erp -> bory-gad", 17);
        map.put("bory-erp -> bory-eam", 3);
        map.put("bory-erp -> bory-scm", 13);
        map.put("bory-erp -> bory-fms", 3);
        map.put("bory-mes -> bory-plm", 10);
        map.put("bory-mes -> bory-qms", 17);
        map.put("bory-mes -> bory-erp", 15);
        map.put("bory-mes -> bory-gad", 7);
        map.put("bory-mes -> bory-eam", 13);
        // ESOP-01（2026-12-28）：ESOP 证据附件经 DMS 文件 SPI（FileBusinessHandler/SysFileMapper 引用校验）接入
        map.put("bory-mes -> bory-dms", 4);
        // EAM-00-B B4：insp 统一引擎自 gad.insp 整体迁入 eam.inspection/maintenance；
        // EAM-02（2c55f391）：资产档案端口化后 eam -> gad/fms 均已清零；
        // 物料端口化：eam -> plm 亦清零，不再列入基线。
        map.put("bory-pmc -> bory-erp", 31);
        map.put("bory-pmc -> bory-mes", 26);
        map.put("bory-pmc -> bory-plm", 16);
        map.put("bory-pmc -> bory-gad", 10);
        map.put("bory-pmc -> bory-scm", 15);
        map.put("bory-plm -> bory-fms", 2);
        // A02-004：bory-plm -> bory-qms 已经 InspectionTaskRefQueryPort 端口化清零，不再列入基线。
        map.put("bory-gad -> bory-dms", 11);
        map.put("bory-hrm -> bory-dms", 8);
        map.put("bory-quartz -> bory-dataproc", 4);
        // SOP-01（2026-12-27）：bory-sop 仅接入 DMS 文件 SPI 两条 import
        map.put("bory-sop -> bory-dms", 2);
        return map;
    }

    private static final Pattern IMPORT = Pattern.compile("^\\s*import\\s+(?:static\\s+)?com\\.bory\\.([a-z0-9_]+)\\.", Pattern.MULTILINE);

    @Test
    void everyTopLevelPackageBelongsToExactlyOneModule()
    {
        Map<String, String> owner = packageOwner();
        assertFalse(owner.isEmpty(), "未解析到任何 com.bory.* 顶层包，本用例将空转通过");
    }

    /** 底座模块不得反向依赖业务模块。 */
    @Test
    void baseModulesNeverReachBusinessModules()
    {
        Map<String, Integer> edges = edges();
        List<String> violations = new ArrayList<>();
        for (Map.Entry<String, Integer> edge : edges.entrySet())
        {
            String source = edge.getKey().split(" -> ")[0];
            String target = edge.getKey().split(" -> ")[1];
            if ("bory-common".equals(source))
            {
                violations.add(edge.getKey() + "=" + edge.getValue() + "（bory-common 不得依赖任何其它 bory 模块）");
            }
            else if ("bory-framework".equals(source) && BUSINESS.contains(target))
            {
                violations.add(edge.getKey() + "=" + edge.getValue() + "（bory-framework 不得依赖业务模块）");
            }
            else if ("bory-system".equals(source) && BUSINESS.contains(target))
            {
                violations.add(edge.getKey() + "=" + edge.getValue() + "（bory-system 不得依赖业务模块）");
            }
        }
        assertTrue(violations.isEmpty(), "底座模块出现反向依赖：" + violations);
    }

    /** 业务模块之间只允许既有边，且条数不得超过基线。 */
    @Test
    void businessModuleEdgesStayInsideFrozenBaseline()
    {
        Map<String, Integer> edges = edges();
        assertFalse(edges.isEmpty(), "未采集到任何跨模块 import，本用例将空转通过");
        List<String> newEdges = new ArrayList<>();
        List<String> grownEdges = new ArrayList<>();
        for (Map.Entry<String, Integer> edge : new TreeMap<>(edges).entrySet())
        {
            String[] parts = edge.getKey().split(" -> ");
            String source = parts[0];
            String target = parts[1];
            if (INFRA.contains(target) || !SCOPED.contains(source) || !BUSINESS.contains(target))
            {
                continue;
            }
            Set<String> allowed = ALLOWED_BUSINESS_EDGES.getOrDefault(source, Set.of());
            if (!allowed.contains(target))
            {
                newEdges.add(edge.getKey() + "=" + edge.getValue());
                continue;
            }
            int baseline = BASELINE.getOrDefault(edge.getKey(), 0);
            if (edge.getValue() > baseline)
            {
                grownEdges.add(edge.getKey() + " " + baseline + " -> " + edge.getValue());
            }
        }
        assertTrue(newEdges.isEmpty(),
                "出现基线之外的跨业务模块依赖边（需先定义 SPI/facade 再引入，或明确解除隔离）：" + newEdges);
        assertTrue(grownEdges.isEmpty(),
                "既有的跨业务模块 import 条数上涨，违反只减不增棘轮：" + grownEdges);
    }

    /** 谓词自证：基线本身必须能在实测里找到，否则表里的数字早已和代码脱节。 */
    @Test
    void baselineEntriesAreAllObserved()
    {
        Map<String, Integer> edges = edges();
        List<String> stale = new ArrayList<>();
        BASELINE.forEach((key, count) ->
        {
            int observed = edges.getOrDefault(key, 0);
            if (observed != count)
            {
                stale.add(key + " 基线=" + count + " 实测=" + observed);
            }
        });
        assertTrue(stale.isEmpty(), "基线数字与实测不一致（若为有意削减请同步下调基线）：" + stale);
    }

    private static Map<String, Integer> edges()
    {
        Map<String, String> owner = packageOwner();
        Map<String, Integer> edges = new TreeMap<>();
        int scanned = 0;
        for (Path module : modules())
        {
            String source = module.getFileName().toString();
            Path sourceRoot = module.resolve("src/main/java");
            try (Stream<Path> stream = Files.walk(sourceRoot))
            {
                List<Path> files = stream.filter(Files::isRegularFile)
                        .filter(path -> path.toString().endsWith(".java"))
                        .toList();
                scanned += files.size();
                for (Path file : files)
                {
                    String text = readSource(file);
                    Matcher matcher = IMPORT.matcher(text);
                    while (matcher.find())
                    {
                        String target = owner.get(matcher.group(1));
                        if (target == null || target.equals(source) || !SCOPED.contains(target))
                        {
                            continue;
                        }
                        edges.merge(source + " -> " + target, 1, Integer::sum);
                    }
                }
            }
            catch (IOException e)
            {
                return fail("扫描源码失败：" + sourceRoot, e);
            }
        }
        assertTrue(scanned > 5800, "仅扫描到 " + scanned + " 个源文件，采集范围异常，棘轮会假绿");
        return edges;
    }

    private static Map<String, String> packageOwner()
    {
        Map<String, String> owner = new TreeMap<>();
        Map<String, List<String>> conflicts = new TreeMap<>();
        for (Path module : modules())
        {
            String moduleName = module.getFileName().toString();
            Path base = module.resolve("src/main/java/com/bory");
            if (!Files.isDirectory(base))
            {
                continue;
            }
            try (Stream<Path> stream = Files.list(base))
            {
                for (Path dir : stream.filter(Files::isDirectory).toList())
                {
                    String top = dir.getFileName().toString();
                    if ("com".equals(top) || top.chars().noneMatch(Character::isLowerCase))
                    {
                        continue;
                    }
                    String previous = owner.putIfAbsent(top, moduleName);
                    if (previous != null && !previous.equals(moduleName))
                    {
                        conflicts.computeIfAbsent(top, k -> new ArrayList<>()).add(moduleName);
                    }
                }
            }
            catch (IOException e)
            {
                return fail("无法列出 " + base, e);
            }
        }
        assertTrue(conflicts.isEmpty(), "顶层包归属多个模块，无法判定依赖方向：" + conflicts);
        return owner;
    }

    private static String readSource(Path file)
    {
        try
        {
            return Files.readString(file);
        }
        catch (IOException e)
        {
            throw new IllegalStateException("读取源码失败：" + file, e);
        }
    }

    private static List<Path> modules()
    {
        Path root = locateRepoRoot();
        try (Stream<Path> stream = Files.list(root))
        {
            return stream.filter(Files::isDirectory)
                    .filter(path -> path.getFileName().toString().startsWith("bory-"))
                    .filter(path -> Files.isDirectory(path.resolve("src/main/java")))
                    .sorted()
                    .toList();
        }
        catch (IOException e)
        {
            return fail("无法列出模块目录：" + root, e);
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
