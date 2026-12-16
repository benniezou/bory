package com.bory.gad.eam.domain.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 保养任务完工入参。
 *
 * @author bory
 * @date 2026-12-05
 */
public class EamMaintenanceCompleteDTO
{
    /** 实际完工时间（不传则取当前时间） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualFinishTime;

    /** 工时（小时） */
    private BigDecimal workHours;

    /** 备注 */
    private String remark;

    public LocalDateTime getActualFinishTime() { return actualFinishTime; }
    public void setActualFinishTime(LocalDateTime actualFinishTime) { this.actualFinishTime = actualFinishTime; }

    public BigDecimal getWorkHours() { return workHours; }
    public void setWorkHours(BigDecimal workHours) { this.workHours = workHours; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
