package com.bory.fms.gl.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import com.bory.fms.base.domain.FinanceBaseEntity;
@TableName("fm_gl_voucher_rule")
public class GlVoucherRule extends FinanceBaseEntity
{
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("template_id")
    private Long templateId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField("subject_id")
    private Long subjectId;

    @TableField("direction")
    private String direction;

    @TableField("amount_expression")
    private String amountExpression;

    @TableField("summary_template")
    private String summaryTemplate;

    @TableField("cash_flow_item_id")
    private Long cashFlowItemId;

    @TableField(exist = false)
    private String subjectCode;

    @TableField(exist = false)
    private String subjectName;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getTemplateId()
    {
        return templateId;
    }

    public void setTemplateId(Long templateId)
    {
        this.templateId = templateId;
    }

    public Integer getLineNo()
    {
        return lineNo;
    }

    public void setLineNo(Integer lineNo)
    {
        this.lineNo = lineNo;
    }

    public Long getSubjectId()
    {
        return subjectId;
    }

    public void setSubjectId(Long subjectId)
    {
        this.subjectId = subjectId;
    }

    public String getDirection()
    {
        return direction;
    }

    public void setDirection(String direction)
    {
        this.direction = direction;
    }

    public String getAmountExpression()
    {
        return amountExpression;
    }

    public void setAmountExpression(String amountExpression)
    {
        this.amountExpression = amountExpression;
    }

    public String getSummaryTemplate()
    {
        return summaryTemplate;
    }

    public void setSummaryTemplate(String summaryTemplate)
    {
        this.summaryTemplate = summaryTemplate;
    }

    public Long getCashFlowItemId()
    {
        return cashFlowItemId;
    }

    public void setCashFlowItemId(Long cashFlowItemId)
    {
        this.cashFlowItemId = cashFlowItemId;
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
}
