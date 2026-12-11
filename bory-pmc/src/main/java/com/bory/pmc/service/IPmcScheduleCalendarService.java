package com.bory.pmc.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import com.bory.pmc.domain.PmcScheduleCalendar;
import com.bory.pmc.domain.vo.PmcCalendarVO;

/**
 * PMC 工作日历服务（/pmc/calendar）
 * <p>
 * 日历是排程引擎的产能事实：一行 = 某车间某日某班次的标准产能（capacity_qty=0 或
 * dayType 非 WORK 表示该班不排产，用于休息日/节假日）。批量铺日历按唯一键
 * uk_pmc_calendar(site_id, calendar_date, shift_code, del_flag) upsert。
 * 未维护的日期按「标准工作日」参与排程（口径见 PmcScheduleCalendar 实体注释）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IPmcScheduleCalendarService
{
    /**
     * 日历日行列表：按车间 + 日期区间取行（前端日历视图），日期升序。
     * siteId 为空返回区间内所有车间的行；区间必填且跨度 ≤ 366 天。
     */
    List<PmcCalendarVO> selectCalendarList(Long siteId, LocalDate startDate, LocalDate endDate);

    /**
     * 日历详情
     */
    PmcCalendarVO selectById(Long id);

    /**
     * 批量铺日历（upsert）：siteIds × [startDate, endDate] 逐日生成行，
     * 冲突按 uk_pmc_calendar 改 day_type/capacity_qty。capacityQty=0 合法（不排产）。
     *
     * @return 提交行数
     */
    int batchSave(CalendarBatchRequest request, String operator);

    /**
     * 修改单日行（班次/类型/产能/备注；siteId、calendarDate 可改但不得撞唯一键）
     */
    void updateCalendar(PmcScheduleCalendar calendar, String operator);

    /**
     * 删除日历行（逻辑删除，先清理同键历史删除行避免唯一键冲突）
     */
    int deleteByIds(Long[] ids, String operator);

    /**
     * 生产车间下拉（primary_usage='PRODUCTION' 且 ENABLED）。
     * 现网主数据未建 PRODUCTION 站点时返回空列表，前端需自行提示去主数据维护。
     */
    List<PmcCalendarVO.WorkshopOption> selectWorkshops();

    /**
     * 批量铺日历入参
     */
    class CalendarBatchRequest
    {
        /** 车间/产线地点ID集合 */
        @NotEmpty(message = "车间不能为空")
        private List<Long> siteIds;

        /** 起始日期（含，ISO yyyy-MM-dd） */
        @NotNull(message = "起止日期不能为空")
        private LocalDate startDate;

        /** 结束日期（含，ISO yyyy-MM-dd） */
        @NotNull(message = "起止日期不能为空")
        private LocalDate endDate;

        /** 日期类型：WORK/REST/HOLIDAY，缺省 WORK */
        @Pattern(regexp = "\\s*(?i:WORK|REST|HOLIDAY)?\\s*", message = "日期类型只能是 WORK/REST/HOLIDAY")
        private String dayType;

        /** 班次编码，缺省 DAY */
        private String shiftCode;

        /** 标准产能（>=0，0=不排产），缺省 0 */
        @DecimalMin(value = "0", message = "标准产能不能为负数（0 表示该日不排产）")
        private BigDecimal capacityQty;

        /** 备注 */
        private String remark;

        public List<Long> getSiteIds() { return siteIds; }
        public void setSiteIds(List<Long> siteIds) { this.siteIds = siteIds; }

        public LocalDate getStartDate() { return startDate; }
        public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

        public LocalDate getEndDate() { return endDate; }
        public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

        public String getDayType() { return dayType; }
        public void setDayType(String dayType) { this.dayType = dayType; }

        public String getShiftCode() { return shiftCode; }
        public void setShiftCode(String shiftCode) { this.shiftCode = shiftCode; }

        public BigDecimal getCapacityQty() { return capacityQty; }
        public void setCapacityQty(BigDecimal capacityQty) { this.capacityQty = capacityQty; }

        public String getRemark() { return remark; }
        public void setRemark(String remark) { this.remark = remark; }
    }
}
