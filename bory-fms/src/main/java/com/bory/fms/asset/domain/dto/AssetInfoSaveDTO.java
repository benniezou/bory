package com.bory.fms.asset.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.bory.fms.asset.domain.AssetCameraInfo;
import com.bory.fms.asset.domain.AssetComputerInfo;
import com.bory.fms.asset.domain.AssetEquipmentInfo;
import com.bory.fms.asset.domain.AssetEquipmentProductRelation;
import com.bory.fms.asset.domain.AssetPurchaseRelation;
import com.bory.fms.asset.domain.AssetServerInfo;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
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

    /** 别名 */
    @Size(max = 128, message = "别名长度不能超过128个字符")
    private String aliasName;

    /** 资产大类：EQUIPMENT/COMPUTER/SERVER/CAMERA/GENERAL（决定扩展表，不是分类字典） */
    @NotBlank(message = "资产大类不能为空")
    @Size(max = 32, message = "资产大类长度不能超过32个字符")
    private String assetCategory;

    /**
     * 资产分类ID（asset_category.id）。
     * <p>建档必填且必须为启用末级分类；编辑时已归类资产不允许变更，历史未归类资产可首次归类。</p>
     */
    private Long categoryId;

    /** 规格型号 */
    @Size(max = 128, message = "规格型号长度不能超过128个字符")
    private String specModel;

    /** 序列号 */
    @Size(max = 64, message = "序列号长度不能超过64个字符")
    private String serialNo;

    /** 铭牌编号/出厂序列号 */
    @Size(max = 64, message = "铭牌编号长度不能超过64个字符")
    private String nameplateNo;

    /** 品牌 */
    @Size(max = 64, message = "品牌长度不能超过64个字符")
    private String brand;

    /** 制造厂商 */
    @Size(max = 128, message = "制造厂商长度不能超过128个字符")
    private String manufacturer;

    /** 代理厂商 */
    @Size(max = 128, message = "代理厂商长度不能超过128个字符")
    private String agent;

    /** 计量单位 */
    @Size(max = 20, message = "计量单位长度不能超过20个字符")
    private String unit;

    /** 购置日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate purchaseDate;

    /** 启用日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate enableDate;

    /**
     * 取得方式：字典 erp_asset_source_type（内购 DOMESTIC/外购 OVERSEAS/投入 CONTRIBUTED）。
     * <p>建档/编辑必填；导入留空时新增按内购兜底、更新沿用库内值。</p>
     */
    @NotBlank(message = "取得方式不能为空")
    @Size(max = 20, message = "取得方式长度不能超过20个字符")
    private String acquisitionType;

    /** 税别：字典 erp_asset_tax_type（内购/进口免税/进口应税） */
    @Size(max = 32, message = "税别长度不能超过32个字符")
    private String taxType;

    /** 原值 */
    @NotNull(message = "原值不能为空")
    @DecimalMin(value = "0.00", message = "原值不能为负数")
    private BigDecimal originalValue;

    /**
     * 预计净残值率(%)。
     * <p>为空时按分类默认值兜底；仍为空则由服务端提示手工填写（不擅自填入未确认数值）。</p>
     */
    @DecimalMin(value = "0.00", message = "残值率不能小于0")
    @DecimalMax(value = "100.00", message = "残值率不能大于100")
    private BigDecimal residualRate;

    /** 使用寿命(月)，为空时按分类默认值兜底 */
    @Min(value = 1, message = "使用寿命必须大于0")
    private Integer usefulLifeMonths;

    /** 折旧方法：为空时按分类默认值兜底，仍为空默认 STRAIGHT_LINE */
    @Size(max = 32, message = "折旧方法长度不能超过32个字符")
    private String depreciationMethod;

    /** 实际折旧起算规则：为空时按分类默认值兜底，仍为空默认 NEXT_MONTH */
    @Size(max = 30, message = "折旧起算规则长度不能超过30个字符")
    private String depreciationStartRule;

    /** 实际折旧开始日期（起算规则为 MANUAL 时由用户指定） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate depreciationStartDate;

    /** 使用部门ID（建档时回填快照；编辑走变更单） */
    @PositiveOrZero(message = "使用部门ID不能为负数")
    private Long deptId;

    /** 保管人ID（建档时决定 IN_USE/IDLE；编辑走变更单） */
    @PositiveOrZero(message = "保管人ID不能为负数")
    private Long custodianId;

    /** 存放地点ID（site.id；建档时回填全路径快照，编辑走变更单） */
    @PositiveOrZero(message = "存放地点ID不能为负数")
    private Long siteId;

    /** 累计折旧（历史迁移导入专用，普通建档忽略，为空时从零起算） */
    @DecimalMin(value = "0.00", message = "累计折旧不能小于0")
    private BigDecimal accumulatedDepreciation;

    /** 净值（历史迁移导入专用，普通建档忽略，为空时按 原值-累计折旧） */
    private BigDecimal netValue;

    /** 资产状态（历史迁移导入专用，普通建档忽略，为空时按保管人推断 IN_USE/IDLE） */
    @Pattern(regexp = "IDLE|IN_USE|REPAIRING|SCRAPPED",
            message = "资产状态必须为 IDLE/IN_USE/REPAIRING/SCRAPPED 之一")
    private String assetStatus;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过500个字符")
    private String remark;

    /** 管理类别 */
    @Size(max = 20, message = "管理类别长度不能超过20个字符")
    private String mgmtCategory;

    /** 责任者 */
    @Size(max = 64, message = "责任者长度不能超过64个字符")
    private String responsiblePerson;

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

    public String getAliasName() { return aliasName; }
    public void setAliasName(String aliasName) { this.aliasName = aliasName; }

    public String getAssetCategory() { return assetCategory; }
    public void setAssetCategory(String assetCategory) { this.assetCategory = assetCategory; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public String getSerialNo() { return serialNo; }
    public void setSerialNo(String serialNo) { this.serialNo = serialNo; }

    public String getNameplateNo() { return nameplateNo; }
    public void setNameplateNo(String nameplateNo) { this.nameplateNo = nameplateNo; }

    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }

    public String getManufacturer() { return manufacturer; }
    public void setManufacturer(String manufacturer) { this.manufacturer = manufacturer; }

    public String getAgent() { return agent; }
    public void setAgent(String agent) { this.agent = agent; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public LocalDate getPurchaseDate() { return purchaseDate; }
    public void setPurchaseDate(LocalDate purchaseDate) { this.purchaseDate = purchaseDate; }

    public LocalDate getEnableDate() { return enableDate; }
    public void setEnableDate(LocalDate enableDate) { this.enableDate = enableDate; }

    public String getAcquisitionType() { return acquisitionType; }
    public void setAcquisitionType(String acquisitionType) { this.acquisitionType = acquisitionType; }

    public String getTaxType() { return taxType; }
    public void setTaxType(String taxType) { this.taxType = taxType; }

    public BigDecimal getOriginalValue() { return originalValue; }
    public void setOriginalValue(BigDecimal originalValue) { this.originalValue = originalValue; }

    public BigDecimal getResidualRate() { return residualRate; }
    public void setResidualRate(BigDecimal residualRate) { this.residualRate = residualRate; }

    public Integer getUsefulLifeMonths() { return usefulLifeMonths; }
    public void setUsefulLifeMonths(Integer usefulLifeMonths) { this.usefulLifeMonths = usefulLifeMonths; }

    public String getDepreciationMethod() { return depreciationMethod; }
    public void setDepreciationMethod(String depreciationMethod) { this.depreciationMethod = depreciationMethod; }

    public String getDepreciationStartRule() { return depreciationStartRule; }
    public void setDepreciationStartRule(String depreciationStartRule) { this.depreciationStartRule = depreciationStartRule; }

    public LocalDate getDepreciationStartDate() { return depreciationStartDate; }
    public void setDepreciationStartDate(LocalDate depreciationStartDate) { this.depreciationStartDate = depreciationStartDate; }

    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }

    public Long getCustodianId() { return custodianId; }
    public void setCustodianId(Long custodianId) { this.custodianId = custodianId; }

    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }

    public BigDecimal getAccumulatedDepreciation() { return accumulatedDepreciation; }
    public void setAccumulatedDepreciation(BigDecimal accumulatedDepreciation) { this.accumulatedDepreciation = accumulatedDepreciation; }

    public BigDecimal getNetValue() { return netValue; }
    public void setNetValue(BigDecimal netValue) { this.netValue = netValue; }

    public String getAssetStatus() { return assetStatus; }
    public void setAssetStatus(String assetStatus) { this.assetStatus = assetStatus; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public String getMgmtCategory() { return mgmtCategory; }
    public void setMgmtCategory(String mgmtCategory) { this.mgmtCategory = mgmtCategory; }

    public String getResponsiblePerson() { return responsiblePerson; }
    public void setResponsiblePerson(String responsiblePerson) { this.responsiblePerson = responsiblePerson; }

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
