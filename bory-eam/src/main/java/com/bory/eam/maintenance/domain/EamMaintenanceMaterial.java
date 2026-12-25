package com.bory.eam.maintenance.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 统一巡检引擎表 eam_maintenance_material 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("eam_maintenance_material")
public class EamMaintenanceMaterial implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("maintenance_task_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long maintenanceTaskId; // 保养工单ID，eam_maintenance_task.id
    @TableField("maintenance_task_item_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long maintenanceTaskItemId; // 保养工单项目ID，eam_maintenance_task_item.id
    @TableField("material_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId; // 物料ID，material.id
    @TableField("material_code_snapshot")
    private String materialCodeSnapshot; // 物料编码快照
    @TableField("material_name_snapshot")
    private String materialNameSnapshot; // 物料名称快照
    @TableField("specification_snapshot")
    private String specificationSnapshot; // 规格型号快照
    @TableField("warehouse_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseId; // 仓库ID，site.id
    @TableField("quantity")
    private BigDecimal quantity; // 耗用数量
    @TableField("unit")
    private String unit; // 单位
    @TableField("unit_cost")
    private BigDecimal unitCost; // 单位成本
    @TableField("amount")
    private BigDecimal amount; // 金额
    @TableField("inventory_transaction_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inventoryTransactionId; // 库存流水ID，inv_transaction.id
    @TableField("issue_status")
    private String issueStatus; // 领料状态：PENDING/ISSUED/RETURNED
    @TableField("issued_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime issuedAt; // 发料时间
    @TableField("issued_by")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long issuedBy; // 发料人ID
    @TableField("remark")
    private String remark; // 备注
    @TableField("create_by")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long createBy; // 创建人ID
    @TableField("create_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime; // 创建时间
    @TableField("update_by")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long updateBy; // 更新人ID
    @TableField("update_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime; // 更新时间
    @TableField("del_flag")
    @TableLogic(value = "0", delval = "2")
    private String delFlag; // 删除标志

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getMaintenanceTaskId() {
        return maintenanceTaskId;
    }

    public void setMaintenanceTaskId(Long maintenanceTaskId) {
        this.maintenanceTaskId = maintenanceTaskId;
    }

    public Long getMaintenanceTaskItemId() {
        return maintenanceTaskItemId;
    }

    public void setMaintenanceTaskItemId(Long maintenanceTaskItemId) {
        this.maintenanceTaskItemId = maintenanceTaskItemId;
    }

    public Long getMaterialId() {
        return materialId;
    }

    public void setMaterialId(Long materialId) {
        this.materialId = materialId;
    }

    public String getMaterialCodeSnapshot() {
        return materialCodeSnapshot;
    }

    public void setMaterialCodeSnapshot(String materialCodeSnapshot) {
        this.materialCodeSnapshot = materialCodeSnapshot;
    }

    public String getMaterialNameSnapshot() {
        return materialNameSnapshot;
    }

    public void setMaterialNameSnapshot(String materialNameSnapshot) {
        this.materialNameSnapshot = materialNameSnapshot;
    }

    public String getSpecificationSnapshot() {
        return specificationSnapshot;
    }

    public void setSpecificationSnapshot(String specificationSnapshot) {
        this.specificationSnapshot = specificationSnapshot;
    }

    public Long getWarehouseId() {
        return warehouseId;
    }

    public void setWarehouseId(Long warehouseId) {
        this.warehouseId = warehouseId;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public void setQuantity(BigDecimal quantity) {
        this.quantity = quantity;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public BigDecimal getUnitCost() {
        return unitCost;
    }

    public void setUnitCost(BigDecimal unitCost) {
        this.unitCost = unitCost;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public Long getInventoryTransactionId() {
        return inventoryTransactionId;
    }

    public void setInventoryTransactionId(Long inventoryTransactionId) {
        this.inventoryTransactionId = inventoryTransactionId;
    }

    public String getIssueStatus() {
        return issueStatus;
    }

    public void setIssueStatus(String issueStatus) {
        this.issueStatus = issueStatus;
    }

    public LocalDateTime getIssuedAt() {
        return issuedAt;
    }

    public void setIssuedAt(LocalDateTime issuedAt) {
        this.issuedAt = issuedAt;
    }

    public Long getIssuedBy() {
        return issuedBy;
    }

    public void setIssuedBy(Long issuedBy) {
        this.issuedBy = issuedBy;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public Long getCreateBy() {
        return createBy;
    }

    public void setCreateBy(Long createBy) {
        this.createBy = createBy;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public Long getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(Long updateBy) {
        this.updateBy = updateBy;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }
}
