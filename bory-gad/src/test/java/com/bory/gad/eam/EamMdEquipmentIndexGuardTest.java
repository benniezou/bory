package com.bory.gad.eam;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * 唯一索引名在「代码里写的字面量」与「建表脚本」之间必须同源。
 * <p>
 * {@code EamEquipmentServiceImpl} 靠 {@code e.getMessage().contains("uk_...")} 区分两种重复键，
 * 而 {@code AssetScrapEquipmentListener} 的注释也断言了同一个约束。名字写错不会报错，只会让
 * 分支恒定落到 else —— 第八轮实测两处各错一次（{@code uk_equip_asset_active} 是旧表 eam_equipment
 * 的索引名，切换后新表已不叫这个）。
 * </p>
 * <p>
 * 判据刻意按**表**归因，而不是「这个名字在 sql/ 里出现过吗」：{@code uk_equip_asset_active}
 * 在 {@code sql/aerps.sql} 里真有声明（属于 eam_equipment），全域搜索会让这个错名照样通过，
 * 守卫就成了摆设。反向守护：把代码里的名字改回 {@code uk_equip_asset_active} 会红；
 * 把 {@code CREATE TABLE md_equipment} 里的 UNIQUE KEY 删掉或改名也会红。
 * </p>
 *
 * @author bory
 */
class EamMdEquipmentIndexGuardTest
{
    /** 建表脚本相对模块目录的位置（surefire 的工作目录是模块 basedir） */
    private static final String DDL_DIR = "sql/equipment_v11";

    /** 引用 md_equipment 唯一索引的代码文件（写路径 + 报废监听） */
    private static final List<String> CODE_FILES = List.of(
            "bory-gad/src/main/java/com/bory/gad/eam/service/impl/EamEquipmentServiceImpl.java",
            "bory-gad/src/main/java/com/bory/gad/eam/listener/AssetScrapEquipmentListener.java");

    @Test
    void mdEquipmentUniqueIndexesNamedInCodeAreTheOnesDeclaredInDdl() throws IOException
    {
        Path repo = repoRoot();
        Set<String> declared = declaredIndexes(repo.resolve(DDL_DIR), "md_equipment");
        // 解析本身要成立，否则下面的一切断言都是空集通过
        assertTrue(declared.containsAll(Set.of("uk_equipment_asset_active", "uk_equipment_code_active")),
                "建表脚本解析结果异常，实际=" + declared);

        // 旧表名字必须不在新表声明里 —— 这条为假说明归因写宽了（例如把 sql/aerps.sql 也算进来）
        assertFalse(declared.contains("uk_equip_asset_active"),
                "uk_equip_asset_active 属于旧表 eam_equipment，不该被算进 md_equipment");

        Set<String> referenced = new LinkedHashSet<>();
        for (String rel : CODE_FILES)
        {
            referenced.addAll(tokens(repo.resolve(rel)));
        }
        assertFalse(referenced.isEmpty(), "代码里一个 uk_ 都没扫到，说明扫描路径或正则失效");
        for (String name : referenced)
        {
            assertTrue(declared.contains(name),
                    name + " 不是 md_equipment 上声明的唯一索引（脚本里是 " + declared + "）");
        }
    }

    /** 从模块目录往上找含 sql/equipment_v11 的目录，避免依赖 mvn 的调用位置 */
    private Path repoRoot()
    {
        Path dir = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (int i = 0; i < 4 && dir != null; i++, dir = dir.getParent())
        {
            if (Files.isDirectory(dir.resolve(DDL_DIR)))
            {
                return dir;
            }
        }
        throw new IllegalStateException("未找到 " + DDL_DIR + "（自 " + System.getProperty("user.dir") + " 向上找）");
    }

    /**
     * 取 {@code CREATE TABLE <table> ( ... )} 块内的 UNIQUE KEY 名。
     * 只认 CREATE TABLE 块，ALTER 拼出来的动态 SQL 串（如 05 的 idx_equipment_asset_code）不在断言范围。
     */
    private Set<String> declaredIndexes(Path ddlDir, String table) throws IOException
    {
        Set<String> names = new LinkedHashSet<>();
        Pattern block = Pattern.compile("CREATE\\s+TABLE\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?`?" + table + "`?\\s*\\((.*?)\\n\\s*\\)\\s*ENGINE",
                Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
        Pattern unique = Pattern.compile("UNIQUE\\s+(?:KEY|INDEX)\\s+`?([A-Za-z0-9_]+)`?");
        try (Stream<Path> files = Files.list(ddlDir))
        {
            for (Path p : files.filter(f -> f.getFileName().toString().endsWith(".sql")).toList())
            {
                String sql = Files.readString(p);
                Matcher blocks = block.matcher(sql);
                while (blocks.find())
                {
                    Matcher u = unique.matcher(blocks.group(1));
                    while (u.find())
                    {
                        names.add(u.group(1));
                    }
                }
            }
        }
        return names;
    }

    private Set<String> tokens(Path javaFile) throws IOException
    {
        Set<String> found = new LinkedHashSet<>();
        Matcher m = Pattern.compile("\\b(uk_[A-Za-z0-9_]+)\\b").matcher(Files.readString(javaFile));
        while (m.find())
        {
            found.add(m.group(1));
        }
        return found;
    }
}
