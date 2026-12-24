package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.BlockAttackInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.InnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.bory.framework.plugin.BoryPaginationInnerInterceptor;

/**
 * 全表写操作防护契约（v59 第 4 次提出、v64 收官仍列为未落地项）。
 * <p>
 * MySQL 里 {@code UPDATE t SET c = 'x' AND id = 1} 是合法语句：漏写 WHERE 时条件会被并进
 * SET 表达式，整表被改写且没有任何报错。本用例把"每条 update/delete 必须带 WHERE"固化为构建期门禁，
 * 并锁定 BlockAttack 拦截器确实注册进唯一的插件链。
 */
class FullTableWriteGuardContractTest
{
    private static final Pattern STRING_LITERALS = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern XML_STATEMENT = Pattern.compile("<(update|delete)\\b[^>]*>(.*?)</\\1>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern WHERE_TOKEN = Pattern.compile("\\bwhere\\b", Pattern.CASE_INSENSITIVE);

    @Test
    void interceptorChainRegistersPaginationOptimisticLockAndBlockAttack()
    {
        MybatisPlusInterceptor interceptor = new MybatisPlusConfig().mybatisPlusInterceptor();
        var registered = interceptor.getInterceptors().stream()
                .map(InnerInterceptor::getClass)
                .toList();

        assertTrue(registered.contains(BoryPaginationInnerInterceptor.class), "分页拦截器不得丢失：" + registered);
        assertTrue(registered.contains(OptimisticLockerInnerInterceptor.class), "乐观锁拦截器不得丢失：" + registered);
        assertTrue(registered.contains(BlockAttackInnerInterceptor.class),
                "必须注册 BlockAttackInnerInterceptor，否则漏写 WHERE 的整表 UPDATE/DELETE 静默生效：" + registered);
        assertTrue(registered.indexOf(BlockAttackInnerInterceptor.class) > registered.indexOf(BoryPaginationInnerInterceptor.class),
                "BlockAttack 须排在分页之后（MP 推荐的插件顺序）");
    }

    @Test
    void everyAnnotationSqlStatementHasWhereClause() throws IOException
    {
        List<String> violations = new ArrayList<>();
        for (Path file : javaSources())
        {
            String text = Files.readString(file);
            if (!text.contains("@Update(") && !text.contains("@Delete("))
            {
                continue;
            }
            for (String arguments : annotationArguments(text, "@Update("))
            {
                String sql = joinLiterals(arguments);
                if (!sql.isBlank() && !WHERE_TOKEN.matcher(sql).find())
                {
                    violations.add(relativize(file) + " -> " + abbreviate(sql));
                }
            }
            for (String arguments : annotationArguments(text, "@Delete("))
            {
                String sql = joinLiterals(arguments);
                if (!sql.isBlank() && !WHERE_TOKEN.matcher(sql).find())
                {
                    violations.add(relativize(file) + " -> " + abbreviate(sql));
                }
            }
        }
        assertTrue(violations.isEmpty(), "@Update/@Delete 缺少 WHERE 子句：" + violations);
    }

    @Test
    void everyXmlUpdateOrDeleteStatementHasWhereClause() throws IOException
    {
        List<String> violations = new ArrayList<>();
        List<Path> xmlFiles = new ArrayList<>();
        for (Path module : modules())
        {
            Path mapperDir = module.resolve("src/main/resources/mapper");
            if (!Files.isDirectory(mapperDir))
            {
                continue;
            }
            try (Stream<Path> stream = Files.walk(mapperDir))
            {
                stream.filter(Files::isRegularFile)
                        .filter(path -> path.toString().endsWith(".xml"))
                        .sorted()
                        .forEach(xmlFiles::add);
            }
        }
        assertFalse(xmlFiles.isEmpty(), "未扫描到任何 mapper XML，本用例将空转通过");
        for (Path file : xmlFiles)
        {
            String text = Files.readString(file);
            Matcher statements = XML_STATEMENT.matcher(text);
            while (statements.find())
            {
                String body = statements.group(2);
                if (!WHERE_TOKEN.matcher(stripXmlComments(body)).find())
                {
                    violations.add(relativize(file) + " -> " + abbreviate(body));
                }
            }
        }
        assertTrue(violations.isEmpty(), "mapper XML 的 update/delete 缺少 WHERE 子句：" + violations);
    }

    /** 谓词自证：漏写 WHERE 的语句必须被判为违规，否则上面两条门禁只是空转。 */
    @Test
    void detectorFlagsStatementWithoutWhereAndAcceptsSameShapeWithWhere()
    {
        String broken = "@Update(\"UPDATE gad_arrival_item SET del_flag = '2' \""
                + " + \" AND arrival_id = #{arrivalId} AND del_flag = '0'\")";
        String fixed = "@Update(\"UPDATE gad_arrival_item SET del_flag = '2' \""
                + " + \" WHERE arrival_id = #{arrivalId} AND del_flag = '0'\")";

        List<String> brokenArgs = annotationArguments(broken, "@Update(");
        assertFalse(brokenArgs.isEmpty(), "变异样例未被解析，谓词失效");
        assertFalse(WHERE_TOKEN.matcher(joinLiterals(brokenArgs.get(0))).find(),
                "变异样例竟含 WHERE，谓词判据过宽");

        List<String> fixedArgs = annotationArguments(fixed, "@Update(");
        assertFalse(fixedArgs.isEmpty(), "修正样例未被解析，谓词失效");
        assertTrue(WHERE_TOKEN.matcher(joinLiterals(fixedArgs.get(0))).find(),
                "修正样例应带 WHERE");
    }

    /** 逐个取出 {@code @Update(...)} / {@code @Delete(...)} 的括号内容（引号感知，容忍嵌套括号与跨行拼接）。 */
    private static List<String> annotationArguments(String text, String marker)
    {
        List<String> arguments = new ArrayList<>();
        int from = 0;
        while (true)
        {
            int start = text.indexOf(marker, from);
            if (start < 0)
            {
                return arguments;
            }
            int cursor = start + marker.length();
            int depth = 1;
            boolean inString = false;
            boolean inChar = false;
            StringBuilder body = new StringBuilder();
            while (cursor < text.length() && depth > 0)
            {
                char ch = text.charAt(cursor);
                if (inString)
                {
                    body.append(ch);
                    if (ch == '\\')
                    {
                        if (cursor + 1 < text.length())
                        {
                            body.append(text.charAt(++cursor));
                        }
                    }
                    else if (ch == '"')
                    {
                        inString = false;
                    }
                }
                else if (inChar)
                {
                    body.append(ch);
                    if (ch == '\\')
                    {
                        if (cursor + 1 < text.length())
                        {
                            body.append(text.charAt(++cursor));
                        }
                    }
                    else if (ch == '\'')
                    {
                        inChar = false;
                    }
                }
                else if (ch == '"')
                {
                    inString = true;
                    body.append(ch);
                }
                else if (ch == '\'')
                {
                    inChar = true;
                    body.append(ch);
                }
                else if (ch == '(')
                {
                    depth++;
                    body.append(ch);
                }
                else if (ch == ')')
                {
                    depth--;
                    if (depth > 0)
                    {
                        body.append(ch);
                    }
                }
                else
                {
                    body.append(ch);
                }
                cursor++;
            }
            if (depth != 0)
            {
                return fail("注解括号未闭合：" + marker + " 起于偏移 " + start);
            }
            arguments.add(body.toString());
            from = cursor;
        }
    }

    private static List<Path> javaSources() throws IOException
    {
        List<Path> files = new ArrayList<>();
        for (Path module : modules())
        {
            Path sourceRoot = module.resolve("src/main/java");
            if (!Files.isDirectory(sourceRoot))
            {
                continue;
            }
            try (Stream<Path> stream = Files.walk(sourceRoot))
            {
                stream.filter(Files::isRegularFile)
                        .filter(path -> path.toString().endsWith(".java"))
                        .sorted()
                        .forEach(files::add);
            }
        }
        assertFalse(files.isEmpty(), "未扫描到任何 Mapper 源码，本用例将空转通过");
        return files;
    }

    private static List<Path> modules()
    {
        Path root = locateRepoRoot();
        try (Stream<Path> stream = Files.list(root))
        {
            return stream.filter(Files::isDirectory)
                    .filter(path -> path.getFileName().toString().startsWith("bory-"))
                    .sorted()
                    .toList();
        }
        catch (IOException e)
        {
            return fail("无法列出模块目录：" + root, e);
        }
    }

    private static String joinLiterals(String annotationArguments)
    {
        Matcher literals = STRING_LITERALS.matcher(annotationArguments);
        StringBuilder sql = new StringBuilder();
        while (literals.find())
        {
            sql.append(literals.group(1)).append(' ');
        }
        return sql.toString();
    }

    private static String stripXmlComments(String body)
    {
        return body.replaceAll("<!--.*?-->", " ");
    }

    private static String abbreviate(String text)
    {
        String flat = text.replaceAll("\\s+", " ").trim();
        return flat.length() <= 120 ? flat : flat.substring(0, 120) + "...";
    }

    private static String relativize(Path file)
    {
        return locateRepoRoot().relativize(file).toString();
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
