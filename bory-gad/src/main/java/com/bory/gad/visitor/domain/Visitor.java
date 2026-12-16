package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD 访客档案（表 gad_visitor，低敏主体）。
 *
 * <p>visitor_status 仅 ACTIVE / MERGED 两值；source 仅 VERIFIED_ON_SITE / LEGACY_IMPORT 两值。
 */
@TableName("gad_visitor")
public class Visitor implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_ACTIVE = "ACTIVE";

    public static final String STATUS_MERGED = "MERGED";

    public static final String SOURCE_VERIFIED_ON_SITE = "VERIFIED_ON_SITE";

    public static final String SOURCE_LEGACY_IMPORT = "LEGACY_IMPORT";

    public static final String CATEGORY_CUSTOMER = "CUSTOMER";

    public static final String CATEGORY_SUPPLIER = "SUPPLIER";

    public static final String CATEGORY_PARTNER = "PARTNER";

    public static final String CATEGORY_GOVERNMENT = "GOVERNMENT";

    public static final String CATEGORY_OTHER = "OTHER";

    public static final String NUMBER_BUSINESS_TYPE = "GAD_VISITOR";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("visitor_code")
    private String visitorCode;

    @TableField("visitor_name")
    private String visitorName;

    @TableField("unit_name")
    private String unitName;

    @TableField("visitor_category")
    private String visitorCategory;

    @TableField("mobile_enc")
    private String mobileEnc;

    @TableField("mobile_hash")
    private String mobileHash;

    @TableField("visitor_status")
    private String visitorStatus;

    @TableField("merged_into_id")
    private Long mergedIntoId;

    @TableField("source")
    private String source;

    @TableField("first_verified_at")
    private LocalDateTime firstVerifiedAt;

    @TableField("anonymized_at")
    private LocalDateTime anonymizedAt;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @Version
    @TableField("version_no")
    private Integer versionNo;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getVisitorCode() { return visitorCode; }
    public void setVisitorCode(String visitorCode) { this.visitorCode = visitorCode; }
    public String getVisitorName() { return visitorName; }
    public void setVisitorName(String visitorName) { this.visitorName = visitorName; }
    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }
    public String getVisitorCategory() { return visitorCategory; }
    public void setVisitorCategory(String visitorCategory) { this.visitorCategory = visitorCategory; }
    public String getMobileEnc() { return mobileEnc; }
    public void setMobileEnc(String mobileEnc) { this.mobileEnc = mobileEnc; }
    public String getMobileHash() { return mobileHash; }
    public void setMobileHash(String mobileHash) { this.mobileHash = mobileHash; }
    public String getVisitorStatus() { return visitorStatus; }
    public void setVisitorStatus(String visitorStatus) { this.visitorStatus = visitorStatus; }
    public Long getMergedIntoId() { return mergedIntoId; }
    public void setMergedIntoId(Long mergedIntoId) { this.mergedIntoId = mergedIntoId; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public LocalDateTime getFirstVerifiedAt() { return firstVerifiedAt; }
    public void setFirstVerifiedAt(LocalDateTime firstVerifiedAt) { this.firstVerifiedAt = firstVerifiedAt; }
    public LocalDateTime getAnonymizedAt() { return anonymizedAt; }
    public void setAnonymizedAt(LocalDateTime anonymizedAt) { this.anonymizedAt = anonymizedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
