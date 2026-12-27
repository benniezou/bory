package com.bory.mes.production.domain.dto;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * FE-08 看板统计 Mapper 行投影容器（只读聚合行，非表实体；XML resultType 以
 * {@code com.bory.mes.production.domain.dto.EsopDashboardRows$XxxRow} 引用）。
 *
 * @author bory
 * @date 2026-12-28
 */
public final class EsopDashboardRows
{
    private EsopDashboardRows()
    {
    }

    /** 执行状态计数行（BI03：TEST 匹配挂接的执行已在 SQL 排除） */
    public static class ExecStatusCountRow implements Serializable
    {
        private static final long serialVersionUID = 1L;
        private String statusCode;
        private Long cnt;

        public String getStatusCode() { return statusCode; }
        public void setStatusCode(String statusCode) { this.statusCode = statusCode; }
        public Long getCnt() { return cnt; }
        public void setCnt(Long cnt) { this.cnt = cnt; }
    }

    /** 必需步骤聚合行（R_s 分子分母，分母=快照 required_flag=1，BI05/V09） */
    public static class RequiredStepRow implements Serializable
    {
        private static final long serialVersionUID = 1L;
        private Long requiredTotal;
        private Long requiredDone;

        public Long getRequiredTotal() { return requiredTotal; }
        public void setRequiredTotal(Long requiredTotal) { this.requiredTotal = requiredTotal; }
        public Long getRequiredDone() { return requiredDone; }
        public void setRequiredDone(Long requiredDone) { this.requiredDone = requiredDone; }
    }

    /** 维度执行统计行（R_e 分子分母 + 完成数） */
    public static class DimExecRow implements Serializable
    {
        private static final long serialVersionUID = 1L;
        private String dimValue;
        private Long execCount;
        private Long completedCount;
        private Long exceptionCount;

        public String getDimValue() { return dimValue; }
        public void setDimValue(String dimValue) { this.dimValue = dimValue; }
        public Long getExecCount() { return execCount; }
        public void setExecCount(Long execCount) { this.execCount = execCount; }
        public Long getCompletedCount() { return completedCount; }
        public void setCompletedCount(Long completedCount) { this.completedCount = completedCount; }
        public Long getExceptionCount() { return exceptionCount; }
        public void setExceptionCount(Long exceptionCount) { this.exceptionCount = exceptionCount; }
    }

    /** 维度必需步骤统计行（R_s 分组） */
    public static class DimStepReqRow implements Serializable
    {
        private static final long serialVersionUID = 1L;
        private String dimValue;
        private Long requiredTotal;
        private Long requiredDone;

        public String getDimValue() { return dimValue; }
        public void setDimValue(String dimValue) { this.dimValue = dimValue; }
        public Long getRequiredTotal() { return requiredTotal; }
        public void setRequiredTotal(Long requiredTotal) { this.requiredTotal = requiredTotal; }
        public Long getRequiredDone() { return requiredDone; }
        public void setRequiredDone(Long requiredDone) { this.requiredDone = requiredDone; }
    }

    /** 安全关键候选步骤聚合行（required_flag=1 步骤按 维度×冻结版本×步骤 聚合；安全关键子集由服务层经 SOP 只读端口判定，BI05） */
    public static class SafetyStepAggRow implements Serializable
    {
        private static final long serialVersionUID = 1L;
        private String dimValue;
        private Long sopVersionId;
        private Long sopStepId;
        private Long executedCount;
        private Long abnormalCount;
        private Long notExecutedCount;

        public String getDimValue() { return dimValue; }
        public void setDimValue(String dimValue) { this.dimValue = dimValue; }
        public Long getSopVersionId() { return sopVersionId; }
        public void setSopVersionId(Long sopVersionId) { this.sopVersionId = sopVersionId; }
        public Long getSopStepId() { return sopStepId; }
        public void setSopStepId(Long sopStepId) { this.sopStepId = sopStepId; }
        public Long getExecutedCount() { return executedCount; }
        public void setExecutedCount(Long executedCount) { this.executedCount = executedCount; }
        public Long getAbnormalCount() { return abnormalCount; }
        public void setAbnormalCount(Long abnormalCount) { this.abnormalCount = abnormalCount; }
        public Long getNotExecutedCount() { return notExecutedCount; }
        public void setNotExecutedCount(Long notExecutedCount) { this.notExecutedCount = notExecutedCount; }
    }

    /** 按日趋势行（时间轴=执行 start_time，BI01） */
    public static class TrendDayRow implements Serializable
    {
        private static final long serialVersionUID = 1L;
        private LocalDate statDate;
        private Long executionCount;
        private Long completedCount;
        private Long exceptionCount;

        public LocalDate getStatDate() { return statDate; }
        public void setStatDate(LocalDate statDate) { this.statDate = statDate; }
        public Long getExecutionCount() { return executionCount; }
        public void setExecutionCount(Long executionCount) { this.executionCount = executionCount; }
        public Long getCompletedCount() { return completedCount; }
        public void setCompletedCount(Long completedCount) { this.completedCount = completedCount; }
        public Long getExceptionCount() { return exceptionCount; }
        public void setExceptionCount(Long exceptionCount) { this.exceptionCount = exceptionCount; }
    }

    /** 异常单汇总行（serious=severity IN (HIGH,CRITICAL)；block=blocking_level L1/L2；复发在 Java 两步算，见服务注释） */
    public static class IssueSummaryRow implements Serializable
    {
        private static final long serialVersionUID = 1L;
        private Long issueTotal;
        private Long seriousCount;
        private Long blockCount;
        private Long pendingResumeCount;
        private Long overdueUnclosedCount;
        private Long handledCount;
        private Long totalHandleSeconds;
        private Long bucket0To4h;
        private Long bucket4To24h;
        private Long bucket1To3d;
        private Long bucketOver3d;

        public Long getIssueTotal() { return issueTotal; }
        public void setIssueTotal(Long issueTotal) { this.issueTotal = issueTotal; }
        public Long getSeriousCount() { return seriousCount; }
        public void setSeriousCount(Long seriousCount) { this.seriousCount = seriousCount; }
        public Long getBlockCount() { return blockCount; }
        public void setBlockCount(Long blockCount) { this.blockCount = blockCount; }
        public Long getPendingResumeCount() { return pendingResumeCount; }
        public void setPendingResumeCount(Long pendingResumeCount) { this.pendingResumeCount = pendingResumeCount; }
        public Long getOverdueUnclosedCount() { return overdueUnclosedCount; }
        public void setOverdueUnclosedCount(Long overdueUnclosedCount) { this.overdueUnclosedCount = overdueUnclosedCount; }
        public Long getHandledCount() { return handledCount; }
        public void setHandledCount(Long handledCount) { this.handledCount = handledCount; }
        public Long getTotalHandleSeconds() { return totalHandleSeconds; }
        public void setTotalHandleSeconds(Long totalHandleSeconds) { this.totalHandleSeconds = totalHandleSeconds; }
        public Long getBucket0To4h() { return bucket0To4h; }
        public void setBucket0To4h(Long bucket0To4h) { this.bucket0To4h = bucket0To4h; }
        public Long getBucket4To24h() { return bucket4To24h; }
        public void setBucket4To24h(Long bucket4To24h) { this.bucket4To24h = bucket4To24h; }
        public Long getBucket1To3d() { return bucket1To3d; }
        public void setBucket1To3d(Long bucket1To3d) { this.bucket1To3d = bucket1To3d; }
        public Long getBucketOver3d() { return bucketOver3d; }
        public void setBucketOver3d(Long bucketOver3d) { this.bucketOver3d = bucketOver3d; }
    }

    /** 异常分类分布行 */
    public static class IssueTypeCountRow implements Serializable
    {
        private static final long serialVersionUID = 1L;
        private String issueType;
        private Long cnt;

        public String getIssueType() { return issueType; }
        public void setIssueType(String issueType) { this.issueType = issueType; }
        public Long getCnt() { return cnt; }
        public void setCnt(Long cnt) { this.cnt = cnt; }
    }

    /** 异常事件原始行（复发两步序的输入：第一步按幂等键去重、第二步按六要素分组，J05/FE-G73） */
    public static class IssueEventRow implements Serializable
    {
        private static final long serialVersionUID = 1L;
        private Long issueId;
        /** 幂等键成员①（uk_mes_esop_issue_same_source 的执行步骤维度） */
        private Long executionStepId;
        /** 幂等键成员② */
        private String issueType;
        /** 六要素③异常分类（=issueType）+ ④原因 */
        private String rootCause;
        /** 六要素①产品（经 步骤→执行→match_item→match 取上下文快照，无挂接为 null） */
        private Long productId;
        /** 六要素②工序 */
        private Integer operationSeq;
        /** 六要素③设备 */
        private String equipmentCode;
        /** 六要素④模具 */
        private Long moldId;
        private LocalDateTime createTime;

        public Long getIssueId() { return issueId; }
        public void setIssueId(Long issueId) { this.issueId = issueId; }
        public Long getExecutionStepId() { return executionStepId; }
        public void setExecutionStepId(Long executionStepId) { this.executionStepId = executionStepId; }
        public String getIssueType() { return issueType; }
        public void setIssueType(String issueType) { this.issueType = issueType; }
        public String getRootCause() { return rootCause; }
        public void setRootCause(String rootCause) { this.rootCause = rootCause; }
        public Long getProductId() { return productId; }
        public void setProductId(Long productId) { this.productId = productId; }
        public Integer getOperationSeq() { return operationSeq; }
        public void setOperationSeq(Integer operationSeq) { this.operationSeq = operationSeq; }
        public String getEquipmentCode() { return equipmentCode; }
        public void setEquipmentCode(String equipmentCode) { this.equipmentCode = equipmentCode; }
        public Long getMoldId() { return moldId; }
        public void setMoldId(Long moldId) { this.moldId = moldId; }
        public LocalDateTime getCreateTime() { return createTime; }
        public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    }

    /** 覆盖场景键行（场景粒度上限 产品×工序×设备，FE-G78 一期；null=ANY 通配维度） */
    public static class ScenarioKeyRow implements Serializable
    {
        private static final long serialVersionUID = 1L;
        private Long productId;
        private Integer operationSeq;
        private String equipmentCode;

        public Long getProductId() { return productId; }
        public void setProductId(Long productId) { this.productId = productId; }
        public Integer getOperationSeq() { return operationSeq; }
        public void setOperationSeq(Integer operationSeq) { this.operationSeq = operationSeq; }
        public String getEquipmentCode() { return equipmentCode; }
        public void setEquipmentCode(String equipmentCode) { this.equipmentCode = equipmentCode; }
    }

    /** 覆盖规则场景行（ACTIVE 且在生效区间的规则按维度组合去重到 SOP 版本粒度） */
    public static class CoverageRuleRow implements Serializable
    {
        private static final long serialVersionUID = 1L;
        private Long productId;
        private Integer operationSeq;
        private String equipmentCode;
        private Long sopId;
        /** 绑定版本；null=跟随 SOP 当前有效版本 */
        private Long sopVersionId;

        public Long getProductId() { return productId; }
        public void setProductId(Long productId) { this.productId = productId; }
        public Integer getOperationSeq() { return operationSeq; }
        public void setOperationSeq(Integer operationSeq) { this.operationSeq = operationSeq; }
        public String getEquipmentCode() { return equipmentCode; }
        public void setEquipmentCode(String equipmentCode) { this.equipmentCode = equipmentCode; }
        public Long getSopId() { return sopId; }
        public void setSopId(Long sopId) { this.sopId = sopId; }
        public Long getSopVersionId() { return sopVersionId; }
        public void setSopVersionId(Long sopVersionId) { this.sopVersionId = sopVersionId; }
    }

    /** 场景键 → 稳定字符串（null 段用占位，保证分组幂等） */
    public static String scenarioKey(Long productId, Integer operationSeq, String equipmentCode)
    {
        return (productId == null ? "*" : "P" + productId) + "|"
                + (operationSeq == null ? "*" : "O" + operationSeq) + "|"
                + (equipmentCode == null || equipmentCode.isBlank() ? "*" : "E" + equipmentCode.trim());
    }
}
