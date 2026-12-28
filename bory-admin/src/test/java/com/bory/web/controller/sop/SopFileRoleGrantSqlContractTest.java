package com.bory.web.controller.sop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * ESOP 证据上传文件权限授权脚本契约守卫：
 * 仅授予业务级文件权限 7950-7955，管理端 7956-7958 不得随业务角色授予；插入必须幂等且保留只读校验。
 */
class SopFileRoleGrantSqlContractTest
{
    private static final String SQL_PATH = "sql/migration/20261228_esop_file_role_grant.sql";

    @Test
    void grantSqlIsIdempotentAndGrantLimitedToBusinessFileMenus() throws IOException
    {
        String sql = Files.readString(repoRoot().resolve(SQL_PATH));
        String compact = sql.replaceAll("\\s+", " ").replace("( ", "(").replace(" )", ")");

        assertTrue(compact.contains("'mes:esop:evidence:upload'"), "授权需按 ESOP 证据上传权限匹配角色");
        assertTrue(compact.contains("AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = n.menu_id)"),
                "业务角色授权需 NOT EXISTS 幂等守卫");
        assertTrue(compact.contains("SELECT 1, n.menu_id FROM"), "需为超级管理员角色 1 补齐");
        assertTrue(compact.contains("AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = n.menu_id)"),
                "角色 1 补齐需 NOT EXISTS 幂等守卫");
        assertTrue(compact.contains("WHERE EXISTS (SELECT 1 FROM sys_role WHERE role_id = 1)"),
                "角色 1 补齐需确认角色存在");
        assertEquals(2, countOccurrences(sql, "INSERT INTO sys_role_menu"), "仅允许业务角色与角色 1 两条插入");

        int firstInsert = sql.indexOf("INSERT INTO sys_role_menu");
        int firstSemi = sql.indexOf(';', firstInsert);
        String businessGrant = sql.substring(firstInsert, firstSemi).replaceAll("\\s+", " ").replace("( ", "(").replace(" )", ")");
        int secondInsert = sql.indexOf("INSERT INTO sys_role_menu", firstSemi);
        int secondSemi = sql.indexOf(';', secondInsert);
        String adminGrant = sql.substring(secondInsert, secondSemi).replaceAll("\\s+", " ").replace("( ", "(").replace(" )", ")");
        for (int menuId = 7950; menuId <= 7955; menuId++)
        {
            assertTrue(businessGrant.contains("SELECT " + menuId) || businessGrant.contains("SELECT " + menuId + " AS menu_id"),
                    "业务角色授权缺少业务级文件菜单 " + menuId);
            assertTrue(adminGrant.contains("SELECT " + menuId) || adminGrant.contains("SELECT " + menuId + " AS menu_id"),
                    "角色 1 授权缺少业务级文件菜单 " + menuId);
        }
        for (int menuId = 7956; menuId <= 7958; menuId++)
        {
            assertFalse(businessGrant.contains(String.valueOf(menuId)),
                    "管理端文件菜单 " + menuId + " 不得随业务角色授予");
            assertFalse(adminGrant.contains(String.valueOf(menuId)),
                    "管理端文件菜单 " + menuId + " 不属本脚本角色 1 补齐范围");
        }
        String executable = Pattern.compile("(?m)^\\s*--.*$").matcher(sql).replaceAll("");
        String executableCompact = executable.replaceAll("\\s+", " ").replace("( ", "(").replace(" )", ")");
        assertFalse(executableCompact.contains("common:file:admin")
                || executableCompact.contains("common:file:cleanup")
                || executableCompact.contains("common:file:restore"),
                "不得在可执行 SQL 中引用管理端权限");
        assertFalse(executableCompact.contains("UPDATE "), "授权脚本不得包含 UPDATE");
        assertFalse(executableCompact.contains("DELETE "), "授权脚本不得包含可执行 DELETE（回滚仅注释）");
        assertTrue(executableCompact.contains("SELECT rm.role_id, r.role_name, rm.menu_id, m.perms"),
                "末尾需保留只读后置校验");
        assertTrue(executableCompact.contains("WHERE rm.menu_id BETWEEN 7950 AND 7958"),
                "后置校验需覆盖 7950-7958 以核对管理端权限未扩散");
        assertTrue(executableCompact.contains("WHERE m.perms = 'mes:esop:evidence:upload'"),
                "后置校验需输出持有 ESOP 证据上传权限的角色统计");
    }

    private static int countOccurrences(String text, String token)
    {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(token, index)) >= 0)
        {
            count++;
            index += token.length();
        }
        return count;
    }

    private static Path repoRoot()
    {
        Path dir = Paths.get("").toAbsolutePath();
        while (dir != null)
        {
            if (Files.exists(dir.resolve(SQL_PATH)))
            {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException("未找到仓库根目录（" + SQL_PATH + "）");
    }
}
