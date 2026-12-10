package com.bory.pmc.domain.dto;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 需求池导入选择器的过滤条件（销售订单行）
 * <p>
 * 全部为可选条件，空值不参与过滤；日期范围作用于「行需求交期」（行上无交期时取订单头交期）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcSalesLineQuery
{
    /** 销售订单号（模糊） */
    private String orderNo;

    /** 客户名称（模糊） */
    private String customerName;

    /** 物料编码或名称（模糊，命中其一即可） */
    private String materialKeyword;

    /** 需求交期起 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate requiredFrom;

    /** 需求交期止 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate requiredTo;

    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getMaterialKeyword() { return materialKeyword; }
    public void setMaterialKeyword(String materialKeyword) { this.materialKeyword = materialKeyword; }

    public LocalDate getRequiredFrom() { return requiredFrom; }
    public void setRequiredFrom(LocalDate requiredFrom) { this.requiredFrom = requiredFrom; }

    public LocalDate getRequiredTo() { return requiredTo; }
    public void setRequiredTo(LocalDate requiredTo) { this.requiredTo = requiredTo; }
}
