package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.apache.ibatis.type.TypeAliasRegistry;
import org.apache.ibatis.type.TypeException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * START-03-02：com.bory.**.domain 下的类型别名冲突门禁。
 * <p>
 * MyBatis TypeAliasRegistry 以大小写不敏感的 key 注册别名，重复 alias 会在启动期抛
 * TypeException。同名 domain 类必须通过 @Alias 消歧，且任何有效别名不得跨类冲突。
 * </p>
 */
class DomainTypeAliasContractTest
{
    private static final Pattern PACKAGE_PATTERN = Pattern.compile("\\bpackage\\s+([\\w.]+)\\s*;");
    private static final Pattern TYPE_PATTERN = Pattern.compile("\\b(class|enum|record|interface)\\s+([A-Za-z_$][\\w$]*)\\b");
    private static final Pattern ALIAS_PATTERN = Pattern.compile(
            "@(?:[\\w$]+\\.)*Alias\\s*\\(\\s*(?:value\\s*=\\s*)?\"([^\"]*)\"\\s*\\)");
    private static final Pattern CLASS_NAME_PATTERN = Pattern.compile("[A-Za-z_$][\\w$]*(\\.[A-Za-z_$][\\w$]*)*");

    @Test
    void realDomainSourcesHaveNoTypeAliasConflict() throws IOException
    {
        List<DomainSource> sources = scanDomainSources(locateRepoRoot());
        assertTrue(sources.size() >= 1000, "预期扫描到至少 1000 个 domain 源文件，实际 " + sources.size());

        List<String> violations = validate(sources);
        assertTrue(violations.isEmpty(), "domain 类型别名冲突：\n" + String.join("\n", violations));
    }

    @Test
    void gateRejectsDuplicateSimpleNamesWithoutAliases()
    {
        List<String> violations = validate(List.of(
                source("bory-a/.../domain/Job.java", "com.bory.a.domain", "Job", false, null),
                source("bory-b/.../domain/Job.java", "com.bory.b.domain", "Job", false, null)));
        assertFalse(violations.isEmpty(), "未标 @Alias 的同名 domain 类应被门禁拦截");
        assertTrue(String.join("\n", violations).contains("job"), violations.toString());
    }

    @Test
    void gateRejectsCaseInsensitiveAliasCollision()
    {
        List<String> violations = validate(List.of(
                source("a/GadSupplier.java", "com.bory.a.domain", "GadSupplier", false, null),
                source("b/Supplier.java", "com.bory.b.domain", "Supplier", false, "gadsupplier")));
        assertFalse(violations.isEmpty(), "别名与其它类的有效别名（忽略大小写）冲突应被拦截");
    }

    @Test
    void gateRejectsDuplicateAliasValuesOnDifferentClasses()
    {
        List<String> violations = validate(List.of(
                source("a/Alpha.java", "com.bory.a.domain", "Alpha", false, "SharedAlias"),
                source("b/Beta.java", "com.bory.b.domain", "Beta", false, "sharedAlias")));
        assertFalse(violations.isEmpty(), "不同类声明相同 @Alias 值应被拦截");
    }

    @Test
    void gateAllowsSameSimpleNameWhenDisambiguatedByAlias()
    {
        List<DomainSource> allowed = List.of(
                source("bory-hrm/.../Job.java", "com.bory.hrm.position.domain", "Job", false, "HrmJob"),
                source("bory-print/.../Job.java", "com.bory.print.domain", "Job", false, null),
                source("bory-gad/.../Supplier.java", "com.bory.gad.base.supplier.domain", "Supplier", false, "GadSupplier"),
                source("bory-scm/.../Supplier.java", "com.bory.scm.supplier.domain", "Supplier", false, null));
        assertTrue(validate(allowed).isEmpty(), "已通过 @Alias 消歧的同名 domain 类不应被拦截");
    }

    @Test
    void gateIgnoresInterfacesLikeMybatisTypeAliasScan()
    {
        List<DomainSource> sources = List.of(
                source("a/Job.java", "com.bory.a.domain", "Job", true, null),
                source("b/Job.java", "com.bory.b.domain", "Job", false, null));
        assertTrue(validate(sources).isEmpty(), "MyBatis 注册别名时忽略接口，接口不应参与冲突判定");
    }

    @Test
    void scannerDetectsDuplicateDomainClassesInModuleTree(@TempDir Path tempDir) throws IOException
    {
        writeSource(tempDir.resolve("bory-fake-a/src/main/java/com/bory/fake/a/domain/Job.java"),
                "package com.bory.fake.a.domain;\npublic class Job {}\n");
        writeSource(tempDir.resolve("bory-fake-b/src/main/java/com/bory/fake/b/domain/Job.java"),
                "package com.bory.fake.b.domain;\npublic class Job {}\n");

        List<DomainSource> sources = scanDomainSources(tempDir);
        assertEquals(2, sources.size());
        assertFalse(validate(sources).isEmpty(), "源码扫描门禁应拦截重复简单名且未标 @Alias 的 domain 类");
    }

    @Test
    void domainTypeAliasesRegisterWithoutConflictOnClasspath() throws Exception
    {
        List<DomainSource> sources = scanDomainSources(locateRepoRoot());
        int expected = (int) sources.stream().filter(source -> !source.isInterface()).count();

        TypeAliasRegistry registry = new TypeAliasRegistry();
        List<String> conflicts = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        int registered = 0;
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        ClassLoader loader = DomainTypeAliasContractTest.class.getClassLoader();
        for (Resource resource : resolver.getResources("classpath*:com/bory/**/*.class"))
        {
            String url = resource.getURL().toString();
            if (!fromProjectOutput(url))
            {
                continue;
            }
            int index = url.indexOf("com/bory/");
            if (index < 0 || !url.endsWith(".class"))
            {
                continue;
            }
            String className = url.substring(index, url.length() - ".class".length()).replace('/', '.');
            if (!CLASS_NAME_PATTERN.matcher(className).matches() || !visited.add(className))
            {
                continue;
            }
            int dot = className.lastIndexOf('.');
            if (dot < 0 || !isDomainPackage(className.substring(0, dot)))
            {
                continue;
            }
            try
            {
                Class<?> clazz = Class.forName(className, false, loader);
                if (clazz.isAnonymousClass() || clazz.isInterface() || clazz.isMemberClass())
                {
                    continue;
                }
                registry.registerAlias(clazz);
                registered++;
            }
            catch (TypeException e)
            {
                conflicts.add(className + " 别名冲突: " + e.getMessage());
            }
            catch (ClassNotFoundException | LinkageError e)
            {
                conflicts.add(className + " 加载失败: " + e);
            }
        }

        assertTrue(registered >= expected, "预期类路径至少注册 " + expected + " 个 domain 类型别名，实际 " + registered);
        assertTrue(conflicts.isEmpty(), "TypeAliasRegistry 注册别名冲突：\n" + String.join("\n", conflicts));
    }

    // 同一次构建里兄弟模块可能是目录（target/classes）也可能是已打包的 jar（target/xxx.jar!/），两种都是本项目的 class
    private static boolean fromProjectOutput(String url)
    {
        int jarSeparator = url.indexOf("!/");
        String origin = jarSeparator < 0 ? url : url.substring(0, jarSeparator);
        return origin.contains("/target/classes/")
                || origin.contains("/target/") && origin.endsWith(".jar");
    }

    private static List<String> validate(List<DomainSource> sources)
    {
        List<String> violations = new ArrayList<>();
        Map<String, List<DomainSource>> byEffectiveAlias = new LinkedHashMap<>();
        for (DomainSource source : sources)
        {
            if (source.isInterface())
            {
                continue;
            }
            String alias = source.alias();
            if (alias != null && alias.isBlank())
            {
                violations.add(source.file() + " 声明了空 @Alias");
                continue;
            }
            String effective = alias != null ? alias : source.simpleName();
            byEffectiveAlias.computeIfAbsent(effective.toLowerCase(Locale.ROOT), key -> new ArrayList<>())
                    .add(source);
        }
        for (Map.Entry<String, List<DomainSource>> entry : byEffectiveAlias.entrySet())
        {
            if (entry.getValue().size() <= 1)
            {
                continue;
            }
            StringBuilder detail = new StringBuilder();
            for (DomainSource source : entry.getValue())
            {
                if (detail.length() > 0)
                {
                    detail.append(", ");
                }
                String effective = source.alias() != null ? source.alias() : source.simpleName();
                detail.append(source.file()).append(" [").append(effective).append(']');
            }
            violations.add("类型别名冲突 '" + entry.getKey() + "': " + detail);
        }
        return violations;
    }

    private static DomainSource source(String file, String packageName, String simpleName,
            boolean isInterface, String alias)
    {
        return new DomainSource(file, packageName, simpleName, isInterface, alias);
    }

    private static void writeSource(Path path, String content) throws IOException
    {
        Files.createDirectories(path.getParent());
        Files.writeString(path, content);
    }

    private static List<DomainSource> scanDomainSources(Path root) throws IOException
    {
        List<DomainSource> sources = new ArrayList<>();
        List<Path> sourceRoots = new ArrayList<>();
        try (Stream<Path> modules = Files.list(root))
        {
            for (Path module : modules.filter(Files::isDirectory)
                    .filter(path -> path.getFileName().toString().startsWith("bory-"))
                    .sorted()
                    .toList())
            {
                Path sourceRoot = module.resolve("src/main/java");
                if (Files.isDirectory(sourceRoot))
                {
                    sourceRoots.add(sourceRoot);
                }
            }
        }
        for (Path sourceRoot : sourceRoots)
        {
            List<Path> files;
            try (Stream<Path> stream = Files.walk(sourceRoot))
            {
                files = stream.filter(Files::isRegularFile)
                        .filter(path -> path.toString().endsWith(".java"))
                        .sorted()
                        .toList();
            }
            for (Path file : files)
            {
                String fileName = file.getFileName().toString();
                String simpleName = fileName.substring(0, fileName.length() - ".java".length());
                if ("package-info".equals(simpleName) || "module-info".equals(simpleName))
                {
                    continue;
                }
                String content = stripComments(Files.readString(file));
                Matcher packageMatcher = PACKAGE_PATTERN.matcher(content);
                if (!packageMatcher.find())
                {
                    continue;
                }
                String packageName = packageMatcher.group(1);
                if (!isDomainPackage(packageName))
                {
                    continue;
                }
                Matcher typeMatcher = TYPE_PATTERN.matcher(content);
                String kind = null;
                while (typeMatcher.find())
                {
                    if (simpleName.equals(typeMatcher.group(2)))
                    {
                        kind = typeMatcher.group(1);
                        break;
                    }
                }
                if (kind == null)
                {
                    continue;
                }
                Matcher aliasMatcher = ALIAS_PATTERN.matcher(content);
                String alias = aliasMatcher.find() ? aliasMatcher.group(1) : null;
                sources.add(new DomainSource(root.relativize(file).toString(), packageName, simpleName,
                        "interface".equals(kind), alias));
            }
        }
        return sources;
    }

    private static boolean isDomainPackage(String packageName)
    {
        if (!packageName.startsWith("com.bory.") && !"com.bory".equals(packageName))
        {
            return false;
        }
        for (String segment : packageName.split("\\."))
        {
            if ("domain".equals(segment))
            {
                return true;
            }
        }
        return false;
    }

    private static String stripComments(String source)
    {
        StringBuilder out = new StringBuilder(source.length());
        boolean inLineComment = false;
        boolean inBlockComment = false;
        boolean inString = false;
        boolean inChar = false;
        for (int i = 0; i < source.length(); i++)
        {
            char c = source.charAt(i);
            char next = i + 1 < source.length() ? source.charAt(i + 1) : '\0';
            if (inLineComment)
            {
                if (c == '\n')
                {
                    inLineComment = false;
                    out.append(c);
                }
                continue;
            }
            if (inBlockComment)
            {
                if (c == '*' && next == '/')
                {
                    inBlockComment = false;
                    i++;
                }
                continue;
            }
            if (inString)
            {
                out.append(c);
                if (c == '\\' && i + 1 < source.length())
                {
                    out.append(source.charAt(++i));
                }
                else if (c == '"')
                {
                    inString = false;
                }
                continue;
            }
            if (inChar)
            {
                out.append(c);
                if (c == '\\' && i + 1 < source.length())
                {
                    out.append(source.charAt(++i));
                }
                else if (c == '\'')
                {
                    inChar = false;
                }
                continue;
            }
            if (c == '/' && next == '/')
            {
                inLineComment = true;
                i++;
                continue;
            }
            if (c == '/' && next == '*')
            {
                inBlockComment = true;
                i++;
                continue;
            }
            if (c == '"')
            {
                inString = true;
                out.append(c);
                continue;
            }
            if (c == '\'')
            {
                inChar = true;
                out.append(c);
                continue;
            }
            out.append(c);
        }
        return out.toString();
    }

    private static Path locateRepoRoot()
    {
        Path current = Path.of("").toAbsolutePath();
        while (current != null)
        {
            if (Files.isDirectory(current.resolve("bory-dms"))
                    && Files.isRegularFile(current.resolve("pom.xml")))
            {
                return current;
            }
            current = current.getParent();
        }
        return org.junit.jupiter.api.Assertions.fail("未找到 BORY 仓库根目录");
    }

    private record DomainSource(String file, String packageName, String simpleName,
            boolean isInterface, String alias)
    {
    }
}
