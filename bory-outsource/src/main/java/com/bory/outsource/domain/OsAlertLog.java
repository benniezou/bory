package com.bory.outsource.domain;

import java.time.LocalDate;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 委外异常与预警日志表，对应数据库表 os_alert_log。
 * <p>
 * 预警日志：alert_key 幂等，自动消警按 alert_type + handle_status 收敛。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("os_alert_log")
public class OsAlertLog extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String alertNo;

    private String alertType;

    private String alertLevel;

    private String alertKey;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderDetailId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    private String alertMessage;

    private LocalDate alertDate;

    private String handleStatus;

    private String handledBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date handledTime;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getAlertNo()
    {
        return alertNo;
    }

    public void setAlertNo(String alertNo)
    {
        this.alertNo = alertNo;
    }

    public String getAlertType()
    {
        return alertType;
    }

    public void setAlertType(String alertType)
    {
        this.alertType = alertType;
    }

    public String getAlertLevel()
    {
        return alertLevel;
    }

    public void setAlertLevel(String alertLevel)
    {
        this.alertLevel = alertLevel;
    }

    public String getAlertKey()
    {
        return alertKey;
    }

    public void setAlertKey(String alertKey)
    {
        this.alertKey = alertKey;
    }

    public Long getOrderId()
    {
        return orderId;
    }

    public void setOrderId(Long orderId)
    {
        this.orderId = orderId;
    }

    public Long getOrderDetailId()
    {
        return orderDetailId;
    }

    public void setOrderDetailId(Long orderDetailId)
    {
        this.orderDetailId = orderDetailId;
    }

    public Long getSupplierId()
    {
        return supplierId;
    }

    public void setSupplierId(Long supplierId)
    {
        this.supplierId = supplierId;
    }

    public String getAlertMessage()
    {
        return alertMessage;
    }

    public void setAlertMessage(String alertMessage)
    {
        this.alertMessage = alertMessage;
    }

    public LocalDate getAlertDate()
    {
        return alertDate;
    }

    public void setAlertDate(LocalDate alertDate)
    {
        this.alertDate = alertDate;
    }

    public String getHandleStatus()
    {
        return handleStatus;
    }

    public void setHandleStatus(String handleStatus)
    {
        this.handleStatus = handleStatus;
    }

    public String getHandledBy()
    {
        return handledBy;
    }

    public void setHandledBy(String handledBy)
    {
        this.handledBy = handledBy;
    }

    public Date getHandledTime()
    {
        return handledTime;
    }

    public void setHandledTime(Date handledTime)
    {
        this.handledTime = handledTime;
    }
}
