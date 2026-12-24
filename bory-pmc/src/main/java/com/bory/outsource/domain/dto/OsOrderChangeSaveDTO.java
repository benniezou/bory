package com.bory.outsource.domain.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 订单变更单保存入参：发起时冻结变更后数据，审批通过才回写订单。
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsOrderChangeSaveDTO
{
    /** 订单ID */
    @NotNull(message = "订单ID不能为空")
    private Long orderId;

    /** 变更类型：QTY/DELIVERY/PRICE/MATERIAL/MIXED */
    @NotBlank(message = "变更类型不能为空")
    private String changeType;

    /** 变更原因 */
    private String changeReason;

    /** 变更后行数据 */
    @NotEmpty(message = "变更明细不能为空")
    private List<@Valid OsChangeLineDTO> lines;

    public Long getOrderId()
    {
        return orderId;
    }

    public void setOrderId(Long orderId)
    {
        this.orderId = orderId;
    }

    public String getChangeType()
    {
        return changeType;
    }

    public void setChangeType(String changeType)
    {
        this.changeType = changeType;
    }

    public String getChangeReason()
    {
        return changeReason;
    }

    public void setChangeReason(String changeReason)
    {
        this.changeReason = changeReason;
    }

    public List<OsChangeLineDTO> getLines()
    {
        return lines;
    }

    public void setLines(List<OsChangeLineDTO> lines)
    {
        this.lines = lines;
    }
}
