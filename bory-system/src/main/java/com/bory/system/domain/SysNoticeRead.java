package com.bory.system.domain;

import java.util.Date;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/**
 * 公告已读记录表 sys_notice_read
 *
 * @author bory
 */
/**
 * 显式表名：MP 默认按驼峰转下划线猜表名，猜错不报错，只是查不到数据（文档 §4.3）。
 * 主键 read_id 在 sql/bory_20261117.sql 里是 AUTO_INCREMENT 单列主键
 * （唯一约束 uk_user_notice(user_id, notice_id) 只是去重，不是主键），所以可以交给自动 SQL。
 */
@TableName("sys_notice_read")
public class SysNoticeRead
{
    /** 主键 */
    @TableId(value = "read_id", type = IdType.AUTO)
    private Long readId;

    /** 公告ID */
    private Long noticeId;

    /** 用户ID */
    private Long userId;

    /** 阅读时间 */
    private Date readTime;

    public Long getReadId()
    {
        return readId;
    }

    public void setReadId(Long readId)
    {
        this.readId = readId;
    }

    public Long getNoticeId()
    {
        return noticeId;
    }

    public void setNoticeId(Long noticeId)
    {
        this.noticeId = noticeId;
    }

    public Long getUserId()
    {
        return userId;
    }

    public void setUserId(Long userId)
    {
        this.userId = userId;
    }

    public Date getReadTime()
    {
        return readTime;
    }

    public void setReadTime(Date readTime)
    {
        this.readTime = readTime;
    }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
            .append("readId", getReadId())
            .append("noticeId", getNoticeId())
            .append("userId", getUserId())
            .append("readTime", getReadTime())
            .toString();
    }
}
