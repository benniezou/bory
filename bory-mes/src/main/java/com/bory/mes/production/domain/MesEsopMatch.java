package com.bory.mes.production.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * ESOP 匹配主记录（mes_esop_match，规格 §3.2.2）——request_key 幂等 + 五态 + 三计数。
 * <p>
 * 一次请求一次终态（SUCCESS/EMPTY/CONFLICT/INCOMPLETE_CONTEXT/ERROR）；
 * request_key 由调用方生成、重试不变（uk 挡插入=幂等零写），重新匹配=新 key 新行不覆盖历史（8.8/Z06）。
 * context_snapshot 为九要素上下文快照（LONGTEXT+三件套同构惯例 8.7），来源 ORDER_DESIGN 只读不回写（B4）。
 * match_rule_version 是算法版本，与规则快照是两个概念（M14/8.9）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@TableName("mes_esop_match")
public class MesEsopMatch extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 幂等键 uk（调用方生成，重试不变） */
    private String requestKey;

    /** FORMAL/TEST/REPLAY（BI03 排除 TEST 的载体） */
    private String matchMode;

    /** 五态终态 */
    private String matchStatus;

    /** 算法版本（如 ESOP_MATCH_V1，与规则版本分离 8.9） */
    private String matchRuleVersion;

    /** 挂接键1（正式匹配必填；管理端模拟可空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reportId;

    /** 挂接键2 + 工序锚点 */
    private Integer operationSeq;

    private String moNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long productId;
    private String productCode;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long workstationSiteId;
    private String equipmentCode;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moldId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moldUsageId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bomId;
    private String bomVersion;
    /** 一期恒空（M04） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long routingId;
    /** 一期恒空 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long routingVersionId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long operatorId;

    /** 匹配基准时刻（必需） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime contextTime;

    /** ORDER_DESIGN/MANUAL/REPLAY */
    private String contextSource;

    /** 九要素上下文快照 JSON 串 */
    private String contextSnapshot;
    private String snapshotHash;
    private String snapshotSchemaVersion;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime snapshotTime;

    private Integer candidateCount;
    private Integer selectedCount;
    private Integer conflictCount;

    private String errorCode;
    private String errorMessage;

    @Version
    @TableField("version")
    private Integer version;

    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRequestKey() { return requestKey; }
    public void setRequestKey(String requestKey) { this.requestKey = requestKey; }

    public String getMatchMode() { return matchMode; }
    public void setMatchMode(String matchMode) { this.matchMode = matchMode; }

    public String getMatchStatus() { return matchStatus; }
    public void setMatchStatus(String matchStatus) { this.matchStatus = matchStatus; }

    public String getMatchRuleVersion() { return matchRuleVersion; }
    public void setMatchRuleVersion(String matchRuleVersion) { this.matchRuleVersion = matchRuleVersion; }

    public Long getReportId() { return reportId; }
    public void setReportId(Long reportId) { this.reportId = reportId; }

    public Integer getOperationSeq() { return operationSeq; }
    public void setOperationSeq(Integer operationSeq) { this.operationSeq = operationSeq; }

    public String getMoNo() { return moNo; }
    public void setMoNo(String moNo) { this.moNo = moNo; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public String getProductCode() { return productCode; }
    public void setProductCode(String productCode) { this.productCode = productCode; }

    public Long getWorkstationSiteId() { return workstationSiteId; }
    public void setWorkstationSiteId(Long workstationSiteId) { this.workstationSiteId = workstationSiteId; }

    public String getEquipmentCode() { return equipmentCode; }
    public void setEquipmentCode(String equipmentCode) { this.equipmentCode = equipmentCode; }

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

    public Long getMoldUsageId() { return moldUsageId; }
    public void setMoldUsageId(Long moldUsageId) { this.moldUsageId = moldUsageId; }

    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }

    public String getBomVersion() { return bomVersion; }
    public void setBomVersion(String bomVersion) { this.bomVersion = bomVersion; }

    public Long getRoutingId() { return routingId; }
    public void setRoutingId(Long routingId) { this.routingId = routingId; }

    public Long getRoutingVersionId() { return routingVersionId; }
    public void setRoutingVersionId(Long routingVersionId) { this.routingVersionId = routingVersionId; }

    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }

    public LocalDateTime getContextTime() { return contextTime; }
    public void setContextTime(LocalDateTime contextTime) { this.contextTime = contextTime; }

    public String getContextSource() { return contextSource; }
    public void setContextSource(String contextSource) { this.contextSource = contextSource; }

    public String getContextSnapshot() { return contextSnapshot; }
    public void setContextSnapshot(String contextSnapshot) { this.contextSnapshot = contextSnapshot; }

    public String getSnapshotHash() { return snapshotHash; }
    public void setSnapshotHash(String snapshotHash) { this.snapshotHash = snapshotHash; }

    public String getSnapshotSchemaVersion() { return snapshotSchemaVersion; }
    public void setSnapshotSchemaVersion(String snapshotSchemaVersion) { this.snapshotSchemaVersion = snapshotSchemaVersion; }

    public LocalDateTime getSnapshotTime() { return snapshotTime; }
    public void setSnapshotTime(LocalDateTime snapshotTime) { this.snapshotTime = snapshotTime; }

    public Integer getCandidateCount() { return candidateCount; }
    public void setCandidateCount(Integer candidateCount) { this.candidateCount = candidateCount; }

    public Integer getSelectedCount() { return selectedCount; }
    public void setSelectedCount(Integer selectedCount) { this.selectedCount = selectedCount; }

    public Integer getConflictCount() { return conflictCount; }
    public void setConflictCount(Integer conflictCount) { this.conflictCount = conflictCount; }

    public String getErrorCode() { return errorCode; }
    public void setErrorCode(String errorCode) { this.errorCode = errorCode; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
