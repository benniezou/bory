package com.bory.pmc.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.bory.pmc.domain.PmcScheduleCalendar;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 工作日历行 VO（前端日历视图按 车间×日期 渲染）
 * <p>
 * 嵌套类：WorkshopOption 是车间下拉项（site 只读）；DayCapacity 是
 * 车间×日期的 WORK 产能聚合行（排程引擎与负荷视图共用的只读事实）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcCalendarVO
{
    /** 主键ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 车间/产线地点ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long siteId;

    /** 车间/产线编码快照 */
    private String siteCode;

    /** 车间/产线名称快照 */
    private String siteName;

    /** 日历日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate calendarDate;

    /** 班次编码（字典 erp_pmc_shift_code） */
    private String shiftCode;

    /** 日期类型：WORK/REST/HOLIDAY（字典 erp_pmc_calendar_day_type） */
    private String dayType;

    /** 本班次标准产能（0=不排产） */
    private BigDecimal capacityQty;

    /** 备注 */
    private String remark;

    public static PmcCalendarVO of(PmcScheduleCalendar row)
    {
        PmcCalendarVO vo = new PmcCalendarVO();
        vo.setId(row.getId());
        vo.setSiteId(row.getSiteId());
        vo.setSiteCode(row.getSiteCode());
        vo.setSiteName(row.getSiteName());
        vo.setCalendarDate(row.getCalendarDate());
        vo.setShiftCode(row.getShiftCode());
        vo.setDayType(row.getDayType());
        vo.setCapacityQty(row.getCapacityQty());
        vo.setRemark(row.getRemark());
        return vo;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }

    public String getSiteCode() { return siteCode; }
    public void setSiteCode(String siteCode) { this.siteCode = siteCode; }

    public String getSiteName() { return siteName; }
    public void setSiteName(String siteName) { this.siteName = siteName; }

    public LocalDate getCalendarDate() { return calendarDate; }
    public void setCalendarDate(LocalDate calendarDate) { this.calendarDate = calendarDate; }

    public String getShiftCode() { return shiftCode; }
    public void setShiftCode(String shiftCode) { this.shiftCode = shiftCode; }

    public String getDayType() { return dayType; }
    public void setDayType(String dayType) { this.dayType = dayType; }

    public BigDecimal getCapacityQty() { return capacityQty; }
    public void setCapacityQty(BigDecimal capacityQty) { this.capacityQty = capacityQty; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    /**
     * 车间下拉项（site 只读投影）。primaryUsage 用于前端提示该车间是否已标 PRODUCTION。
     */
    public static class WorkshopOption
    {
        /** 车间/产线地点ID */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long siteId;

        /** 车间编码 */
        private String siteCode;

        /** 车间名称 */
        private String siteName;

        /** 站点主要用途（字典 erp_site_usage） */
        private String primaryUsage;

        public Long getSiteId() { return siteId; }
        public void setSiteId(Long siteId) { this.siteId = siteId; }

        public String getSiteCode() { return siteCode; }
        public void setSiteCode(String siteCode) { this.siteCode = siteCode; }

        public String getSiteName() { return siteName; }
        public void setSiteName(String siteName) { this.siteName = siteName; }

        public String getPrimaryUsage() { return primaryUsage; }
        public void setPrimaryUsage(String primaryUsage) { this.primaryUsage = primaryUsage; }
    }

    /**
     * 车间×日期的产能聚合行：workQty=当日 WORK 班次产能合计；
     * restFlag=1 表示当日存在 REST/HOLIDAY 行（显式不排产）；
     * 结果集里没有出现某日 = 该日未维护，排程按「标准工作日 + 该车间 WORK 日均产能」兜底。
     */
    public static class DayCapacity
    {
        /** 车间地点ID */
        private Long siteId;

        /** 日期 */
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate calendarDate;

        /** 当日 WORK 班次产能合计 */
        private BigDecimal workQty;

        /** 当日是否存在非 WORK 行（1=有） */
        private Integer restFlag;

        public Long getSiteId() { return siteId; }
        public void setSiteId(Long siteId) { this.siteId = siteId; }

        public LocalDate getCalendarDate() { return calendarDate; }
        public void setCalendarDate(LocalDate calendarDate) { this.calendarDate = calendarDate; }

        public BigDecimal getWorkQty() { return workQty; }
        public void setWorkQty(BigDecimal workQty) { this.workQty = workQty; }

        public Integer getRestFlag() { return restFlag; }
        public void setRestFlag(Integer restFlag) { this.restFlag = restFlag; }
    }
}
