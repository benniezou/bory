package com.bory.customer.contract.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 有效合约行选项（销售下单选择用）。
 * <p>
 * 由 customer_contract_line 与主档联合查询得出，occupiedQty/availableQty 在服务层
 * 按 sales_order_line 实时聚合后填充，只返回剩余额度大于 0 的行。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class ContractLineOption
{
    /** 合约明细ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 合约主ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long contractId;

    /** 系统合约流水号 */
    private String systemCode;

    /** 客户外部合同编号 */
    private String contractNo;

    /** 行号 */
    private Integer lineNo;

    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码 */
    private String materialCode;

    /** 物料名称 */
    private String materialName;

    /** 规格型号 */
    private String specModel;

    /** 基本计量单位ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称 */
    private String baseUom;

    /** 合约约定总数量 */
    private BigDecimal contractQty;

    /** 合约单价（含税/未税由 isTaxIncluded 标记） */
    private BigDecimal contractPrice;

    /** 单价含税标记（0未税 1含税） */
    private String isTaxIncluded;

    /** 是否禁止导入销售订单（0允许 1禁止） */
    private String importForbidden;

    /** 未税单价（含税单价按合约税率还原，下单直接使用，与额度校验口径一致） */
    private BigDecimal unitPriceExclTax;

    /** 合约主档税率（百分比） */
    private BigDecimal taxRate;

    /** 合约有效期截止日 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validTo;

    /** 已占用数量 */
    private BigDecimal occupiedQty;

    /** 剩余可用数量 */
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
