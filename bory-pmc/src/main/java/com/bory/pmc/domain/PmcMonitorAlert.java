package com.bory.pmc.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 生产异常预警，对应表 pmc_monitor_alert
 * <p>
 * 预警只描述「哪张单/哪个任务出了什么偏差」，不改任何业务数据；处理动作
 * （确认 ACKED / 关闭 CLOSED）只落本行。bizType + bizId 指向排程任务、工单或 MPS 行，
 * 由扫描任务生成，(bizType, bizId, alertType) 同键的 OPEN 预警不重复生成。
 * </p>
 * <p>
 * 继承 BaseEntity 但本表没有 remark 列（处理说明走 handle_remark）：MyBatis-Plus 的
 * NOT_NULL 插入策略会跳过 null 字段，所以 remark 必须保持不赋值；一旦有人写入，
 * 自动生成的 SQL 会带出未知列报错。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("pmc_monitor_alert")
public class PmcMonitorAlert extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 预警单号（ALT-YYYYMM-XXXXX，编码中心 PMC_ALERT 发号） */
    private String alertNo;

    /** 预警类型：字典 erp_pmc_alert_type（SHORTAGE/DELAY/CAPACITY/QTY） */
    private String alertType;

    /** 严重程度：字典 erp_pmc_alert_severity（HIGH/MEDIUM/LOW） */
    private String severity;

    /** 关联对象类型：SCHEDULE_TASK/PRODUCTION_ORDER/MPS_LINE */
    private String bizType;

    /** 关联对象ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bizId;

    /** 关联对象单号快照 */
    private String bizNo;

    /** 相关物料ID（缺料类预警必填） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 预警标题 */
    private String alertTitle;

    /** 预警明细 */
    private String alertContent;

    /** 预警状态：字典 erp_pmc_alert_status（OPEN/ACKED/CLOSED） */
    private String alertStatus;

    /** 确认人 */
    private String ackBy;

    /** 确认时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime ackTime;

    /** 关闭人 */
    private String closeBy;

    /** 关闭时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime closeTime;

    /** 处理说明 */
    private String handleRemark;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getAlertNo() { return alertNo; }
    public void setAlertNo(String alertNo) { this.alertNo = alertNo; }

    public String getAlertType() { return alertType; }
    public void setAlertType(String alertType) { this.alertType = alertType; }

    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }

    public String getBizType() { return bizType; }
    public void setBizType(String bizType) { this.bizType = bizType; }

    public Long getBizId() { return bizId; }
    public void setBizId(Long bizId) { this.bizId = bizId; }

    public String getBizNo() { return bizNo; }
    public void setBizNo(String bizNo) { this.bizNo = bizNo; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getAlertTitle() { return alertTitle; }
    public void setAlertTitle(String alertTitle) { this.alertTitle = alertTitle; }

    public String getAlertContent() { return alertContent; }
    public void setAlertContent(String alertContent) { this.alertContent = alertContent; }

    public String getAlertStatus() { return alertStatus; }
    public void setAlertStatus(String alertStatus) { this.alertStatus = alertStatus; }

    public String getAckBy() { return ackBy; }
    public void setAckBy(String ackBy) { this.ackBy = ackBy; }

    public LocalDateTime getAckTime() { return ackTime; }
    public void setAckTime(LocalDateTime ackTime) { this.ackTime = ackTime; }

    public String getCloseBy() { return closeBy; }
    public void setCloseBy(String closeBy) { this.closeBy = closeBy; }

    public LocalDateTime getCloseTime() { return closeTime; }
    public void setCloseTime(LocalDateTime closeTime) { this.closeTime = closeTime; }

    public String getHandleRemark() { return handleRemark; }
    public void setHandleRemark(String handleRemark) { this.handleRemark = handleRemark; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
