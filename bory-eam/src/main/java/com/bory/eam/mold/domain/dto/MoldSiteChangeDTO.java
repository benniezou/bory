package com.bory.eam.mold.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 位置移动入参（design §5.5：写 mold_location_log，前后值 + 原因）
 *
 * @author bory
 * @date 2026-12-05
 */
public class MoldSiteChangeDTO
{
    /** 新存放地点ID（必须存在且启用；名称快照由后端按全路径回填） */
    @NotNull(message = "存放地点不能为空")
    private Long siteId;

    /** 变更原因（写位置日志） */
    @NotBlank(message = "变更原因不能为空")
    @Size(max = 200, message = "变更原因长度不能超过200个字符")
    private String changeReason;

    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
