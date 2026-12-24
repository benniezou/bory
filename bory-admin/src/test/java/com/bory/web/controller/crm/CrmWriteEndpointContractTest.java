package com.bory.web.controller.crm;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * C-15 漏口收口（v35 CUS-003 补记）：CRM 客户域**整片**写端点必须挂 {@code @RepeatSubmit}。
 * <p>
 * 判据来源：2026-12-24 复查发现 {@code CrmCustomerController}（{@code /crm/customer}，在库且
 * bory-erp-ui 实调）不在 {@code CustomerWriteEndpointContractTest} 的点名清单里，7 个写端点只有
 * {@code add} 挂了注解。根因是"守卫清单靠手写类名"，同域新增 controller 与位于二级子包的
 * {@code controller/customer/{info,contract}} 都会静默漏出。本用例改为**按目录递归扫源码**，
 * 覆盖面由文件系统决定，不再有点名清单可漏。
 * </p>
 * <p>
 * 与 {@code CustomerWriteEndpointContractTest} 的分工：那边用反射逐个校验注解语义（5000ms 窗口、
 * 提示语）且只覆盖 customer 包；这边负责"有没有覆盖全"，两条谓词各自独立变红。
 * </p>
 */
class CrmWriteEndpointContractTest
{
    /** 参与扫描的 controller 根（递归含子包） */
    private static final List<String> SCAN_DIRS = List.of("crm", "customer");

    /** 形式上是 POST/PUT 但只导出模板、不改业务状态的方法：相对 controller 根的类名#方法名 */
    private static final Set<String> READ_SIDE_WRITES = Set.of(
            "customer/info/CustomerController#export",
            "customer/contract/CustomerContractController#importTemplate");

    /** 全域写端点下限：2026-12-24 实测 79（crm 与 customer 两个包，15 个 controller）。低于此值说明采集范围塌了 */
    private static final int MIN_WRITE_ENDPOINTS = 70;

    private static final Pattern WRITE_MAPPING = Pattern.compile("^\\s*@(Post|Put|Delete)Mapping\\b");
    private static final Pattern GET_MAPPING = Pattern.compile("^\\s*@GetMapping\\b");
    private static final Pattern REPEAT_SUBMIT = Pattern.compile("^\\s*@RepeatSubmit\\b");
    private static final Pattern METHOD_SIGNATURE = Pattern.compile("^\\s{4}(public|private|protected)\\s");
    private static final Pattern METHOD_NAME = Pattern.compile("\\s(\\w+)\\s*\\(");

    @Test
    void everyCrmWriteEndpointGuardsRepeatSubmission() throws IOException
    {
        int scanned = 0;
        List<String> violations = new ArrayList<>();
        for (Path source : controllerSources())
        {
            String owner = controllerRoot().relativize(source).toString().replace('\\', '/').replace(".java", "");
            boolean pendingWrite = false;
            boolean hasGuard = false;
            String pendingMapping = "";
            for (String line : Files.readAllLines(source))
            {
                if (METHOD_SIGNATURE.matcher(line).find())
                {
                    if (pendingWrite)
                    {
                        scanned++;
                        String name = owner + "#" + methodName(line);
                        if (!hasGuard && !READ_SIDE_WRITES.contains(name))
                        {
                            violations.add(name + " (" + pendingMapping.trim() + ")");
                        }
                    }
                    pendingWrite = false;
                    hasGuard = false;
                    pendingMapping = "";
                }
                if (WRITE_MAPPING.matcher(line).find())
                {
                    pendingWrite = true;
                    pendingMapping = line;
                }
                if (GET_MAPPING.matcher(line).find())
                {
                    pendingWrite = false;
                }
                if (REPEAT_SUBMIT.matcher(line).find())
                {
                    hasGuard = true;
                }
            }
        }
        assertTrue(violations.isEmpty(), "以下写端点缺 @RepeatSubmit 防重复提交：" + violations);
        assertTrue(scanned >= MIN_WRITE_ENDPOINTS,
                "仅识别到 " + scanned + " 个写端点（下限 " + MIN_WRITE_ENDPOINTS + "），采集范围异常，本用例将空转通过");
    }

    /**
     * 本批 17 条补挂的注解必须走默认口径：{@code interval=5000}、提示语含「重复提交」。
     * 一旦有人写成 {@code @RepeatSubmit(interval = 0)} 之类，防重即形同关闭。
     */
    @Test
    void repeatSubmitIsAlwaysUsedWithDefaults() throws IOException
    {
        for (Path source : controllerSources())
        {
            List<String> lines = Files.readAllLines(source);
            for (int i = 0; i < lines.size(); i++)
            {
                String line = lines.get(i).trim();
                if (line.startsWith("@RepeatSubmit("))
                {
                    fail(controllerRoot().relativize(source) + ":" + (i + 1)
                            + " 显式改写了防重参数，须与 CustomerWriteEndpointContractTest 的 5000ms 口径对齐：" + line);
                }
            }
        }
    }

    private static List<Path> controllerSources() throws IOException
    {
        List<Path> files = new ArrayList<>();
        for (String dir : SCAN_DIRS)
        {
            Path base = controllerRoot().resolve(dir);
            assertTrue(Files.isDirectory(base), "controller 目录不存在，守卫范围已失效：" + base);
            try (var stream = Files.walk(base))
            {
                stream.filter(p -> p.getFileName().toString().endsWith("Controller.java"))
                        .sorted()
                        .forEach(files::add);
            }
        }
        assertTrue(files.size() >= 10, "只扫到 " + files.size() + " 个 controller，采集范围异常");
        return files;
    }

    private static String methodName(String signature)
    {
        Matcher matcher = METHOD_NAME.matcher(signature);
        assertNotNull(matcher.find(), "无法解析方法名：" + signature);
        return matcher.group(1);
    }

    private static Path controllerRoot()
    {
        return repoRoot().resolve("bory-admin/src/main/java/com/bory/web/controller");
    }

    private static Path repoRoot()
    {
        Path current = Path.of("").toAbsolutePath();
        while (current != null)
        {
            if (Files.isDirectory(current.resolve("bory-admin/src/main/java/com/bory/web/controller"))
                    && Files.isRegularFile(current.resolve("pom.xml")))
            {
                return current;
            }
            current = current.getParent();
        }
        return fail("未找到 BORY 仓库根目录");
    }
}
