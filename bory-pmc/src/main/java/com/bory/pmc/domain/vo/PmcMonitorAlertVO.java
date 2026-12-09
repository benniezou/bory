package com.bory.pmc.domain.vo;

import java.time.LocalDateTime;
import java.util.Date;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 异常预警展示行（pmc_monitor_alert 的查询视图）。
 * <p>
 * 与实体的差异只在呈现约定：Long 主键与关联 ID 一律 ToString 防前端精度丢失；
 * 审计时间沿用 BaseEntity 的 JSON 字段名 gmtCreate/gmtModified（列 create_time/update_time
 * 在 XML 里显式别名，见 PmcMonitorMapper.xml）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcMonitorAlertVO
{
    /** 主键ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 预警单号（ALT-YYYYMM-XXXXX） */
    private String alertNo;

    /** 预警类型：字典 erp_pmc_alert_type */
    private String alertType;

    /** 严重程度：字典 erp_pmc_alert_severity */
    private String severity;

    /** 关联对象类型：SCHEDULE_TASK/PRODUCTION_ORDER/MPS_LINE */
    private String bizType;

    /** 关联对象ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bizId;

    /** 关联对象单号快照 */
    private String bizNo;

    /** 相关物料ID */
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

    /** 预警状态：字典 erp_pmc_alert_status */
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

    /** 创建者 */
    private String createBy;

    /** 创建时间（列 create_time 显式别名） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date gmtCreate;

    /** 更新者 */
    private String updateBy;

    /** 更新时间（列 update_time 显式别名） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date gmtModified;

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

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public Date getGmtCreate() { return gmtCreate; }
    public void setGmtCreate(Date gmtCreate) { this.gmtCreate = gmtCreate; }

    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }

    public Date getGmtModified() { return gmtModified; }
    public void setGmtModified(Date gmtModified) { this.gmtModified = gmtModified; }
}
