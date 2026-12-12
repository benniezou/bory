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
 * 用户密码历史 sys_password_history（BORY-12-0070）。
 * <p>
 * 每次成功设置/重置密码时追加一条 BCrypt 散列记录，改密前比对最近 N 条
 * （N 取参数配置 sys.account.passwordHistoryCount，0 或未配置 = 关闭，
 * 关闭时不读写本表，未建表亦不影响运行）。只增不改：不提供更新/删除入口，
 * 记录随用户删除保留（user_id 无外键约束）。
 * 本表不继承 BaseEntity（无 update 语义）。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@TableName("sys_password_history")
public class SysPasswordHistory implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，自增 */
    @TableId(value = "history_id", type = IdType.AUTO)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long historyId;

    /** 用户ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 历史密码 BCrypt 散列（不落明文） */
    private String password;

    /** 记录时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    public Long getHistoryId()
    {
        return historyId;
    }

    public void setHistoryId(Long historyId)
    {
        this.historyId = historyId;
    }

    public Long getUserId()
    {
        return userId;
    }

    public void setUserId(Long userId)
    {
        this.userId = userId;
    }

    public String getPassword()
    {
        return password;
    }

    public void setPassword(String password)
    {
        this.password = password;
    }

    public Date getCreateTime()
    {
        return createTime;
    }

    public void setCreateTime(Date createTime)
    {
        this.createTime = createTime;
    }
}
