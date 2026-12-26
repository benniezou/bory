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
 * EAM-00-B B7 依赖切断守护：EAM 不得再源码引用或编译依赖 bory-gad，
 * 公共支持能力统一走 bory-common。
 */
class EamGadDecouplingGuardTest
{
    @Test
    void eamSourcesDoNotReferenceGad() throws IOException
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
                    if (content.contains("com.bory.gad"))
                    {
                        violations.add(repo.relativize(file).toString());
                    }
                }
            }
        }
        assertTrue(violations.isEmpty(),
                "EAM 源码不得再引用 com.bory.gad（应使用 bory-common 端口/支持类）：\n"
                        + String.join("\n", violations));
    }

    @Test
    void eamPomDoesNotDependOnGad() throws IOException
    {
        Path pom = repoRoot().resolve("bory-eam/pom.xml");
        String content = Files.readString(pom);
        assertFalse(content.contains("<artifactId>bory-gad</artifactId>"),
                "bory-eam/pom.xml 不得再声明 bory-gad 依赖");
        assertTrue(content.contains("<artifactId>bory-fms</artifactId>"),
                "EAM 过渡期资产档案读取应显式声明 bory-fms 依赖");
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
