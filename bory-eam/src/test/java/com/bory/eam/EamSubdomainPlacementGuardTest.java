package com.bory.eam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * EAM-05 子域落位守护：com.bory.eam 根包下不再散落 domain/mapper/service 旧包，
 * 新子域统一归口 equipment/repair/calibration/overview。
 * <p>
 * 反向守护：把任一旧根包类搬回 com.bory.eam.{domain,mapper,service} 会红；
 * 跨模块生产代码重新直接 import EAM Mapper（绕过只读 Service 端口）也会红。
 * </p>
 *
 * @author bory
 */
class EamSubdomainPlacementGuardTest
{
    private static final Set<String> REQUIRED_SUBDOMAINS =
            Set.of("equipment", "repair", "calibration", "overview");

    private static final Set<String> LEGACY_ROOT_PACKAGES = Set.of(
            "com.bory.eam",
            "com.bory.eam.domain",
            "com.bory.eam.domain.dto",
            "com.bory.eam.domain.vo",
            "com.bory.eam.mapper",
            "com.bory.eam.service",
            "com.bory.eam.service.impl");

    private static final List<String> CROSS_MODULES = List.of(
            "bory-admin", "bory-mes", "bory-erp", "bory-fms",
            "bory-qms", "bory-gad", "bory-system", "bory-common");

    @Test
    void legacyRootPackagesHaveNoSourceFiles() throws IOException
    {
        Path eamPackageRoot = eamPackageRoot();
        List<Path> javaFiles = javaFiles(eamPackageRoot);
        assertFalse(javaFiles.isEmpty(), "未扫描到 EAM 源码，路径解析失效：" + eamPackageRoot);

        Path sourceRoot = eamPackageRoot.getParent().getParent().getParent();
        for (Path file : javaFiles)
        {
            String pkg = packageOf(file);
            assertFalse(LEGACY_ROOT_PACKAGES.contains(pkg),
                    "旧根包仍有散件（应落位到 equipment/repair/calibration/overview）："
                            + eamPackageRoot.relativize(file) + " -> " + pkg);
            assertEquals(expectedPackage(sourceRoot, file), pkg,
                    "包声明与目录路径不一致：" + eamPackageRoot.relativize(file));
        }

        for (String legacyDir : List.of("domain", "mapper", "service"))
        {
            assertFalse(Files.exists(eamPackageRoot.resolve(legacyDir)),
                    "旧根包目录仍存在：" + legacyDir);
        }
    }

    @Test
    void requiredSubdomainsArePopulated() throws IOException
    {
        Path eamPackageRoot = eamPackageRoot();
        for (String subdomain : REQUIRED_SUBDOMAINS)
        {
            Path dir = eamPackageRoot.resolve(subdomain);
            assertTrue(Files.isDirectory(dir), "缺少子域目录：" + subdomain);
            List<Path> files = javaFiles(dir);
            assertFalse(files.isEmpty(), "子域目录为空：" + subdomain);
            for (Path file : files)
            {
                String pkg = packageOf(file);
                assertTrue(pkg.equals("com.bory.eam." + subdomain)
                                || pkg.startsWith("com.bory.eam." + subdomain + "."),
                        subdomain + " 子域下包名越界：" + eamPackageRoot.relativize(file)
                                + " -> " + pkg);
            }
        }
    }

    @Test
    void crossModuleProductionCodeDoesNotImportEamMappers() throws IOException
    {
        Path repo = repoRoot();
        List<String> violations = new ArrayList<>();
        Pattern importPattern = Pattern.compile(
                "^\\s*import\\s+(com\\.bory\\.eam\\.[A-Za-z0-9_.]+\\.mapper\\.[A-Za-z0-9_]+);",
                Pattern.MULTILINE);
        for (String module : CROSS_MODULES)
        {
            Path src = repo.resolve(module).resolve("src/main/java");
            if (!Files.isDirectory(src))
            {
                continue;
            }
            for (Path file : javaFiles(src))
            {
                Matcher m = importPattern.matcher(Files.readString(file));
                while (m.find())
                {
                    violations.add(repo.relativize(file) + " -> " + m.group(1));
                }
            }
        }
        assertTrue(violations.isEmpty(),
                "跨模块生产代码不得直接依赖 EAM Mapper，应改走只读 Service 端口：\n"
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

    private Path eamPackageRoot()
    {
        return repoRoot().resolve("bory-eam/src/main/java/com/bory/eam");
    }

    private List<Path> javaFiles(Path dir) throws IOException
    {
        try (Stream<Path> stream = Files.walk(dir))
        {
            return stream.filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java"))
                    .sorted()
                    .toList();
        }
    }

    private String packageOf(Path javaFile) throws IOException
    {
        Matcher m = Pattern.compile("^package\\s+([A-Za-z0-9_.]+);", Pattern.MULTILINE)
                .matcher(Files.readString(javaFile));
        if (!m.find())
        {
            throw new IllegalStateException("缺少 package 声明：" + javaFile);
        }
        return m.group(1);
    }

    private String expectedPackage(Path sourceRoot, Path javaFile)
    {
        String relative = sourceRoot.relativize(javaFile).toString().replace('\\', '/');
        int slash = relative.lastIndexOf('/');
        String dir = slash < 0 ? "" : relative.substring(0, slash);
        return dir.replace('/', '.');
    }
}
