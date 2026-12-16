package com.bory.gad.asset.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 转固确认入参（design §4.3）：数量必填，其余字段缺省时回落到池行快照
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetCapitalizationConfirmDTO
{
    /** 本次转固数量（必须为正整数） */
    @NotNull(message = "转固数量不能为空")
    private BigDecimal qty;

    /** 使用部门ID */
    private Long deptId;

    /** 保管人ID */
    private Long custodianId;

    /** 存放地点ID（用途白名单由 IAssetInfoService.insertAsset 校验） */
    private Long siteId;

    /** 启用日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate enableDate;

    /** 取得方式：字典 erp_asset_source_type（内购 DOMESTIC/外购 OVERSEAS/投入 CONTRIBUTED）；为空按内购兜底 */
    @Size(max = 20, message = "取得方式长度不能超过20个字符")
    private String acquisitionType;

    /** 使用月限 */
    @NotNull(message = "使用月限不能为空")
    private Integer usefulLifeMonths;

    /** 残值率（%） */
    @NotNull(message = "残值率不能为空")
    private BigDecimal residualRate;

    /** 折旧方法（空则回落到资产默认） */
    private String depreciationMethod;

    /** 质保到期日 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate warrantyExpireDate;

    /** 资产名称（空则取池行物料名称；多台时自动追加序号） */
    @Size(max = 128, message = "资产名称长度不能超过128个字符")
    private String assetName;

    /** 规格型号（空则取池行快照） */
    @Size(max = 128, message = "规格型号长度不能超过128个字符")
    private String specModel;

    /** 序列号 */
    @Size(max = 64, message = "序列号长度不能超过64个字符")
    private String serialNo;

    /** 品牌 */
    @Size(max = 64, message = "品牌长度不能超过64个字符")
    private String brand;

    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }

    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }

    public Long getCustodianId() { return custodianId; }
    public void setCustodianId(Long custodianId) { this.custodianId = custodianId; }

    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }

    public LocalDate getEnableDate() { return enableDate; }
    public void setEnableDate(LocalDate enableDate) { this.enableDate = enableDate; }

    public String getAcquisitionType() { return acquisitionType; }
    public void setAcquisitionType(String acquisitionType) { this.acquisitionType = acquisitionType; }

    public Integer getUsefulLifeMonths() { return usefulLifeMonths; }
    public void setUsefulLifeMonths(Integer usefulLifeMonths) { this.usefulLifeMonths = usefulLifeMonths; }

    public BigDecimal getResidualRate() { return residualRate; }
    public void setResidualRate(BigDecimal residualRate) { this.residualRate = residualRate; }

    public String getDepreciationMethod() { return depreciationMethod; }
    public void setDepreciationMethod(String depreciationMethod) { this.depreciationMethod = depreciationMethod; }

    public LocalDate getWarrantyExpireDate() { return warrantyExpireDate; }
    public void setWarrantyExpireDate(LocalDate warrantyExpireDate) { this.warrantyExpireDate = warrantyExpireDate; }

    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public String getSerialNo() { return serialNo; }
    public void setSerialNo(String serialNo) { this.serialNo = serialNo; }

    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }
}
