package com.bory.weaver.pojo.dept.params;

import java.io.Serializable;
import java.util.Map;

/**
 * E10 同步部门-部门对象（syncDepartment 的 data[] 元素）。
 *
 * <p>字段含义对齐官方文档：name 必填；parent 必填（上级组织，分部或部门，取值口径由 E10
 * 「字段校验规则-组织规则」决定，例如规则是编号则传编号）；id 仅在组织规则为 id 且修改部门时传；
 * status 1 启用 / 0 禁用；multiObj 为多语言（键为语言ID，如 7 中文、8 英文）。</p>
 */
public class DeptSyncData implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 部门名称（必填） */
    private String name;
    /** 部门全称 */
    private String fullname;
    /** 部门编号 */
    private String code;
    /** 上级组织（分部或部门，必填） */
    private String parent;
    /** 协办人（人员取值口径按字段校验规则-人员规则） */
    private String coadjutant;
    /** 是否启用：1 启用，0 禁用 */
    private String status;
    /** 主键（组织规则为 id 时，修改部门需要提供） */
    private String id;
    /** 备注 */
    private String description;
    /** 显示顺序 */
    private Integer disporder;
    /** 部门自定义字段：键为 fieldId，值为 [k,v] 结构 */
    private Map<String, Object> departmentExtend;
    /** 多语言：name/fullname 的多语言取值 */
    private DeptSyncMultiObj multiObj;

    public String getName()
    {
        return name;
    }

    public void setName(String name)
    {
        this.name = name;
    }

    public String getFullname()
    {
        return fullname;
    }

    public void setFullname(String fullname)
    {
        this.fullname = fullname;
    }

    public String getCode()
    {
        return code;
    }

    public void setCode(String code)
    {
        this.code = code;
    }

    public String getParent()
    {
        return parent;
    }

    public void setParent(String parent)
    {
        this.parent = parent;
    }

    public String getCoadjutant()
    {
        return coadjutant;
    }

    public void setCoadjutant(String coadjutant)
    {
        this.coadjutant = coadjutant;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public String getId()
    {
        return id;
    }

    public void setId(String id)
    {
        this.id = id;
    }

    public String getDescription()
    {
        return description;
    }

    public void setDescription(String description)
    {
        this.description = description;
    }

    public Integer getDisporder()
    {
        return disporder;
    }

    public void setDisporder(Integer disporder)
    {
        this.disporder = disporder;
    }

    public Map<String, Object> getDepartmentExtend()
    {
        return departmentExtend;
    }

    public void setDepartmentExtend(Map<String, Object> departmentExtend)
    {
        this.departmentExtend = departmentExtend;
    }

    public DeptSyncMultiObj getMultiObj()
    {
        return multiObj;
    }

    public void setMultiObj(DeptSyncMultiObj multiObj)
    {
        this.multiObj = multiObj;
    }
}
