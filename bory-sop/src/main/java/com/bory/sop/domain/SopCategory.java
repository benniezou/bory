package com.bory.sop.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
/**
 * SOP分类目录 sop_category（规格 §3.1.1）：多级分类树，审核策略解析输入之一。
 */
@TableName("sop_category")
public class SopCategory extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID，应用层 ASSIGN_ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 分类编码，uk；应用层保证唯一 */
    private String categoryCode;

    /** 分类名称（同父同名应用层防护） */
    private String categoryName;

    /** 父分类ID；顶级为空 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    /** 物化路径 /1/5/9/，子树查询 LIKE 前缀 */
    private String treePath;

    /** 同级排序 */
    private Integer sortNo;

    /** 状态：ENABLED/DISABLED（字典 sop_category_status） */
    private String status;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private Integer isDeleted;

    /** 乐观锁版本号 */
    @Version
    private Integer version;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getCategoryCode()
    {
        return categoryCode;
    }

    public void setCategoryCode(String categoryCode)
    {
        this.categoryCode = categoryCode;
    }
    public String getCategoryName()
    {
        return categoryName;
    }

    public void setCategoryName(String categoryName)
    {
        this.categoryName = categoryName;
    }
    public Long getParentId()
    {
        return parentId;
    }

    public void setParentId(Long parentId)
    {
        this.parentId = parentId;
    }
    public String getTreePath()
    {
        return treePath;
    }

    public void setTreePath(String treePath)
    {
        this.treePath = treePath;
    }
    public Integer getSortNo()
    {
        return sortNo;
    }

    public void setSortNo(Integer sortNo)
    {
        this.sortNo = sortNo;
    }
    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }
    public Integer getIsDeleted()
    {
        return isDeleted;
    }

    public void setIsDeleted(Integer isDeleted)
    {
        this.isDeleted = isDeleted;
    }

    public Integer getVersion()
    {
        return version;
    }

    public void setVersion(Integer version)
    {
        this.version = version;
    }
}
