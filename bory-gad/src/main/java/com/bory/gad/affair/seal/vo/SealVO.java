package com.bory.gad.affair.seal.vo;

/** 印章档案视图（V2.1：无保管人姓名，编码只读，图片走公共附件关系）。 */
public class SealVO {

    private String id;

    private String sealCode;

    private String sealName;

    private String sealType;

    private String custodianEmployeeId;

    private String locationId;

    private String sealStatus;

    private String imageFileRelationId;

    private SealFileVO sealImage;

    private String remark;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getSealCode() { return sealCode; }
    public void setSealCode(String sealCode) { this.sealCode = sealCode; }
    public String getSealName() { return sealName; }
    public void setSealName(String sealName) { this.sealName = sealName; }
    public String getSealType() { return sealType; }
    public void setSealType(String sealType) { this.sealType = sealType; }
    public String getCustodianEmployeeId() { return custodianEmployeeId; }
    public void setCustodianEmployeeId(String custodianEmployeeId) { this.custodianEmployeeId = custodianEmployeeId; }
    public String getLocationId() { return locationId; }
    public void setLocationId(String locationId) { this.locationId = locationId; }
    public String getSealStatus() { return sealStatus; }
    public void setSealStatus(String sealStatus) { this.sealStatus = sealStatus; }
    public String getImageFileRelationId() { return imageFileRelationId; }
    public void setImageFileRelationId(String imageFileRelationId) { this.imageFileRelationId = imageFileRelationId; }
    public SealFileVO getSealImage() { return sealImage; }
    public void setSealImage(SealFileVO sealImage) { this.sealImage = sealImage; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
