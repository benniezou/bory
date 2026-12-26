package com.bory.eam;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * EAM 公共依赖切断守护：EAM 不得再源码引用或编译依赖 bory-gad / bory-fms，
 * 公共支持能力与跨模块资产档案统一走 bory-common 端口/支持类。
 */
class EamGadDecouplingGuardTest
{
    @Test
    void eamSourcesDoNotReferenceLegacyModules() throws IOException
    {
        Path repo = repoRoot();
        List<String> violations = new ArrayList<>();
        for (String sourceSet : List.of("src/main/java", "src/test/java"))
        {
            Path src = repo.resolve("bory-eam").resolve(sourceSet);
            if (!Files.isDirectory(src))
            {
                continue;
            }
            try (Stream<Path> stream = Files.walk(src))
            {
                for (Path file : stream.filter(Files::isRegularFile)
                        .filter(p -> p.toString().endsWith(".java")).sorted().toList())
                {
                    if ("EamGadDecouplingGuardTest.java".equals(file.getFileName().toString()))
                    {
                        continue;
                    }
                    String content = Files.readString(file);
                    if (content.contains("com.bory.gad") || content.contains("com.bory.fms"))
                    {
                        violations.add(repo.relativize(file).toString());
                    }
                }
            }
        }
        assertTrue(violations.isEmpty(),
                "EAM 源码不得再引用 com.bory.gad / com.bory.fms（应使用 bory-common 端口/支持类）：\n"
                        + String.join("\n", violations));
    }

    @Test
    void eamPomDoesNotDependOnLegacyModules() throws IOException
    {
        Path pom = repoRoot().resolve("bory-eam/pom.xml");
        String content = Files.readString(pom);
        assertFalse(content.contains("<artifactId>bory-gad</artifactId>"),
                "bory-eam/pom.xml 不得再声明 bory-gad 依赖");
        assertFalse(content.contains("<artifactId>bory-fms</artifactId>"),
                "bory-eam/pom.xml 不得再声明 bory-fms 依赖（资产档案已端口化）");
    }

    @Test
    void eamDoesNotDependOnPlmMaterialDirectly() throws IOException
    {
        Path repo = repoRoot();
        List<String> violations = new ArrayList<>();
        for (String sourceSet : List.of("src/main/java", "src/test/java"))
        {
            Path src = repo.resolve("bory-eam").resolve(sourceSet);
            if (!Files.isDirectory(src))
            {
                continue;
            }
            try (Stream<Path> stream = Files.walk(src))
            {
                for (Path file : stream.filter(Files::isRegularFile)
                        .filter(p -> p.toString().endsWith(".java")).sorted().toList())
                {
                    if ("EamGadDecouplingGuardTest.java".equals(file.getFileName().toString()))
                    {
                        continue;
                    }
                    if (Files.readString(file).contains("com.bory.material"))
                    {
                        violations.add(repo.relativize(file).toString());
                    }
                }
            }
        }
        assertTrue(violations.isEmpty(),
                "EAM 源码不得直引 com.bory.material（应走 bory-common MaterialRefQueryPort）：\n"
                        + String.join("\n", violations));
        String pom = Files.readString(repo.resolve("bory-eam/pom.xml"));
        assertFalse(pom.contains("<artifactId>bory-plm</artifactId>"),
                "bory-eam/pom.xml 不得再声明 bory-plm 依赖（物料改走 MaterialRefQueryPort）");
    }

    @Test
    void eamFrontendStaysInEamNamespace() throws IOException
    {
        Path repo = repoRoot();
        Path ui = repo.resolve("bory-ui/src");
        List<String> legacyDirs = List.of(
                "views/gad/eam", "api/gad/eam", "types/gad/eam", "types/api/gad/eam");
        for (String legacyDir : legacyDirs)
        {
            assertFalse(Files.exists(ui.resolve(legacyDir)),
                    "EAM 前端旧命名域目录应已迁至 eam：" + legacyDir);
        }
        List<String> requiredDirs = List.of(
                "views/eam/equipment", "views/eam/insp", "views/eam/maint", "views/eam/overview",
                "api/eam/equipment", "api/eam/insp", "api/eam/overview", "types/eam/insp");
        for (String requiredDir : requiredDirs)
        {
            assertTrue(Files.isDirectory(ui.resolve(requiredDir)),
                    "缺少 EAM 前端目录：" + requiredDir);
        }
        List<String> violations = new ArrayList<>();
        try (Stream<Path> stream = Files.walk(ui))
        {
            for (Path file : stream.filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".ts")
                            || p.toString().endsWith(".vue")
                            || p.toString().endsWith(".js"))
                    .sorted().toList())
            {
                String content = Files.readString(file);
                if (content.contains("gad/eam")
                        || content.contains("gad/insp")
                        || content.contains("gad:insp:")
                        || content.contains("gad:eam:maint:"))
                {
                    violations.add(repo.relativize(file).toString());
                }
            }
        }
        assertTrue(violations.isEmpty(),
                "EAM 前端不得残留 gad/eam、gad/insp 或 gad:insp:/gad:eam:maint: 权限串：\n"
                        + String.join("\n", violations));
    }

    private Path repoRoot()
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
}
