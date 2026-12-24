package com.bory.scm.supplier.source.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 实际生产地点（表 scm_supplier_source_site），独立于供应商地点。
 */
@TableName("scm_supplier_source_site")
public class ScmSupplierSourceSite implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long sourceId;
    private String sourceSiteCode;
    @TableField(value = "source_site_name", updateStrategy = FieldStrategy.ALWAYS)
    private String sourceSiteName;
    @TableField(value = "country_code", updateStrategy = FieldStrategy.ALWAYS)
    private String countryCode;
    @TableField(value = "province", updateStrategy = FieldStrategy.ALWAYS)
    private String province;
    @TableField(value = "city", updateStrategy = FieldStrategy.ALWAYS)
    private String city;
    @TableField(value = "address", updateStrategy = FieldStrategy.ALWAYS)
    private String address;
    @TableField(value = "production_scope", updateStrategy = FieldStrategy.ALWAYS)
    private String productionScope;
    private String verificationStatus;
    private String siteStatus;
    private Long currentVersionId;
    private Integer version;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public String getSourceSiteCode() { return sourceSiteCode; }
    public void setSourceSiteCode(String sourceSiteCode) { this.sourceSiteCode = sourceSiteCode; }
    public String getSourceSiteName() { return sourceSiteName; }
    public void setSourceSiteName(String sourceSiteName) { this.sourceSiteName = sourceSiteName; }
    public String getCountryCode() { return countryCode; }
    public void setCountryCode(String countryCode) { this.countryCode = countryCode; }
    public String getProvince() { return province; }
    public void setProvince(String province) { this.province = province; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getProductionScope() { return productionScope; }
    public void setProductionScope(String productionScope) { this.productionScope = productionScope; }
    public String getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(String verificationStatus) { this.verificationStatus = verificationStatus; }
    public String getSiteStatus() { return siteStatus; }
    public void setSiteStatus(String siteStatus) { this.siteStatus = siteStatus; }
    public Long getCurrentVersionId() { return currentVersionId; }
    public void setCurrentVersionId(Long currentVersionId) { this.currentVersionId = currentVersionId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
