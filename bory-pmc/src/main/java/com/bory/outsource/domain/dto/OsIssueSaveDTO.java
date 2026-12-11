package com.bory.outsource.domain.dto;

import com.bory.outsource.domain.dto.OsIssueLineDTO;
import jakarta.validation.constraints.NotEmpty;

import java.time.LocalDate;
import java.util.List;

/**
 * 委外发料单草稿保存入参：主档 + 发料明细。
 * <p>issueNo/issueStatus/供应商由服务端按订单回填，前端传入一律忽略；
 * 发料仓由本单指定（须为本厂 WAREHOUSE 地点），与订单上的外协仓映射是两个维度。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsIssueSaveDTO
{
    /** 发料单ID：空为新建，非空为修改草稿 */
    private Long id;

    /** 委外订单ID（新建必填；修改时以原单为准） */
    private Long orderId;

    /** 本厂发料仓 site.id（新建必填，usage=WAREHOUSE；草稿可改） */
    private Long outWarehouseId;

    /** 发料日期，空默认今天 */
    private LocalDate issueDate;

    /** 备注 */
    private String remark;

    /** 发料明细行 */
    @NotEmpty(message = "发料单明细不能为空")
    private List<OsIssueLineDTO> lines;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getOrderId()
    {
        return orderId;
    }

    public void setOrderId(Long orderId)
    {
        this.orderId = orderId;
    }

    public Long getOutWarehouseId()
    {
        return outWarehouseId;
    }

    public void setOutWarehouseId(Long outWarehouseId)
    {
        this.outWarehouseId = outWarehouseId;
    }

    public LocalDate getIssueDate()
    {
        return issueDate;
    }

    public void setIssueDate(LocalDate issueDate)
    {
        this.issueDate = issueDate;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }

    public List<OsIssueLineDTO> getLines()
    {
        return lines;
    }

    public void setLines(List<OsIssueLineDTO> lines)
    {
        this.lines = lines;
    }
}
