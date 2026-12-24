package com.bory.dataproc.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.annotation.Excel;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.Pattern;

import java.util.List;

/**
 * 数据调度-分组树对象 dispatch_group
 *
 * @author bory
 */
@TableName("dispatch_group")
public class DispatchGroup extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 分组ID(雪花ID) */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    
    @JsonSerialize(using = ToStringSerializer.class)

    private Long id;

    @Pattern(regexp = "(?s).*\\S.*", message = "分组名称不能为空")
    /** 分组名称 */
    @Excel(name = "分组名称")
    private String name;

    /** 上级分组ID(0=顶级) */
    private Long parentId;

    /** 显示顺序 */
    private Integer orderNum;

    /** 状态(0正常 1停用) */
    @Excel(name = "状态", readConverterExp = "0=正常,1=停用")
    private String status;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String isDeleted = "0";

    /** 子分组(树结构回填，非数据库字段) */
    @TableField(exist = false)
    private List<DispatchGroup> children;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public Integer getOrderNum() { return orderNum; }
    public void setOrderNum(Integer orderNum) { this.orderNum = orderNum; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getIsDeleted() { return isDeleted; }
    public void setIsDeleted(String isDeleted) { this.isDeleted = isDeleted; }
    public List<DispatchGroup> getChildren() { return children; }
    public void setChildren(List<DispatchGroup> children) { this.children = children; }

}
