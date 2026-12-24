package com.bory.outsource.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 委外订单模具关联表，对应数据库表 os_order_mold。
 * <p>
 * 订单模具：记录寿命模次与累计模次，超寿命触发预警。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("os_order_mold")
public class OsOrderMold extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderDetailId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long assetId;

    private String assetCode;

    private String assetName;

    private String moldOwner;

    private Integer cavityCount;

    private Integer lifeShots;

    private Integer accumulatedShots;

    private String moldStatus;

    @TableLogic
    private String delFlag;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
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

    public Long getAssetId()
    {
        return assetId;
    }

    public void setAssetId(Long assetId)
    {
        this.assetId = assetId;
    }

    public String getAssetCode()
    {
        return assetCode;
    }

    public void setAssetCode(String assetCode)
    {
        this.assetCode = assetCode;
    }

    public String getAssetName()
    {
        return assetName;
    }

    public void setAssetName(String assetName)
    {
        this.assetName = assetName;
    }

    public String getMoldOwner()
    {
        return moldOwner;
    }

    public void setMoldOwner(String moldOwner)
    {
        this.moldOwner = moldOwner;
    }

    public Integer getCavityCount()
    {
        return cavityCount;
    }

    public void setCavityCount(Integer cavityCount)
    {
        this.cavityCount = cavityCount;
    }

    public Integer getLifeShots()
    {
        return lifeShots;
    }

    public void setLifeShots(Integer lifeShots)
    {
        this.lifeShots = lifeShots;
    }

    public Integer getAccumulatedShots()
    {
        return accumulatedShots;
    }

    public void setAccumulatedShots(Integer accumulatedShots)
    {
        this.accumulatedShots = accumulatedShots;
    }

    public String getMoldStatus()
    {
        return moldStatus;
    }

    public void setMoldStatus(String moldStatus)
    {
        this.moldStatus = moldStatus;
    }

    public String getDelFlag()
    {
        return delFlag;
    }

    public void setDelFlag(String delFlag)
    {
        this.delFlag = delFlag;
    }
}
