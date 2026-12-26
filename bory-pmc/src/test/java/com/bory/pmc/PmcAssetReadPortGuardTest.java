package com.bory.pmc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * EAM-07 U13 静态守护：PMC 委外链不得直读资产 Mapper/实体，
 * 建档资产快照统一经 bory-common 只读端口 AssetRefQueryPort。
 */
class PmcAssetReadPortGuardTest
{
    private static final Pattern ASSET_DIRECT_IMPORT = Pattern.compile(
            "^\\s*import\\s+(?:static\\s+)?(com\\.bory\\.(?:fms|gad)\\.asset\\.(?:mapper|domain)\\.[A-Za-z0-9_.]+);",
            Pattern.MULTILINE);

    @Test
    void pmcProductionCodeDoesNotImportAssetMappersOrEntities() throws IOException
    {
        Path src = repoRoot().resolve("bory-pmc/src/main/java");
        assertTrue(Files.isDirectory(src), "未找到 bory-pmc 生产源码：" + src);
        List<String> violations = new ArrayList<>();
        try (Stream<Path> stream = Files.walk(src))
        {
            for (Path file : stream.filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java")).sorted().toList())
            {
                Matcher matcher = ASSET_DIRECT_IMPORT.matcher(Files.readString(file));
                while (matcher.find())
                {
                    violations.add(repoRoot().relativize(file) + " -> " + matcher.group(1));
                }
            }
        }
        assertTrue(violations.isEmpty(),
                "PMC 生产代码不得直读资产 Mapper/实体，应改走 AssetRefQueryPort：\n"
                        + String.join("\n", violations));
    }

    @Test
    void outsourceOrderServiceReadsAssetsViaPort() throws IOException
    {
        Path service = repoRoot().resolve(
                "bory-pmc/src/main/java/com/bory/outsource/service/impl/OutsourceOrderServiceImpl.java");
        String content = Files.readString(service);
        assertFalse(content.contains("AssetInfoMapper"), "OutsourceOrderServiceImpl 不得再注入 AssetInfoMapper");
        assertFalse(content.contains("com.bory.fms.asset"), "OutsourceOrderServiceImpl 不得直引 FMS 资产包");
        assertTrue(content.contains("import com.bory.common.port.AssetRefQueryPort;"),
                "OutsourceOrderServiceImpl 应经 AssetRefQueryPort 读取资产快照");
        assertTrue(content.contains("private AssetRefQueryPort assetRefQueryPort;"),
                "OutsourceOrderServiceImpl 缺少 AssetRefQueryPort 字段");
    }

    private Path repoRoot()
    {
        Path dir = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (int i = 0; i < 5 && dir != null; i++, dir = dir.getParent())
        {
            if (Files.isDirectory(dir.resolve("bory-pmc/src/main/java/com/bory/outsource")))
            {
                return dir;
            }
            if (Files.isDirectory(dir.resolve("src/main/java/com/bory/outsource"))
                    && "bory-pmc".equals(dir.getFileName().toString()))
            {
                return dir.getParent();
            }
        }
        throw new IllegalStateException(
                "未找到 bory-pmc 源码根（自 " + System.getProperty("user.dir") + " 向上找）");
    }
}
