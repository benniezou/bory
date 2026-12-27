package com.bory.mes.production.domain.vo;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * ESOP 异常恢复核验视图（POST /mes/esop/exception/{id}/resume-check，§八 CanResume 公式/FE-T49）。
 * <p>
 * CanResume = ProfessionalApproved ∧ RequiredEvidenceComplete ∧ BlockingConditionsCleared ∧ ContextRevalidated。
 * 三值判定：pass=TRUE/FALSE 为服务端可判定项；判定不了的项如实 pass=null 并在 reason 注明无载体
 * （FE-G47 多轮历史/FE-G49 跨域阻断与恢复确认载体待裁）。canResume 汇总：全真才 true，
 * 存在 false 即 false，无 false 但有 null 为 null（存在待核验项，不得仅凭本视图放行）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public class EsopResumeCheckVO implements Serializable
{
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long issueId;
    /** 主状态快照（判定上下文展示用） */
    private String issueStatus;
    /** 子状态快照 */
    private String subStatus;
    /** 关联执行当前状态（无关联执行为 null） */
    private String execStatus;
    private List<Item> items = new ArrayList<>();
    /** 三值汇总（见类注释） */
    private Boolean canResume;

    public Long getIssueId() { return issueId; }
    public void setIssueId(Long issueId) { this.issueId = issueId; }

    public String getIssueStatus() { return issueStatus; }
    public void setIssueStatus(String issueStatus) { this.issueStatus = issueStatus; }

    public String getSubStatus() { return subStatus; }
    public void setSubStatus(String subStatus) { this.subStatus = subStatus; }

    public String getExecStatus() { return execStatus; }
    public void setExecStatus(String execStatus) { this.execStatus = execStatus; }

    public List<Item> getItems() { return items; }
    public void setItems(List<Item> items) { this.items = items; }

    public Boolean getCanResume() { return canResume; }
    public void setCanResume(Boolean canResume) { this.canResume = canResume; }

    /** 单项核验（key 与前端 CAN_RESUME_ITEMS 四键对齐） */
    public static class Item implements Serializable
    {
        private static final long serialVersionUID = 1L;

        private String key;
        /** 三值：true 满足 / false 不满足 / null 无载体不可判定 */
        private Boolean pass;
        private String reason;

        public Item()
        {
        }

        public Item(String key, Boolean pass, String reason)
        {
            this.key = key;
            this.pass = pass;
            this.reason = reason;
        }

        public String getKey() { return key; }
        public void setKey(String key) { this.key = key; }

        public Boolean getPass() { return pass; }
        public void setPass(Boolean pass) { this.pass = pass; }

        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
    }
}
