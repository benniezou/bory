package com.bory.dataproc.support;

/**
 * 组织域受控写入目标判定：hr_org 只允许经组织域网关同步，禁止通用 JDBC 直写。
 */
public final class OrgSyncTargets
{
    public static final String HR_ORG_TABLE = "hr_org";

    private OrgSyncTargets()
    {
    }

    public static boolean isManaged(String table)
    {
        if (table == null)
        {
            return false;
        }
        String t = table.trim();
        int dot = t.lastIndexOf('.');
        if (dot >= 0)
        {
            t = t.substring(dot + 1).trim();
        }
        if (t.length() >= 2 && ((t.startsWith("`") && t.endsWith("`")) || (t.startsWith("\"") && t.endsWith("\""))))
        {
            t = t.substring(1, t.length() - 1).trim();
        }
        return HR_ORG_TABLE.equalsIgnoreCase(t);
    }
}
