package com.bory.scm.supplier.master.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 供应商联系人（表 scm_supplier_contact）。
 */
@TableName("scm_supplier_contact")
public class ScmSupplierContact implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long supplierId;
    private String contactCode;
    @TableField(value = "contact_name", updateStrategy = FieldStrategy.ALWAYS)
    private String contactName;
    @TableField(value = "contact_name_en", updateStrategy = FieldStrategy.ALWAYS)
    private String contactNameEn;
    @TableField(value = "gender_code", updateStrategy = FieldStrategy.ALWAYS)
    private String genderCode;
    @TableField(value = "mobile", updateStrategy = FieldStrategy.ALWAYS)
    private String mobile;
    @TableField(value = "telephone", updateStrategy = FieldStrategy.ALWAYS)
    private String telephone;
    @TableField(value = "email", updateStrategy = FieldStrategy.ALWAYS)
    private String email;
    @TableField(value = "position_name", updateStrategy = FieldStrategy.ALWAYS)
    private String positionName;
    @TableField(value = "department_name", updateStrategy = FieldStrategy.ALWAYS)
    private String departmentName;
    @TableField(value = "preferred_language", updateStrategy = FieldStrategy.ALWAYS)
    private String preferredLanguage;
    @TableField("is_active")
    private Integer isActive;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("effective_at")
    private LocalDateTime effectiveAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "expire_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime expireAt;
    @TableField(value = "remark", updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getContactCode() { return contactCode; }
    public void setContactCode(String contactCode) { this.contactCode = contactCode; }
    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }
    public String getContactNameEn() { return contactNameEn; }
    public void setContactNameEn(String contactNameEn) { this.contactNameEn = contactNameEn; }
    public String getGenderCode() { return genderCode; }
    public void setGenderCode(String genderCode) { this.genderCode = genderCode; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPositionName() { return positionName; }
    public void setPositionName(String positionName) { this.positionName = positionName; }
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
    public String getPreferredLanguage() { return preferredLanguage; }
    public void setPreferredLanguage(String preferredLanguage) { this.preferredLanguage = preferredLanguage; }
    public Integer getIsActive() { return isActive; }
    public void setIsActive(Integer isActive) { this.isActive = isActive; }
    public LocalDateTime getEffectiveAt() { return effectiveAt; }
    public void setEffectiveAt(LocalDateTime effectiveAt) { this.effectiveAt = effectiveAt; }
    public LocalDateTime getExpireAt() { return expireAt; }
    public void setExpireAt(LocalDateTime expireAt) { this.expireAt = expireAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
