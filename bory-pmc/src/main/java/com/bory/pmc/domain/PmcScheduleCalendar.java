package com.bory.pmc.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 工作日历（车间/产线某日某班次的可排产能），对应表 pmc_schedule_calendar
 * <p>
 * 仓库内原先没有工作日历（只有 Quartz 自带的 QRTZ_CALENDARS，与生产无关），本表为新建。
 * capacityQty=0 或 dayType 非 WORK 表示当日该班次不排产，排程引擎据此推日。
 * 缺行（未维护的日期）按「标准工作日」处理，不当作停机，避免新建日历未铺满就排不出计划。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("pmc_schedule_calendar")
public class PmcScheduleCalendar extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @NotNull(message = "日历行ID不能为空")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 车间/产线地点ID（site.id，primary_usage=PRODUCTION） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long siteId;

    /** 车间/产线编码快照 */
    private String siteCode;

    /** 车间/产线名称快照 */
    private String siteName;

    /** 日历日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate calendarDate;

    /** 班次编码：字典 erp_pmc_shift_code（默认 DAY 白班） */
    private String shiftCode;

    /** 日期类型：字典 erp_pmc_calendar_day_type（WORK/REST/HOLIDAY） */
    @Pattern(regexp = "\\s*(?i:WORK|REST|HOLIDAY)\\s*", message = "日期类型只能是 WORK/REST/HOLIDAY")
    private String dayType;

    /** 本班次标准产能（基本单位，0=不排产） */
    @DecimalMin(value = "0", message = "标准产能不能为负数（0 表示该日不排产）")
    private BigDecimal capacityQty;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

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

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
