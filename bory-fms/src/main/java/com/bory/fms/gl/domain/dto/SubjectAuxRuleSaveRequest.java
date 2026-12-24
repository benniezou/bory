package com.bory.fms.gl.domain.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class SubjectAuxRuleSaveRequest
{
    private List<@Valid Item> rules;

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
        @NotNull(message = "辅助核算类型不能为空")
        private Long auxiliaryTypeId;

        @Min(value = 0, message = "必填标志只能是 0 或 1")
        @Max(value = 1, message = "必填标志只能是 0 或 1")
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
