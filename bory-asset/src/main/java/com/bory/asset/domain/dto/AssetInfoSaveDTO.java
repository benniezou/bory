package com.bory.asset.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.bory.asset.domain.AssetCameraInfo;
import com.bory.asset.domain.AssetComputerInfo;
import com.bory.asset.domain.AssetEquipmentInfo;
import com.bory.asset.domain.AssetEquipmentProductRelation;
import com.bory.asset.domain.AssetPurchaseRelation;
import com.bory.asset.domain.AssetServerInfo;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 资产主档保存入参（design §4.1/§4.2）
 * <p>
 * id 为空走建档，非空走编辑。编辑时 assetCode/assetCategory 必须回传且与库内一致（不可变），
 * 服务端还会按财务锁/归属锁/SCRAPPED 规则二次校验。
 * 扩展对象只在对应大类下允许填写，分类与扩展不匹配由服务端拒绝（design §4.1 第 6 条）。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class AssetInfoSaveDTO
{
    /** 主键ID（空=建档，非空=编辑） */
    private Long id;

    /** 资产编号（建档为空时由编码中心发号；编辑时必须与库内一致） */
    @Size(max = 64, message = "资产编号长度不能超过64个字符")
    private String assetCode;

    /** 资产名称 */
    @NotBlank(message = "资产名称不能为空")
    @Size(max = 128, message = "资产名称长度不能超过128个字符")
    private String assetName;

    /** 资产大类：EQUIPMENT/COMPUTER/SERVER/CAMERA/GENERAL */
    @NotBlank(message = "资产大类不能为空")
    @Size(max = 32, message = "资产大类长度不能超过32个字符")
    private String assetCategory;

    /** 规格型号 */
    @Size(max = 128, message = "规格型号长度不能超过128个字符")
    private String specModel;

    /** 序列号 */
    @Size(max = 64, message = "序列号长度不能超过64个字符")
    private String serialNo;

    /** 品牌 */
    @Size(max = 64, message = "品牌长度不能超过64个字符")
    private String brand;

    /** 计量单位 */
    @Size(max = 20, message = "计量单位长度不能超过20个字符")
    private String unit;

    /** 购置日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate purchaseDate;

    /** 启用日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate enableDate;

    /** 原值 */
    @NotNull(message = "原值不能为空")
    @DecimalMin(value = "0.00", message = "原值不能为负数")
    private BigDecimal originalValue;

    /** 预计净残值率(%) */
    @NotNull(message = "残值率不能为空")
    @DecimalMin(value = "0.00", message = "残值率不能小于0")
    @DecimalMax(value = "100.00", message = "残值率不能大于100")
    private BigDecimal residualRate;

    /** 使用寿命(月) */
    @NotNull(message = "使用寿命不能为空")
    @Min(value = 1, message = "使用寿命必须大于0")
    private Integer usefulLifeMonths;

    /** 折旧方法：默认 STRAIGHT_LINE */
    @Size(max = 32, message = "折旧方法长度不能超过32个字符")
    private String depreciationMethod;

    /** 使用部门ID（建档时回填快照；编辑走变更单） */
    @PositiveOrZero(message = "使用部门ID不能为负数")
    private Long deptId;

    /** 保管人ID（建档时决定 IN_USE/IDLE；编辑走变更单） */
    @PositiveOrZero(message = "保管人ID不能为负数")
    private Long custodianId;

    /** 存放地点ID（site.id；建档时回填全路径快照，编辑走变更单） */
    @PositiveOrZero(message = "存放地点ID不能为负数")
    private Long siteId;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过500个字符")
    private String remark;

    /** 设备扩展（仅 EQUIPMENT） */
    private AssetEquipmentInfo equipment;

    /** 电脑扩展（仅 COMPUTER） */
    private AssetComputerInfo computer;

    /** 服务器扩展（仅 SERVER） */
    private AssetServerInfo server;

    /** 监控扩展（仅 CAMERA） */
    private AssetCameraInfo camera;

    /** 采购关联（资产唯一） */
    private AssetPurchaseRelation purchaseRelation;

    /** 设备可生产产品（仅 EQUIPMENT，服务端回填物料快照） */
    private List<AssetEquipmentProductRelation> products;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }

    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }

    public String getAssetCategory() { return assetCategory; }
    public void setAssetCategory(String assetCategory) { this.assetCategory = assetCategory; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public String getSerialNo() { return serialNo; }
    public void setSerialNo(String serialNo) { this.serialNo = serialNo; }

    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public LocalDate getPurchaseDate() { return purchaseDate; }
    public void setPurchaseDate(LocalDate purchaseDate) { this.purchaseDate = purchaseDate; }

    public LocalDate getEnableDate() { return enableDate; }
    public void setEnableDate(LocalDate enableDate) { this.enableDate = enableDate; }

    public BigDecimal getOriginalValue() { return originalValue; }
    public void setOriginalValue(BigDecimal originalValue) { this.originalValue = originalValue; }

    public BigDecimal getResidualRate() { return residualRate; }
    public void setResidualRate(BigDecimal residualRate) { this.residualRate = residualRate; }

    public Integer getUsefulLifeMonths() { return usefulLifeMonths; }
    public void setUsefulLifeMonths(Integer usefulLifeMonths) { this.usefulLifeMonths = usefulLifeMonths; }

    public String getDepreciationMethod() { return depreciationMethod; }
    public void setDepreciationMethod(String depreciationMethod) { this.depreciationMethod = depreciationMethod; }

    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }

    public Long getCustodianId() { return custodianId; }
    public void setCustodianId(Long custodianId) { this.custodianId = custodianId; }

    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public AssetEquipmentInfo getEquipment() { return equipment; }
    public void setEquipment(AssetEquipmentInfo equipment) { this.equipment = equipment; }

    public AssetComputerInfo getComputer() { return computer; }
    public void setComputer(AssetComputerInfo computer) { this.computer = computer; }

    public AssetServerInfo getServer() { return server; }
    public void setServer(AssetServerInfo server) { this.server = server; }

    public AssetCameraInfo getCamera() { return camera; }
    public void setCamera(AssetCameraInfo camera) { this.camera = camera; }

    public AssetPurchaseRelation getPurchaseRelation() { return purchaseRelation; }
    public void setPurchaseRelation(AssetPurchaseRelation purchaseRelation) { this.purchaseRelation = purchaseRelation; }

    public List<AssetEquipmentProductRelation> getProducts() { return products; }
    public void setProducts(List<AssetEquipmentProductRelation> products) { this.products = products; }
}
