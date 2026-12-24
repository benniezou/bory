package com.bory.fms.gl.domain;

import java.util.List;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import com.bory.fms.base.domain.FinanceBaseEntity;
@TableName("fm_gl_subject")
public class GlSubject extends FinanceBaseEntity
{
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("parent_id")
    private Long parentId;

    @TableField("subject_code")
    @NotBlank(message = "科目编码不能为空")
    private String subjectCode;

    @TableField("subject_name")
    @NotBlank(message = "科目名称不能为空")
    private String subjectName;

    @TableField("subject_category")
    @Pattern(regexp = "ASSET|LIABILITY|EQUITY|PROFIT|COST", message = "科目类别不合法")
    private String subjectCategory;

    @TableField("balance_direction")
    @Pattern(regexp = "DEBIT|CREDIT", message = "余额方向只能是 DEBIT 或 CREDIT")
    private String balanceDirection;

    @TableField("level_no")
    private Integer levelNo;

    @TableField("is_leaf")
    private Integer isLeaf;

    @TableField("currency_check")
    private Integer currencyCheck;

    @TableField("auxiliary_check")
    private Integer auxiliaryCheck;

    @TableField("cash_flow_check")
    private Integer cashFlowCheck;

    @TableField("enabled")
    private Integer enabled;

    @TableField(exist = false)
    private List<GlSubject> children;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getParentId()
    {
        return parentId;
    }

    public void setParentId(Long parentId)
    {
        this.parentId = parentId;
    }

    public String getSubjectCode()
    {
        return subjectCode;
    }

    public void setSubjectCode(String subjectCode)
    {
        this.subjectCode = subjectCode;
    }

    public String getSubjectName()
    {
        return subjectName;
    }

    public void setSubjectName(String subjectName)
    {
        this.subjectName = subjectName;
    }

    public String getSubjectCategory()
    {
        return subjectCategory;
    }

    public void setSubjectCategory(String subjectCategory)
    {
        this.subjectCategory = subjectCategory;
    }

    public String getBalanceDirection()
    {
        return balanceDirection;
    }

    public void setBalanceDirection(String balanceDirection)
    {
        this.balanceDirection = balanceDirection;
    }

    public Integer getLevelNo()
    {
        return levelNo;
    }

    public void setLevelNo(Integer levelNo)
    {
        this.levelNo = levelNo;
    }

    public Integer getIsLeaf()
    {
        return isLeaf;
    }

    public void setIsLeaf(Integer isLeaf)
    {
        this.isLeaf = isLeaf;
    }

    public Integer getCurrencyCheck()
    {
        return currencyCheck;
    }

    public void setCurrencyCheck(Integer currencyCheck)
    {
        this.currencyCheck = currencyCheck;
    }

    public Integer getAuxiliaryCheck()
    {
        return auxiliaryCheck;
    }

    public void setAuxiliaryCheck(Integer auxiliaryCheck)
    {
        this.auxiliaryCheck = auxiliaryCheck;
    }

    public Integer getCashFlowCheck()
    {
        return cashFlowCheck;
    }

    public void setCashFlowCheck(Integer cashFlowCheck)
    {
        this.cashFlowCheck = cashFlowCheck;
    }

    public Integer getEnabled()
    {
        return enabled;
    }

    public void setEnabled(Integer enabled)
    {
        this.enabled = enabled;
    }

    public List<GlSubject> getChildren()
    {
        return children;
    }

    public void setChildren(List<GlSubject> children)
    {
        this.children = children;
    }
}
