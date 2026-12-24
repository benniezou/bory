package com.bory.sales.crm.dto;

import java.math.BigDecimal;

public class SalesCrmContractLine
{
    private Long id;
    private Long contractId;
    private Integer lineNo;
    private Long materialId;
    private String materialCode;
    private BigDecimal contractQty;
    private BigDecimal contractPrice;
    private BigDecimal taxRate;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public BigDecimal getContractQty() { return contractQty; }
    public void setContractQty(BigDecimal contractQty) { this.contractQty = contractQty; }

    public BigDecimal getContractPrice() { return contractPrice; }
    public void setContractPrice(BigDecimal contractPrice) { this.contractPrice = contractPrice; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }
}
