package com.bory.system.domain;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 统一删除日志，对应数据库表 sys_delete_log
 * <p>
 * 只增不改：服务层不暴露修改/删除入口。记录删除对象、编码、删除前快照、
 * 操作人与原因；业务删除与日志写入同事务，删除回滚时日志一并回滚。
 * 本表不继承 BaseEntity（没有 update_by / update_time 语义）。
 * </p>
 *
 * @author bory
 * @date 2026-12-12
 */
@TableName("sys_delete_log")
public class SysDeleteLog implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 模块：ERP/MD/MES/PMC/FMS 等 */
    private String module;

    /** 业务类型：SUPPLIER/MATERIAL/BOM/PURCHASE_ORDER 等 */
    private String bizType;

    /** 业务主键 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bizId;

    /** 业务编码快照（单号/料号/工单号等） */
    private String bizCode;

    /** 删除前快照（JSON） */
    private String beforeSnapshot;

    /** 操作人账号 */
    private String operator;

    /** 操作时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date operateTime;

    /** 删除原因（接口未传时为空） */
    private String reason;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getModule()
    {
        return module;
    }

    public void setModule(String module)
    {
        this.module = module;
    }

    public String getBizType()
    {
        return bizType;
    }

    public void setBizType(String bizType)
    {
        this.bizType = bizType;
    }

    public Long getBizId()
    {
        return bizId;
    }

    public void setBizId(Long bizId)
    {
        this.bizId = bizId;
    }

    public String getBizCode()
    {
        return bizCode;
    }

    public void setBizCode(String bizCode)
    {
        this.bizCode = bizCode;
    }

    public String getBeforeSnapshot()
    {
        return beforeSnapshot;
    }

    public void setBeforeSnapshot(String beforeSnapshot)
    {
        this.beforeSnapshot = beforeSnapshot;
    }

    public String getOperator()
    {
        return operator;
    }

    public void setOperator(String operator)
    {
        this.operator = operator;
    }

    public Date getOperateTime()
    {
        return operateTime;
    }

    public void setOperateTime(Date operateTime)
    {
        this.operateTime = operateTime;
    }

    public String getReason()
    {
        return reason;
    }

    public void setReason(String reason)
    {
        this.reason = reason;
    }
}
