package com.bory.fms.gl.domain.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public class VoucherTemplateSaveRequest
{
    private Long id;

    @NotBlank(message = "模板编码不能为空")
    private String templateCode;

    @NotBlank(message = "模板名称不能为空")
    private String templateName;

    private String sourceSystem;

    private String sourceType;

    private Integer enabled;

    private Integer version;

    private List<@Valid Rule> rules;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getTemplateCode()
    {
        return templateCode;
    }

    public void setTemplateCode(String templateCode)
    {
        this.templateCode = templateCode;
    }

    public String getTemplateName()
    {
        return templateName;
    }

    public void setTemplateName(String templateName)
    {
        this.templateName = templateName;
    }

    public String getSourceSystem()
    {
        return sourceSystem;
    }

    public void setSourceSystem(String sourceSystem)
    {
        this.sourceSystem = sourceSystem;
    }

    public String getSourceType()
    {
        return sourceType;
    }

    public void setSourceType(String sourceType)
    {
        this.sourceType = sourceType;
    }

    public Integer getEnabled()
    {
        return enabled;
    }

    public void setEnabled(Integer enabled)
    {
        this.enabled = enabled;
    }

    public List<Rule> getRules()
    {
        return rules;
    }

    public void setRules(List<Rule> rules)
    {
        this.rules = rules;
    }

    public Integer getVersion()
    {
        return version;
    }

    public void setVersion(Integer version)
    {
        this.version = version;
    }

    public static class Rule
    {
        @NotNull(message = "模板分录行号必须为正整数")
        @Positive(message = "模板分录行号必须为正整数")
        private Integer lineNo;

        @NotNull(message = "分录科目不能为空")
        private Long subjectId;

        @NotBlank(message = "分录方向只能是 DEBIT 或 CREDIT")
        @Pattern(regexp = "DEBIT|CREDIT", message = "分录方向只能是 DEBIT 或 CREDIT")
        private String direction;

        @NotBlank(message = "取数表达式不能为空")
        private String amountExpression;

        private String summaryTemplate;

        private Long cashFlowItemId;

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
    }
}
