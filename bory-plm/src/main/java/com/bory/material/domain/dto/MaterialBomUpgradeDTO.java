package com.bory.material.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * BOM 版本复制升版入参
 * <p>
 * 新单号与新版本号留空时由服务端生成（版本号按尾部数字自增），变更原因必填，
 * 升版会同步生成一条「待审」ECN 变更记录。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public class MaterialBomUpgradeDTO
{
    /** 源BOM主表ID */
    @NotNull(message = "源BOM主表ID不能为空")
    private Long sourceBomId;

    /** 新BOM单号，留空按源单号派生 */
    private String newBomNo;

    /** 新版本号，留空按源版本号自增 */
    private String newVersion;

    /** 变更原因 */
    @NotBlank(message = "变更原因不能为空")
    private String changeReason;

    public Long getSourceBomId() { return sourceBomId; }
    public void setSourceBomId(Long sourceBomId) { this.sourceBomId = sourceBomId; }

    public String getNewBomNo() { return newBomNo; }
    public void setNewBomNo(String newBomNo) { this.newBomNo = newBomNo; }

    public String getNewVersion() { return newVersion; }
    public void setNewVersion(String newVersion) { this.newVersion = newVersion; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("sourceBomId", getSourceBomId())
                .append("newBomNo", getNewBomNo())
                .append("newVersion", getNewVersion())
                .append("changeReason", getChangeReason())
                .toString();
    }
}
