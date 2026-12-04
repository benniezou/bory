package com.bory.qc.domain;

import java.time.LocalDate;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 纠正与预防措施 CAPA，对应数据库表 quality_capa
 * <p>
 * V1 仅建表与实体映射，Service 与页面留到 V1.5；
 * 表结构已按「纠正/预防 × 问题描述/根因/围堵/长期措施/验证」设计完整。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("quality_capa")
public class QcCapa extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** CAPA编号（CAPA + yyyyMM + 4位流水） */
    private String capaNo;

    /** 关联不合格品单ID（quality_ncr.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ncrId;

    /** 措施类型：CORRECTIVE/PREVENTIVE */
    private String capaType;

    /** 问题描述与背景 */
    private String problemDesc;

    /** 根本原因深度分析 */
    private String rootCauseAnalysis;

    /** 围堵/临时遏制措施 */
    private String containmentAction;

    /** 长期纠正/预防行动计划 */
    private String correctiveAction;

    /** 责任人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    /** 责任人姓名 */
    private String ownerName;

    /** 责任部门ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 责任供应商ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    /** 计划完成日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dueDate;

    /** 实际完成日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate actualFinishDate;

    /** 效果验证结论 */
    private String verificationResult;

    /** 验证人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long verifierId;

    /** 验证时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date verifiedAt;

    /** 状态：OPEN/IN_PROGRESS/VERIFYING/CLOSED */
    private String capaStatus;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCapaNo() { return capaNo; }
    public void setCapaNo(String capaNo) { this.capaNo = capaNo; }

    public Long getNcrId() { return ncrId; }
    public void setNcrId(Long ncrId) { this.ncrId = ncrId; }

    public String getCapaType() { return capaType; }
    public void setCapaType(String capaType) { this.capaType = capaType; }

    public String getProblemDesc() { return problemDesc; }
    public void setProblemDesc(String problemDesc) { this.problemDesc = problemDesc; }

    public String getRootCauseAnalysis() { return rootCauseAnalysis; }
    public void setRootCauseAnalysis(String rootCauseAnalysis) { this.rootCauseAnalysis = rootCauseAnalysis; }

    public String getContainmentAction() { return containmentAction; }
    public void setContainmentAction(String containmentAction) { this.containmentAction = containmentAction; }

    public String getCorrectiveAction() { return correctiveAction; }
    public void setCorrectiveAction(String correctiveAction) { this.correctiveAction = correctiveAction; }

    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }

    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }

    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }

    public LocalDate getActualFinishDate() { return actualFinishDate; }
    public void setActualFinishDate(LocalDate actualFinishDate) { this.actualFinishDate = actualFinishDate; }

    public String getVerificationResult() { return verificationResult; }
    public void setVerificationResult(String verificationResult) { this.verificationResult = verificationResult; }

    public Long getVerifierId() { return verifierId; }
    public void setVerifierId(Long verifierId) { this.verifierId = verifierId; }

    public Date getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Date verifiedAt) { this.verifiedAt = verifiedAt; }

    public String getCapaStatus() { return capaStatus; }
    public void setCapaStatus(String capaStatus) { this.capaStatus = capaStatus; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
