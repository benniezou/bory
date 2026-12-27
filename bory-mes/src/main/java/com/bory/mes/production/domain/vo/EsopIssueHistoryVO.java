package com.bory.mes.production.domain.vo;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * ESOP 异常处置时间线节点（GET /mes/esop/exception/{id}/history，§3.2.9/FE-T51）。
 * <p>
 * 多轮状态历史无载体（FE-G47/G63：无状态日志表，26 表冻结外不建新表），本端点为
 * <b>单轮重建</b>：从 mes_esop_issue 实体留痕字段（reassign/handled/review/closed 各 by/time/reason）
 * 依流程顺序重建，仅 done=true 的节点有精确时刻；无留痕的环节 time/operator 为空并以 note 说明。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public class EsopIssueHistoryVO implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 节点码（REPORTED/ASSIGNED/REASSIGNED/PROCESSING/REVIEW/CLOSE/REOPEN） */
    private String node;
    /** 节点名（展示口径） */
    private String nodeName;
    /** 是否已发生（留痕字段有值即 true） */
    private Boolean done;
    /** 发生时刻（首次指派等无时刻载体的环节为 null） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime time;
    /** 操作人（无 by 载体的环节为 null） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long operatorId;
    /** 说明/理由（改派理由、复核意见、关闭/无效关闭理由、留痕缺口说明） */
    private String note;

    public String getNode() { return node; }
    public void setNode(String node) { this.node = node; }

    public String getNodeName() { return nodeName; }
    public void setNodeName(String nodeName) { this.nodeName = nodeName; }

    public Boolean getDone() { return done; }
    public void setDone(Boolean done) { this.done = done; }

    public LocalDateTime getTime() { return time; }
    public void setTime(LocalDateTime time) { this.time = time; }

    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
