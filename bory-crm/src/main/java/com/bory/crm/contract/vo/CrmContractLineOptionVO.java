package com.bory.crm.contract.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 销售下单可用的合约行选项。
 */
public class CrmContractLineOptionVO
{
    private Long id;
    private Long contractId;
    private String systemCode;
    private String contractNo;
    private Integer lineNo;
    private Long materialId;
    private String materialCode;
    private String materialName;
    private String specModel;
    private Long baseUnitId;
    private String baseUom;
    private BigDecimal contractQty;
    private BigDecimal contractPrice;
    private String isTaxIncluded;
    private String importForbidden;
    private BigDecimal unitPriceExclTax;
    private BigDecimal taxRate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validTo;
    private BigDecimal occupiedQty;
    private BigDecimal availableQty;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }

    public String getSystemCode() { return systemCode; }
    public void setSystemCode(String systemCode) { this.systemCode = systemCode; }

    public String getContractNo() { return contractNo; }
    public void setContractNo(String contractNo) { this.contractNo = contractNo; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public Long getBaseUnitId() { return baseUnitId; }
    public void setBaseUnitId(Long baseUnitId) { this.baseUnitId = baseUnitId; }

    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }

    public BigDecimal getContractQty() { return contractQty; }
    public void setContractQty(BigDecimal contractQty) { this.contractQty = contractQty; }

    public BigDecimal getContractPrice() { return contractPrice; }
    public void setContractPrice(BigDecimal contractPrice) { this.contractPrice = contractPrice; }

    public String getIsTaxIncluded() { return isTaxIncluded; }
    public void setIsTaxIncluded(String isTaxIncluded) { this.isTaxIncluded = isTaxIncluded; }

    public String getImportForbidden() { return importForbidden; }
    public void setImportForbidden(String importForbidden) { this.importForbidden = importForbidden; }

    public BigDecimal getUnitPriceExclTax() { return unitPriceExclTax; }
    public void setUnitPriceExclTax(BigDecimal unitPriceExclTax) { this.unitPriceExclTax = unitPriceExclTax; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public LocalDate getValidTo() { return validTo; }
    public void setValidTo(LocalDate validTo) { this.validTo = validTo; }

    public BigDecimal getOccupiedQty() { return occupiedQty; }
    public void setOccupiedQty(BigDecimal occupiedQty) { this.occupiedQty = occupiedQty; }

    public BigDecimal getAvailableQty() { return availableQty; }
    public void setAvailableQty(BigDecimal availableQty) { this.availableQty = availableQty; }
}
