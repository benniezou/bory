package com.bory.fms.domain.dto;

import java.util.List;

public class VoucherTemplateSaveRequest
{
    private Long id;

    private String templateCode;

    private String templateName;

    private String sourceSystem;

    private String sourceType;

    private Integer enabled;

    private Integer version;

    private List<Rule> rules;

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
        private Integer lineNo;

        private Long subjectId;

        private String direction;

        private String amountExpression;

        private String summaryTemplate;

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
    }
}
