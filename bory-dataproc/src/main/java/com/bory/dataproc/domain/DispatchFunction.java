package com.bory.dataproc.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.annotation.Excel;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.NotEmpty;

/**
 * 数据调度-字段处理函数库对象 dispatch_function
 *
 * @author bory
 */
@TableName("dispatch_function")
public class DispatchFunction extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 函数ID(雪花ID) */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    
    @JsonSerialize(using = ToStringSerializer.class)

    private Long id;

    /** 函数名称 */
    @Excel(name = "函数名称")
    private String name;

    @NotEmpty(message = "函数编码不能为空")
    /** 函数编码(唯一;BUILTIN时对应内置规则) */
    @Excel(name = "函数编码")
    private String code;

    /** 类型(BUILTIN内置 EXPRESSION表达式) */
    @Excel(name = "类型")
    private String funcType;

    /** 表达式模板(EXPRESSION用,占位 {VALUE} 或 {字段名}) */
    private String expression;

    /** 分类 */
    private String category;

    /** 说明 */
    @Excel(name = "说明")
    private String description;

    /** 是否启用(1启用 0停用) */
    private String isEnabled;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String isDeleted = "0";

    /** 显示顺序 */
    private Integer orderNum;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getFuncType() { return funcType; }
    public void setFuncType(String funcType) { this.funcType = funcType; }
    public String getExpression() { return expression; }
    public void setExpression(String expression) { this.expression = expression; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getIsEnabled() { return isEnabled; }
    public void setIsEnabled(String isEnabled) { this.isEnabled = isEnabled; }
    public String getIsDeleted() { return isDeleted; }
    public void setIsDeleted(String isDeleted) { this.isDeleted = isDeleted; }
    public Integer getOrderNum() { return orderNum; }
    public void setOrderNum(Integer orderNum) { this.orderNum = orderNum; }

}
