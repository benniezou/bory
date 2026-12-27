package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 任务-SOP 绑定换版请求（pm-spec §8.3：换版走 SUPERSEDED 留痕——旧 ACTIVE 行置
 * SUPERSEDED 并另建 ACTIVE 行，不允许静默改 sop_version_id）
 *
 * @author bory
 * @date 2026-12-27
 */
public class TaskSopSupersedeDTO
{
    /** 新 SOP 版本行ID（必填——换版的目标版本） */
    private Long newSopVersionId;
    /** 换到其他 SOP 主档时传入；为空表示同 SOP 换版本 */
    private Long newSopId;
    /** 换版原因（必填留痕，基线冻结后换版须重确认） */
    @NotBlank(message = "换版原因不能为空")
    private String reason;

    public Long getNewSopVersionId() { return newSopVersionId; }
    public void setNewSopVersionId(Long newSopVersionId) { this.newSopVersionId = newSopVersionId; }
    public Long getNewSopId() { return newSopId; }
    public void setNewSopId(Long newSopId) { this.newSopId = newSopId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
