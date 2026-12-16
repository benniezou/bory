package com.bory.gad.asset.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 报废记录，对应数据库表 asset_scrap_record
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("asset_scrap_record")
public class AssetScrapRecord extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（V1固定1） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 报废单号（编码中心 ASSET_SCRAP 发号） */
    private String scrapNo;

    /** 资产ID（asset_info.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long assetId;

    /** 资产编号快照 */
    private String assetCode;

    /** 资产名称快照 */
    private String assetName;

    /** 报废日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate scrapDate;

    /** 报废原因 */
    private String scrapReason;

    /** 报废时净值快照 */
    private BigDecimal netValueAtScrap;

    /** 残值收入 */
    private BigDecimal salvageIncome;

    /** 处置去向地点ID（未填为空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long disposalSiteId;

    /** 处置去向地点全路径快照 */
    private String disposalSiteName;

    /** 审批状态：字典 erp_asset_scrap_approval */
    private String approvalStatus;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public String getScrapNo() { return scrapNo; }
    public void setScrapNo(String scrapNo) { this.scrapNo = scrapNo; }

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }

    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }

    public LocalDate getScrapDate() { return scrapDate; }
    public void setScrapDate(LocalDate scrapDate) { this.scrapDate = scrapDate; }

    public String getScrapReason() { return scrapReason; }
    public void setScrapReason(String scrapReason) { this.scrapReason = scrapReason; }

    public BigDecimal getNetValueAtScrap() { return netValueAtScrap; }
    public void setNetValueAtScrap(BigDecimal netValueAtScrap) { this.netValueAtScrap = netValueAtScrap; }

    public BigDecimal getSalvageIncome() { return salvageIncome; }
    public void setSalvageIncome(BigDecimal salvageIncome) { this.salvageIncome = salvageIncome; }

    public Long getDisposalSiteId() { return disposalSiteId; }
    public void setDisposalSiteId(Long disposalSiteId) { this.disposalSiteId = disposalSiteId; }

    public String getDisposalSiteName() { return disposalSiteName; }
    public void setDisposalSiteName(String disposalSiteName) { this.disposalSiteName = disposalSiteName; }

    public String getApprovalStatus() { return approvalStatus; }
    public void setApprovalStatus(String approvalStatus) { this.approvalStatus = approvalStatus; }
}
