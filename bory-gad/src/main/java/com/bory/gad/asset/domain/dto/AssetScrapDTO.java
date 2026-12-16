package com.bory.gad.asset.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 资产报废入参
 *
 * @author bory
 * @date 2026-12-02
 */
public class AssetScrapDTO
{
    /** 资产ID */
    @NotNull(message = "资产不能为空")
    private Long assetId;

    /** 报废日期（空则默认当天） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate scrapDate;

    /** 报废原因 */
    @NotBlank(message = "报废原因不能为空")
    @Size(max = 500, message = "报废原因长度不能超过500个字符")
    private String scrapReason;

    /** 残值收入（空按 0） */
    @DecimalMin(value = "0", message = "残值收入不能为负数")
    private BigDecimal salvageIncome;

    /** 处置去向地点ID（可选；必须是 WAREHOUSE 用途节点，design §4.11） */
    private Long disposalSiteId;

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public LocalDate getScrapDate() { return scrapDate; }
    public void setScrapDate(LocalDate scrapDate) { this.scrapDate = scrapDate; }

    public String getScrapReason() { return scrapReason; }
    public void setScrapReason(String scrapReason) { this.scrapReason = scrapReason; }

    public BigDecimal getSalvageIncome() { return salvageIncome; }
    public void setSalvageIncome(BigDecimal salvageIncome) { this.salvageIncome = salvageIncome; }

    public Long getDisposalSiteId() { return disposalSiteId; }
    public void setDisposalSiteId(Long disposalSiteId) { this.disposalSiteId = disposalSiteId; }
}
