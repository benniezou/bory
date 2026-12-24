package com.bory.gad.affair.seal.dto;

/** 印章档案新增/修改请求（V2.1：印章编码系统生成，不接受手工指定；不接收保管人姓名）。 */
public class SealUpsertRequest {

    private Long id;

    /** 仅用于拒绝手工传入；不得赋值 */
    private String sealCode;

    private String sealName;

    /** COMPANY/CONTRACT/FINANCE/LEGAL/PERSONNEL/DEPARTMENT/OTHER */
    private String sealType;

    private Long custodianEmployeeId;

    private Long locationId;

    /** 新上传临时文件ID（/api/common/v1/files/upload 返回的 fileId），保存时绑定为印章图片关系 */
    private Long imageFileId;

    /** 当前保留的印章图片关系ID（未更换且未删除时回传） */
    private Long imageFileRelationId;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSealCode() { return sealCode; }
    public void setSealCode(String sealCode) { this.sealCode = sealCode; }
    public String getSealName() { return sealName; }
    public void setSealName(String sealName) { this.sealName = sealName; }
    public String getSealType() { return sealType; }
    public void setSealType(String sealType) { this.sealType = sealType; }
    public Long getCustodianEmployeeId() { return custodianEmployeeId; }
    public void setCustodianEmployeeId(Long custodianEmployeeId) { this.custodianEmployeeId = custodianEmployeeId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public Long getImageFileId() { return imageFileId; }
    public void setImageFileId(Long imageFileId) { this.imageFileId = imageFileId; }
    public Long getImageFileRelationId() { return imageFileRelationId; }
    public void setImageFileRelationId(Long imageFileRelationId) { this.imageFileRelationId = imageFileRelationId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
