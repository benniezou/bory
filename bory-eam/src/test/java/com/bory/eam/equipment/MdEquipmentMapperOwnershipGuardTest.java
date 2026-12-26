package com.bory.eam.equipment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * EAM-07 U03 静态闸：md_equipment 的 Mapper 仅允许 bory-eam 注入/声明。
 * <p>
 * 全仓扫描所有 bory-* 模块的 main/test Java 与 mapper XML：
 * 1. 非 bory-eam 不得引用 {@code EamEquipmentMapper}（import、注入字段、全限定名、XML namespace 均禁止）；
 * 2. 非 bory-eam 不得声明 {@code @TableName("md_equipment")} 实体或 {@code BaseMapper<EamEquipment>}；
 * 3. 跨模块消费统一经 {@code IEamEquipmentService} 只读端口（admin 经 Service，MES 经 selectById/ByCode）。
 * 允许 FMS 等模块以只读投影 SQL 关联 md_equipment，而非本实体 Mapper 的注入。
 * </p>
 *
 * @author bory
 */
class MdEquipmentMapperOwnershipGuardTest
{
    private static final String OWNER_MODULE = "bory-eam";
    private static final String OWNER_MAPPER_REL = "bory-eam/src/main/java/com/bory/eam/equipment/mapper/EamEquipmentMapper.java";
    private static final String OWNER_ENTITY_REL = "bory-eam/src/main/java/com/bory/eam/equipment/domain/EamEquipment.java";

    private static final Pattern MAPPER_TOKEN = Pattern.compile("\\bEamEquipmentMapper\\b");
    private static final Pattern TABLE_NAME = Pattern.compile("@TableName\\s*\\(\\s*\"md_equipment\"\\s*\\)");
    private static final Pattern BASE_MAPPER_EQUIPMENT = Pattern.compile(
            "extends\\s+BaseMapper\\s*<\\s*(?:com\\.bory\\.eam\\.equipment\\.domain\\.)?EamEquipment\\s*>");
    private static final Pattern XML_NAMESPACE = Pattern.compile(
            "namespace\\s*=\\s*\"com\\.bory\\.eam\\.equipment\\.mapper\\.EamEquipmentMapper\"");

    @Test
    void eamEquipmentMapperReferencesStayInsideEamModule() throws IOException
    {
        Path repo = repoRoot();
        ScanResult result = scan(repo);

        assertTrue(result.modules() >= 15, "扫描模块过少，路径解析失效：" + result.modules());
        assertTrue(result.javaFiles() >= 3000, "扫描 Java 文件过少，扫描器失效：" + result.javaFiles());
        assertTrue(result.xmlFiles() > 0, "未扫描到 mapper XML，扫描器失效");
        String ownerMapper = Files.readString(repo.resolve(OWNER_MAPPER_REL));
        assertTrue(ownerMapper.contains("extends BaseMapper<EamEquipment>"),
                "bory-eam 侧 EamEquipmentMapper 锚点消失，U03 判据需重审");
        assertTrue(result.mapperRefViolations().isEmpty(),
                "md_equipment 的 Mapper 仅 bory-eam 可注入，违规：\n"
                        + String.join("\n", result.mapperRefViolations()));
    }

    @Test
    void mdEquipmentEntityAndBaseMapperDefinitionsStayInsideEamModule() throws IOException
    {
        Path repo = repoRoot();
        ScanResult result = scan(repo);

        assertTrue(TABLE_NAME.matcher(Files.readString(repo.resolve(OWNER_ENTITY_REL))).find(),
                "bory-eam 侧 md_equipment 实体锚点消失，U03 判据需重审");
        assertTrue(result.entityDefViolations().isEmpty(),
                "md_equipment 实体与 BaseMapper 仅归 bory-eam，违规：\n"
                        + String.join("\n", result.entityDefViolations()));
    }

    @Test
    void scannerDetectsSyntheticCrossModuleViolations(@TempDir Path tempDir) throws IOException
    {
        write(tempDir.resolve("bory-eam/src/main/java/com/bory/eam/equipment/mapper/EamEquipmentMapper.java"),
                "package com.bory.eam.equipment.mapper;\n"
                        + "public interface EamEquipmentMapper extends BaseMapper<EamEquipment> {}\n");
        write(tempDir.resolve("bory-eam/src/main/java/com/bory/eam/equipment/domain/EamEquipment.java"),
                "@TableName(\"md_equipment\")\npublic class EamEquipment {}\n");
        write(tempDir.resolve("bory-mes/src/main/java/com/bory/mes/FakeInject.java"),
                "import com.bory.eam.equipment.mapper.EamEquipmentMapper;\n"
                        + "class FakeInject { private EamEquipmentMapper mapper; }\n");
        write(tempDir.resolve("bory-mes/src/main/java/com/bory/mes/FakeEntity.java"),
                "@TableName(\"md_equipment\")\nclass FakeEntity {}\n");
        write(tempDir.resolve("bory-mes/src/main/java/com/bory/mes/FakeMapper.java"),
                "interface FakeMapper extends BaseMapper<EamEquipment> {}\n");
        write(tempDir.resolve("bory-mes/src/main/resources/mapper/Fake.xml"),
                "<mapper namespace=\"com.bory.eam.equipment.mapper.EamEquipmentMapper\"></mapper>\n");
        write(tempDir.resolve("bory-admin/src/test/java/com/bory/FakeTest.java"),
                "class FakeTest { private EamEquipmentMapper mapper; }\n");

        ScanResult synthetic = scan(tempDir);

        assertEquals(3, synthetic.modules());
        assertTrue(synthetic.mapperRefViolations().stream().anyMatch(v -> v.contains("FakeInject.java")));
        assertTrue(synthetic.mapperRefViolations().stream().anyMatch(v -> v.contains("Fake.xml")));
        assertTrue(synthetic.mapperRefViolations().stream().anyMatch(v -> v.contains("FakeTest.java")));
        assertTrue(synthetic.entityDefViolations().stream().anyMatch(v -> v.contains("FakeEntity.java")));
        assertTrue(synthetic.entityDefViolations().stream().anyMatch(v -> v.contains("FakeMapper.java")));
        assertFalse(synthetic.mapperRefViolations().stream().anyMatch(v -> v.startsWith("bory-eam/")),
                "归属模块自身不应被误报：" + synthetic.mapperRefViolations());
        assertFalse(synthetic.entityDefViolations().stream().anyMatch(v -> v.startsWith("bory-eam/")),
                "归属模块自身不应被误报：" + synthetic.entityDefViolations());
    }

    private static void write(Path file, String content) throws IOException
    {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private static ScanResult scan(Path repo) throws IOException
    {
        List<Path> modules;
        try (Stream<Path> stream = Files.list(repo))
        {
            modules = stream.filter(Files::isDirectory)
                    .filter(p -> p.getFileName().toString().startsWith("bory-"))
                    .filter(p -> Files.isDirectory(p.resolve("src/main/java"))
                            || Files.isDirectory(p.resolve("src/test/java")))
                    .sorted()
                    .toList();
        }
        if (modules.isEmpty())
        {
            throw new IllegalStateException("未找到 bory-* 模块：" + repo);
        }
        List<String> mapperRefViolations = new ArrayList<>();
        List<String> entityDefViolations = new ArrayList<>();
        int javaFiles = 0;
        int xmlFiles = 0;
        for (Path module : modules)
        {
            String moduleName = module.getFileName().toString();
            boolean owner = OWNER_MODULE.equals(moduleName);
            for (String sourceSet : List.of("src/main/java", "src/test/java"))
            {
                Path src = module.resolve(sourceSet);
                if (!Files.isDirectory(src))
                {
                    continue;
                }
                List<Path> files;
                try (Stream<Path> stream = Files.walk(src))
                {
                    files = stream.filter(Files::isRegularFile)
                            .filter(p -> p.toString().endsWith(".java"))
                            .sorted()
                            .toList();
                }
                for (Path file : files)
                {
                    javaFiles++;
                    if (owner)
                    {
                        continue;
                    }
                    String rel = normalize(repo.relativize(file));
                    String content = Files.readString(file);
                    if (MAPPER_TOKEN.matcher(content).find())
                    {
                        mapperRefViolations.add(rel
                                + " 引用了 EamEquipmentMapper（应经 IEamEquipmentService 只读端口消费）");
                    }
                    if (TABLE_NAME.matcher(content).find())
                    {
                        entityDefViolations.add(rel
                                + " 声明了 @TableName(\"md_equipment\")（实体仅归 bory-eam）");
                    }
                    if (BASE_MAPPER_EQUIPMENT.matcher(content).find())
                    {
                        entityDefViolations.add(rel
                                + " 声明了 BaseMapper<EamEquipment>（Mapper 仅归 bory-eam）");
                    }
                }
            }
            Path resources = module.resolve("src/main/resources");
            if (Files.isDirectory(resources))
            {
                List<Path> xmls;
                try (Stream<Path> stream = Files.walk(resources))
                {
                    xmls = stream.filter(Files::isRegularFile)
                            .filter(p -> p.toString().endsWith(".xml"))
                            .sorted()
                            .toList();
                }
                for (Path xml : xmls)
                {
                    xmlFiles++;
                    if (owner)
                    {
                        continue;
                    }
                    String rel = normalize(repo.relativize(xml));
                    if (XML_NAMESPACE.matcher(Files.readString(xml)).find())
                    {
                        mapperRefViolations.add(rel
                                + " 声明了 EamEquipmentMapper 的 mapper XML namespace（仅归 bory-eam）");
                    }
                }
            }
        }
        return new ScanResult(modules.size(), javaFiles, xmlFiles, mapperRefViolations, entityDefViolations);
    }

    private static String normalize(Path path)
    {
        return path.toString().replace('\\', '/');
    }

    private static Path repoRoot()
    {
        Path dir = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (int i = 0; i < 5 && dir != null; i++, dir = dir.getParent())
        {
            if (Files.isDirectory(dir.resolve("bory-eam/src/main/java/com/bory/eam")))
            {
                return dir;
            }
            if (Files.isDirectory(dir.resolve("src/main/java/com/bory/eam"))
                    && "bory-eam".equals(dir.getFileName().toString()))
            {
                return dir.getParent();
            }
        }
        throw new IllegalStateException(
                "未找到 bory-eam 源码根（自 " + System.getProperty("user.dir") + " 向上找）");
    }

    private record ScanResult(int modules, int javaFiles, int xmlFiles,
            List<String> mapperRefViolations, List<String> entityDefViolations)
    {
    }
}
