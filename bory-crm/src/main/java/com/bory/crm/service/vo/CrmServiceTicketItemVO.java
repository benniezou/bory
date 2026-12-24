package com.bory.crm.service.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.service.domain.CrmServiceTicketItem;

public record CrmServiceTicketItemVO(
        Long id,
        Long companyId,
        Long ticketId,
        Integer lineNo,
        String problemCategory,
        Long productId,
        String productCode,
        String productName,
        String specification,
        String batchCode,
        BigDecimal affectedQuantity,
        String affectedUnit,
        String problemDescription,
        String customerRequirement,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime)
{
    public static CrmServiceTicketItemVO from(CrmServiceTicketItem e)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmServiceTicketItemVO(e.getId(), e.getCompanyId(), e.getTicketId(), e.getLineNo(),
                e.getProblemCategory(), e.getProductId(), e.getProductCode(), e.getProductName(), e.getSpecification(),
                e.getBatchCode(), e.getAffectedQuantity(), e.getAffectedUnit(), e.getProblemDescription(),
                e.getCustomerRequirement(), e.getCreateBy(), e.getCreateTime(), e.getUpdateBy(), e.getUpdateTime());
    }
}
