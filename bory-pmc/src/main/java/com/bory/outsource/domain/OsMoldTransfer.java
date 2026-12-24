package com.bory.outsource.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.time.LocalDate;

/**
 * 委外模具外发与归还流转单表，对应数据库表 os_mold_transfer。
 * <p>
 * 模具流转：追加型记录，shots_before/shots_after 为流转前后模次。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("os_mold_transfer")
public class OsMoldTransfer extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String transferNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderMoldId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long assetId;

    /** OUT/RETURN */
    private String transferType;

    private LocalDate transferDate;

    private Integer shotsBefore;

    private Integer shotsAfter;

    private String receiver;

    private String handleBy;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getTransferNo()
    {
        return transferNo;
    }

    public void setTransferNo(String transferNo)
    {
        this.transferNo = transferNo;
    }

    public Long getOrderId()
    {
        return orderId;
    }

    public void setOrderId(Long orderId)
    {
        this.orderId = orderId;
    }

    public Long getOrderMoldId()
    {
        return orderMoldId;
    }

    public void setOrderMoldId(Long orderMoldId)
    {
        this.orderMoldId = orderMoldId;
    }

    public Long getAssetId()
    {
        return assetId;
    }

    public void setAssetId(Long assetId)
    {
        this.assetId = assetId;
    }

    public String getTransferType()
    {
        return transferType;
    }

    public void setTransferType(String transferType)
    {
        this.transferType = transferType;
    }

    public LocalDate getTransferDate()
    {
        return transferDate;
    }

    public void setTransferDate(LocalDate transferDate)
    {
        this.transferDate = transferDate;
    }

    public Integer getShotsBefore()
    {
        return shotsBefore;
    }

    public void setShotsBefore(Integer shotsBefore)
    {
        this.shotsBefore = shotsBefore;
    }

    public Integer getShotsAfter()
    {
        return shotsAfter;
    }

    public void setShotsAfter(Integer shotsAfter)
    {
        this.shotsAfter = shotsAfter;
    }

    public String getReceiver()
    {
        return receiver;
    }

    public void setReceiver(String receiver)
    {
        this.receiver = receiver;
    }

    public String getHandleBy()
    {
        return handleBy;
    }

    public void setHandleBy(String handleBy)
    {
        this.handleBy = handleBy;
    }
}
