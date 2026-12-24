package com.bory.scm.supplier.supply.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 供应商物料合作关系（表 scm_supplier_material）。
 */
@TableName("scm_supplier_material")
public class ScmSupplierMaterial implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String supplierMaterialCode;
    private Long supplierId;
    private Long materialId;
    private String cooperationType;
    private String cooperationStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime firstCooperationAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime lastCooperationAt;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSupplierMaterialCode() { return supplierMaterialCode; }
    public void setSupplierMaterialCode(String supplierMaterialCode) { this.supplierMaterialCode = supplierMaterialCode; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }
    public String getCooperationType() { return cooperationType; }
    public void setCooperationType(String cooperationType) { this.cooperationType = cooperationType; }
    public String getCooperationStatus() { return cooperationStatus; }
    public void setCooperationStatus(String cooperationStatus) { this.cooperationStatus = cooperationStatus; }
    public LocalDateTime getFirstCooperationAt() { return firstCooperationAt; }
    public void setFirstCooperationAt(LocalDateTime firstCooperationAt) { this.firstCooperationAt = firstCooperationAt; }
    public LocalDateTime getLastCooperationAt() { return lastCooperationAt; }
    public void setLastCooperationAt(LocalDateTime lastCooperationAt) { this.lastCooperationAt = lastCooperationAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
