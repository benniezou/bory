package com.bory.fms.domain.dto;

import java.util.List;

public class SubjectAuxRuleSaveRequest
{
    private List<Item> rules;

    public List<Item> getRules()
    {
        return rules;
    }

    public void setRules(List<Item> rules)
    {
        this.rules = rules;
    }

    public static class Item
    {
        private Long auxiliaryTypeId;

        private Integer requiredFlag;

        public Long getAuxiliaryTypeId()
        {
            return auxiliaryTypeId;
        }

        public void setAuxiliaryTypeId(Long auxiliaryTypeId)
        {
            this.auxiliaryTypeId = auxiliaryTypeId;
        }

        public Integer getRequiredFlag()
        {
            return requiredFlag;
        }

        public void setRequiredFlag(Integer requiredFlag)
        {
            this.requiredFlag = requiredFlag;
        }
    }
}
