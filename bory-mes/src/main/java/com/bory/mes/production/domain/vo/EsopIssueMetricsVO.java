package com.bory.mes.production.domain.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * FE-08 异常趋势指标（GET /mes/esop/dashboard/issue/metrics，§五）。
 * <p>
 * 复发识别两步序（J05/FE-G73，服务层实现，两步绝不可合并为一个判重）：
 * 第一步幂等去重——同一事件重复上报只计一次，键=uk_mes_esop_issue_same_source 的
 * (execution_step_id, issue_type)（无步骤挂接的单每单即一事件）；
 * 第二步复发识别——去重后的事件按 产品+工序+设备+模具+异常分类+原因 六要素分组，组内&gt;1 记复发。
 * severity 枚举 DDL 实况为 LOW/MEDIUM/HIGH/CRITICAL（默认 HIGH，FE-06 §二 SOP 类默认高），seriousCount=HIGH+CRITICAL。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public class EsopIssueMetricsVO implements Serializable
{
    private static final long serialVersionUID = 1L;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime asOfTime;
    /** BI01 时间轴=异常上报发生时间（create_time） */
    private String statAxisNote;

    /** 异常总数（时间窗内） */
    private Long issueTotal;
    /** 严重异常数（severity IN HIGH/CRITICAL） */
    private Long seriousCount;
    /** 复发异常数（两步序结果，非重复上报） */
    private Long recurrenceCount;
    /** 平均处理时长（小时）：handled_time-create_time，仅已处理单 */
    private BigDecimal avgHandleHours;
    /** avgHandleHours 样本量（§五规则①：均值须与严重度/样本量同屏） */
    private Long avgHandleHoursSampleCount;
    /** avgHandleHours 取数时刻与样本口径（BI01/§五规则①） */
    private String avgHandleHoursNote;
    /** 超期未关闭数（SLA 无权威载体，一期 72h 临时边界，见 overdueCaliberNote） */
    private Long overdueUnclosedCount;
    private Long overdueHoursUsed;
    private String overdueCaliberNote;
    /** 阻断次数（blocking_level L1/L2 开单数；解除/阻断事件无独立载体 FE-G49） */
    private Long blockCount;
    /** 恢复次数——一期无恢复事件表（FE-G49 恢复确认记录无表），恒 null，配套 note 声明 */
    private Long resumeCount;
    private String resumeCaliberNote;
    /** 待恢复（子态 PENDING_RESUME）单数，resume 无事件载体时的现状代理指标 */
    private Long pendingResumeCount;
    /** 去重口径（第一步） */
    private String dedupCaliberNote;
    /** 复发口径（第二步，六要素） */
    private String recurrenceCaliberNote;

    /** 异常分类分布（一期载体=mes_esop_issue 四类型；其余族走登记层引用无表 FE-G47） */
    private List<TypeCount> categoryDistribution = new ArrayList<>();
    /** 处理时长分桶（0-4h / 4-24h / 1-3d / >3d，仅已处理单） */
    private DurationDistribution handleDurationDistribution;

    private List<String> notes = new ArrayList<>();

    /** 分类计数行 */
    public static class TypeCount implements Serializable
    {
        private static final long serialVersionUID = 1L;
        private String issueType;
        private Long cnt;

        public String getIssueType() { return issueType; }
        public void setIssueType(String issueType) { this.issueType = issueType; }
        public Long getCnt() { return cnt; }
        public void setCnt(Long cnt) { this.cnt = cnt; }
    }

    /** 时长分桶（左闭右开） */
    public static class DurationDistribution implements Serializable
    {
        private static final long serialVersionUID = 1L;
        private Long bucket0To4h;
        private Long bucket4To24h;
        private Long bucket1To3d;
        private Long bucketOver3d;
        /** 样本=handled_time 非空的单 */
        private String caliberNote;

        public Long getBucket0To4h() { return bucket0To4h; }
        public void setBucket0To4h(Long bucket0To4h) { this.bucket0To4h = bucket0To4h; }
        public Long getBucket4To24h() { return bucket4To24h; }
        public void setBucket4To24h(Long bucket4To24h) { this.bucket4To24h = bucket4To24h; }
        public Long getBucket1To3d() { return bucket1To3d; }
        public void setBucket1To3d(Long bucket1To3d) { this.bucket1To3d = bucket1To3d; }
        public Long getBucketOver3d() { return bucketOver3d; }
        public void setBucketOver3d(Long bucketOver3d) { this.bucketOver3d = bucketOver3d; }
        public String getCaliberNote() { return caliberNote; }
        public void setCaliberNote(String caliberNote) { this.caliberNote = caliberNote; }
    }

    public LocalDateTime getAsOfTime() { return asOfTime; }
    public void setAsOfTime(LocalDateTime asOfTime) { this.asOfTime = asOfTime; }

    public String getStatAxisNote() { return statAxisNote; }
    public void setStatAxisNote(String statAxisNote) { this.statAxisNote = statAxisNote; }

    public Long getIssueTotal() { return issueTotal; }
    public void setIssueTotal(Long issueTotal) { this.issueTotal = issueTotal; }

    public Long getSeriousCount() { return seriousCount; }
    public void setSeriousCount(Long seriousCount) { this.seriousCount = seriousCount; }

    public Long getRecurrenceCount() { return recurrenceCount; }
    public void setRecurrenceCount(Long recurrenceCount) { this.recurrenceCount = recurrenceCount; }

    public BigDecimal getAvgHandleHours() { return avgHandleHours; }
    public void setAvgHandleHours(BigDecimal avgHandleHours) { this.avgHandleHours = avgHandleHours; }

    public Long getAvgHandleHoursSampleCount() { return avgHandleHoursSampleCount; }
    public void setAvgHandleHoursSampleCount(Long avgHandleHoursSampleCount) { this.avgHandleHoursSampleCount = avgHandleHoursSampleCount; }

    public String getAvgHandleHoursNote() { return avgHandleHoursNote; }
    public void setAvgHandleHoursNote(String avgHandleHoursNote) { this.avgHandleHoursNote = avgHandleHoursNote; }

    public Long getOverdueUnclosedCount() { return overdueUnclosedCount; }
    public void setOverdueUnclosedCount(Long overdueUnclosedCount) { this.overdueUnclosedCount = overdueUnclosedCount; }

    public Long getOverdueHoursUsed() { return overdueHoursUsed; }
    public void setOverdueHoursUsed(Long overdueHoursUsed) { this.overdueHoursUsed = overdueHoursUsed; }

    public String getOverdueCaliberNote() { return overdueCaliberNote; }
    public void setOverdueCaliberNote(String overdueCaliberNote) { this.overdueCaliberNote = overdueCaliberNote; }

    public Long getBlockCount() { return blockCount; }
    public void setBlockCount(Long blockCount) { this.blockCount = blockCount; }

    public Long getResumeCount() { return resumeCount; }
    public void setResumeCount(Long resumeCount) { this.resumeCount = resumeCount; }

    public String getResumeCaliberNote() { return resumeCaliberNote; }
    public void setResumeCaliberNote(String resumeCaliberNote) { this.resumeCaliberNote = resumeCaliberNote; }

    public Long getPendingResumeCount() { return pendingResumeCount; }
    public void setPendingResumeCount(Long pendingResumeCount) { this.pendingResumeCount = pendingResumeCount; }

    public String getDedupCaliberNote() { return dedupCaliberNote; }
    public void setDedupCaliberNote(String dedupCaliberNote) { this.dedupCaliberNote = dedupCaliberNote; }

    public String getRecurrenceCaliberNote() { return recurrenceCaliberNote; }
    public void setRecurrenceCaliberNote(String recurrenceCaliberNote) { this.recurrenceCaliberNote = recurrenceCaliberNote; }

    public List<TypeCount> getCategoryDistribution() { return categoryDistribution; }
    public void setCategoryDistribution(List<TypeCount> categoryDistribution) { this.categoryDistribution = categoryDistribution; }

    public DurationDistribution getHandleDurationDistribution() { return handleDurationDistribution; }
    public void setHandleDurationDistribution(DurationDistribution handleDurationDistribution) { this.handleDurationDistribution = handleDurationDistribution; }

    public List<String> getNotes() { return notes; }
    public void setNotes(List<String> notes) { this.notes = notes; }
}
