package com.bory.pm.domain.dto;

/**
 * 任务-SOP 基线冻结请求（pm-spec §8.3：阶段门评审通过回调触发；写 sop_version_id +
 * frozen_at/frozen_by，锁版时机=基线冻结而非任务创建）
 *
 * @author bory
 * @date 2026-12-27
 */
public class TaskSopFreezeDTO
{
    /** 冻结时锁定的 SOP 版本行ID（ACTIVE 绑定行 sop_version_id 为空时写入） */
    private Long sopVersionId;
    /** 冻结说明（可选，追加到 remark 留痕） */
    private String remark;

    public Long getSopVersionId() { return sopVersionId; }
    public void setSopVersionId(Long sopVersionId) { this.sopVersionId = sopVersionId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
