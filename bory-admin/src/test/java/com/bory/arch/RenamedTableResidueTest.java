package com.bory.arch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * 已改名/已删表的残留引用门禁（M-04/M-05 清点时实测到的缺陷类）。
 * <p>
 * 迁移把 {@code site} 系表重命名为 {@code gad_site} 系（{@code 20261220_gad_site_prefix_drop_coords.sql}，
 * 正式库登记 APPLIED），但 {@code bory-pmc} 的三处 mapper SQL 仍打旧名——正式库直接 ERROR 1146，
 * 而本地克隆库还是旧结构，所以测试与开发机都看不见。本用例把"旧名不得再出现在 SQL 里"固化成断言。
 * </p>
 */
class RenamedTableResidueTest
{
    /** 迁移后的旧表名 -> 新表名（来源：sql/migration 中已 APPLIED 的 RENAME/DROP 脚本）。 */
    private static final Map<String, String> RENAMED = Map.of(
            "site", "gad_site",
            "site_usage", "gad_site_usage",
            "site_change_log", "gad_site_change_log");

    /** 已 DROP 的表，出现即为悬空引用。 */
    private static final List<String> DROPPED = List.of("gad_office_site", "gad_office_site_history");

    /** 只认"表位置"上的旧名：FROM/JOIN/UPDATE/INTO 之后的独立词，`gad_site` 因下划线是词字符而不会命中。 */
    private static Pattern tableRef(String table)
    {
        return Pattern.compile("\\b(?:from|join|update|into)\\s+`?" + table + "`?\\b", Pattern.CASE_INSENSITIVE);
    }

    @Test
    void predicateCatchesOldNameAndIgnoresNewName()
    {
        assertTrue(tableRef("site").matcher("select id from site where del_flag = '0'").find());
        assertTrue(tableRef("site").matcher("left join\n  `site` s on s.id = t.site_id").find());
        assertFalse(tableRef("site").matcher("select id from gad_site where del_flag = '0'").find(),
                "gad_site 里的 site 不是独立词，不得误判");
        assertFalse(tableRef("site").matcher("select site_code, primary_usage from t").find(),
                "列名不得误判");
    }

    @Test
    void noSqlStillTargetsRenamedOrDroppedTable() throws IOException
    {
        Path root = locateRepoRoot();
        List<String> hits = new ArrayList<>();
        int scanned = 0;
        for (Path module : modules(root))
        {
            List<Path> files = new ArrayList<>();
            Path resources = module.resolve("src/main/resources");
            if (Files.isDirectory(resources))
            {
                try (Stream<Path> stream = Files.walk(resources))
                {
                    stream.filter(path -> path.toString().endsWith(".xml")).forEach(files::add);
                }
            }
            Path java = module.resolve("src/main/java");
            if (Files.isDirectory(java))
            {
                try (Stream<Path> stream = Files.walk(java))
                {
                    stream.filter(path -> path.toString().endsWith(".java")).forEach(files::add);
                }
            }
            for (Path file : files)
            {
                scanned++;
                List<String> lines;
                try
                {
                    lines = Files.readAllLines(file);
                }
                catch (IOException e)
                {
                    continue;
                }
                for (int i = 0; i < lines.size(); i++)
                {
                    for (Map.Entry<String, String> rename : RENAMED.entrySet())
                    {
                        if (tableRef(rename.getKey()).matcher(lines.get(i)).find())
                        {
                            hits.add(root.relativize(file) + ":" + (i + 1) + " 仍用 " + rename.getKey()
                                    + "，应为 " + rename.getValue());
                        }
                    }
                    for (String dropped : DROPPED)
                    {
                        if (tableRef(dropped).matcher(lines.get(i)).find())
                        {
                            hits.add(root.relativize(file) + ":" + (i + 1) + " 引用已 DROP 的表 " + dropped);
                        }
                    }
                }
            }
        }
        assertTrue(scanned > 1500, "仅扫描到 " + scanned + " 个文件，采集范围异常，本用例将空转通过");
        assertEquals(List.of(), hits, "改名/删表后的残留 SQL：\n  " + String.join("\n  ", hits));
    }

    private static List<Path> modules(Path root) throws IOException
    {
        try (Stream<Path> stream = Files.list(root))
        {
            return stream.filter(Files::isDirectory)
                    .filter(path -> path.getFileName().toString().startsWith("bory-"))
                    .filter(path -> Files.isDirectory(path.resolve("src/main")))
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
