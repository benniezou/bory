package com.bory.gad.eam.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.annotation.Excel;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 设备档案（一资产一设备）。
 *
 * <p>2026-12-09 读取侧切换：落到统一设备身份主表 <code>md_equipment</code>，
 * Java 属性名与前端 JSON 字段<b>保持旧口径不变</b>（equipCode / assetName / status / …），
 * 只有 <code>@TableField</code> 换成 md_ 列名，避免前后端与导出模板同时改两套词。
 * 列词表对照见 sql/equipment_v11/00_README.md 第七轮。</p>
 *
 * <p><code>categoryId / categoryName / unit / assetValue</code> 是 {@code exist = false}
 * 的派生字段：md_equipment 不存这四列，由 {@code asset_id} 现取 {@code asset_info}
 * （台账分页与详情走 EamEquipmentMapper.xml 的 JOIN，非 MP 生成语句）。
 * 因此它们<b>不能</b>出现在 LambdaQueryWrapper / LambdaUpdateWrapper 的列位置里。</p>
 *
 * @author bory
 */
@TableName("md_equipment")
public class EamEquipment extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("factory_id")
    private Long factoryId;

    @TableField("plant_code")
    private String plantCode;

    /** 关联固定资产 */
    @TableField("asset_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long assetId;

    /** 设备运营编号（EQUIPMENT 编号规则生成，不等于资产编号） */
    @Excel(name = "设备编号")
    @TableField("equipment_code")
    private String equipCode;

    /** 来源固定资产编号快照（只读冗余，供台账按资产编号检索） */
    @Excel(name = "资产编号")
    @TableField("asset_code")
    private String assetCode;

    @Excel(name = "设备名称")
    @TableField("equipment_name")
    private String assetName;

    /** 资产分类ID：md_equipment 不存，由 asset_info 现取 */
    @TableField(exist = false)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long categoryId;

    /** 分类编码快照 → md_equipment.equipment_category */
    @TableField("equipment_category")
    private String categoryCode;

    /** 分类名称：md_equipment 不存，由 asset_info 现取 */
    @Excel(name = "资产分类")
    @TableField(exist = false)
    private String categoryName;

    /** 设备类型（PRODUCTION/COMPUTER/… 由分类编码前缀推导，见服务层 deriveEquipmentType） */
    @TableField("equipment_type")
    private String equipmentType;

    /** 建档来源：MANUAL/ASSET_IMPORT/ERP_SYNC */
    @TableField("management_source")
    private String managementSource;

    @Excel(name = "规格型号")
    @TableField("equipment_model")
    private String modelSpec;

    @Excel(name = "厂商")
    @TableField("manufacturer")
    private String manufacturer;

    @Excel(name = "序列号")
    @TableField("serial_number")
    private String serialNo;

    /** 计量单位：md_equipment 不存，由 asset_info 现取 */
    @TableField(exist = false)
    private String unit;

    /** 启用日期快照 → md_equipment.commission_date（投产日期） */
    @Excel(name = "启用日期", dateFormat = "yyyy-MM-dd")
    @TableField("commission_date")
    private LocalDate enableDate;

    /** 资产原值：md_equipment 不存，由 asset_info.original_value 现取 */
    @TableField(exist = false)
    private BigDecimal assetValue;

    @Excel(name = "所属车间")
    @TableField("workshop")
    private String workshop;

    @Excel(name = "产线/工位")
    @TableField("line_name")
    private String lineName;

    @Excel(name = "责任人")
    @TableField("responsible_person")
    private String responsiblePerson;

    @Excel(name = "设备状态")
    @TableField("equipment_status")
    private String status;

    /** 更新人姓名快照（BaseEntity 无此字段，V2 表统一追加） */
    @TableField(value = "update_by_name", fill = FieldFill.INSERT_UPDATE)
    private String updateByName;

    @TableLogic(value = "0", delval = "1")
    @TableField("is_deleted")
    private Integer isDeleted;

    @Version
    @TableField("version")
    private Integer version;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public Long getFactoryId() { return factoryId; }
    public void setFactoryId(Long factoryId) { this.factoryId = factoryId; }

    public String getPlantCode() { return plantCode; }
    public void setPlantCode(String plantCode) { this.plantCode = plantCode; }

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public String getEquipCode() { return equipCode; }
    public void setEquipCode(String equipCode) { this.equipCode = equipCode; }

    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }

    public String getEquipmentType() { return equipmentType; }
    public void setEquipmentType(String equipmentType) { this.equipmentType = equipmentType; }

    public String getManagementSource() { return managementSource; }
    public void setManagementSource(String managementSource) { this.managementSource = managementSource; }

    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public String getModelSpec() { return modelSpec; }
    public void setModelSpec(String modelSpec) { this.modelSpec = modelSpec; }

    public String getManufacturer() { return manufacturer; }
    public void setManufacturer(String manufacturer) { this.manufacturer = manufacturer; }

    public String getSerialNo() { return serialNo; }
    public void setSerialNo(String serialNo) { this.serialNo = serialNo; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public LocalDate getEnableDate() { return enableDate; }
    public void setEnableDate(LocalDate enableDate) { this.enableDate = enableDate; }

    public BigDecimal getAssetValue() { return assetValue; }
    public void setAssetValue(BigDecimal assetValue) { this.assetValue = assetValue; }

    public String getWorkshop() { return workshop; }
    public void setWorkshop(String workshop) { this.workshop = workshop; }

    public String getLineName() { return lineName; }
    public void setLineName(String lineName) { this.lineName = lineName; }

    public String getResponsiblePerson() { return responsiblePerson; }
    public void setResponsiblePerson(String responsiblePerson) { this.responsiblePerson = responsiblePerson; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }

    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
}
