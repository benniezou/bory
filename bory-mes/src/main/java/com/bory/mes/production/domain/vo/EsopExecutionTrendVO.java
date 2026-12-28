package com.bory.mes.production.domain.vo;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * FE-08 执行趋势按日序列（GET /mes/esop/dashboard/execution/trend）。
 * <p>
 * BI01：时间轴口径=执行发生时间（mes_esop_execution.start_time），非报工/关闭时间，响应 statAxisNote 明示；
 * BI03：TEST 模拟挂接执行不进任何日线。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public class EsopExecutionTrendVO implements Serializable
{
    private static final long serialVersionUID = 1L;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dateFrom;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dateTo;
    /** BI01 时间轴口径声明 */
    private String statAxisNote;
    /** BI03/BI04 口径 */
    private String caliberNote;

    private List<TrendDay> days = new ArrayList<>();

    /** 单日：执行数/完成数/异常数（完成/异常两条线数据源） */
    public static class TrendDay implements Serializable
    {
        private static final long serialVersionUID = 1L;

        @JsonFormat(pattern = "yyyy-MM-dd")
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

    public LocalDate getDateFrom() { return dateFrom; }
    public void setDateFrom(LocalDate dateFrom) { this.dateFrom = dateFrom; }

    public LocalDate getDateTo() { return dateTo; }
    public void setDateTo(LocalDate dateTo) { this.dateTo = dateTo; }

    public String getStatAxisNote() { return statAxisNote; }
    public void setStatAxisNote(String statAxisNote) { this.statAxisNote = statAxisNote; }

    public String getCaliberNote() { return caliberNote; }
    public void setCaliberNote(String caliberNote) { this.caliberNote = caliberNote; }

    public List<TrendDay> getDays() { return days; }
    public void setDays(List<TrendDay> days) { this.days = days; }
}
