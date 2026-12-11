package com.bory.pmc.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * PMC 生产计划执行快照，对应表 pmc_monitor_snapshot
 * <p>
 * 快照是时点冻结的派生值（天然可由排程任务 + 工单现算），落表只为留存趋势曲线，
 * 由每日定时任务生成，业务侧不提供改写入口。
 * 无 del_flag / 无 remark：唯一键是 (snapshot_date, site_id)，site_id=0 表示全厂汇总行。
 * 同日重跑走「先删后插」的整日替换，因此本类不继承 BaseEntity。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("pmc_monitor_snapshot")
public class PmcMonitorSnapshot
{
    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 快照日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate snapshotDate;

    /** 车间/产线地点ID（0=全厂汇总） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long siteId;

    /** 车间/产线名称快照（0时为「全厂」） */
    private String siteName;

    /** 排程任务总数 */
    private Integer taskTotal;

    /** 已建工单任务数 */
    private Integer taskOrdered;

    /** 已下达任务数 */
    private Integer taskReleased;

    /** 已完工任务数 */
    private Integer taskCompleted;

    /** 延期任务数（计划完工日已过且未完工） */
    private Integer taskDelayed;

    /** 缺料工单数（production_order.material_reserve_status=PARTIAL） */
    private Integer orderShortage;

    /** 计划数量合计 */
    private BigDecimal planQty;

    /** 已完工数量合计 */
    private BigDecimal completedQty;

    /** 创建者 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String createBy;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private LocalDateTime createTime;

    /** 更新者 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String updateBy;

    /** 更新时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public LocalDate getSnapshotDate() { return snapshotDate; }
    public void setSnapshotDate(LocalDate snapshotDate) { this.snapshotDate = snapshotDate; }

    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }

    public String getSiteName() { return siteName; }
    public void setSiteName(String siteName) { this.siteName = siteName; }

    public Integer getTaskTotal() { return taskTotal; }
    public void setTaskTotal(Integer taskTotal) { this.taskTotal = taskTotal; }

    public Integer getTaskOrdered() { return taskOrdered; }
    public void setTaskOrdered(Integer taskOrdered) { this.taskOrdered = taskOrdered; }

    public Integer getTaskReleased() { return taskReleased; }
    public void setTaskReleased(Integer taskReleased) { this.taskReleased = taskReleased; }

    public Integer getTaskCompleted() { return taskCompleted; }
    public void setTaskCompleted(Integer taskCompleted) { this.taskCompleted = taskCompleted; }

    public Integer getTaskDelayed() { return taskDelayed; }
    public void setTaskDelayed(Integer taskDelayed) { this.taskDelayed = taskDelayed; }

    public Integer getOrderShortage() { return orderShortage; }
    public void setOrderShortage(Integer orderShortage) { this.orderShortage = orderShortage; }

    public BigDecimal getPlanQty() { return planQty; }
    public void setPlanQty(BigDecimal planQty) { this.planQty = planQty; }

    public BigDecimal getCompletedQty() { return completedQty; }
    public void setCompletedQty(BigDecimal completedQty) { this.completedQty = completedQty; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }

    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
