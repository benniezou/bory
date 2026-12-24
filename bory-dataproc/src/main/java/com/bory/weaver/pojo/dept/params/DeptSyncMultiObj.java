package com.bory.weaver.pojo.dept.params;

import java.io.Serializable;
import java.util.Map;

/**
 * E10 同步部门-多语言对象：name / fullname 按语言ID映射取值，如 {"7":"中文","8":"En"}。
 */
public class DeptSyncMultiObj implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 部门名称多语言（键为语言ID：7 中文、8 英文） */
    private Map<String, String> name;
    /** 部门全称多语言 */
    private Map<String, String> fullname;

    public Map<String, String> getName()
    {
        return name;
    }

    public void setName(Map<String, String> name)
    {
        this.name = name;
    }

    public Map<String, String> getFullname()
    {
        return fullname;
    }

    public void setFullname(Map<String, String> fullname)
    {
        this.fullname = fullname;
    }
}
