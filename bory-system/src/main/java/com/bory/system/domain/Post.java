package com.bory.system.domain;

import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.bory.common.core.domain.BaseEntity;

/**
 * 用户岗位视图（投影自 HRM hr_position，保留 system 用户接口字段契约）。
 *
 * @author bory
 */
public class Post extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 岗位ID（hr_position.id） */
    private Long postId;

    /** 岗位编码 */
    private String postCode;

    /** 岗位名称 */
    private String postName;

    /** 岗位排序（HRM 岗位无排序字段，统一返回 0） */
    private Integer postSort;

    /** 状态（0正常 1停用） */
    private String status;

    public Long getPostId()
    {
        return postId;
    }

    public void setPostId(Long postId)
    {
        this.postId = postId;
    }

    public String getPostCode()
    {
        return postCode;
    }

    public void setPostCode(String postCode)
    {
        this.postCode = postCode;
    }

    public String getPostName()
    {
        return postName;
    }

    public void setPostName(String postName)
    {
        this.postName = postName;
    }

    public Integer getPostSort()
    {
        return postSort;
    }

    public void setPostSort(Integer postSort)
    {
        this.postSort = postSort;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
            .append("postId", getPostId())
            .append("postCode", getPostCode())
            .append("postName", getPostName())
            .append("postSort", getPostSort())
            .append("status", getStatus())
            .append("createBy", getCreateBy())
            .append("gmtCreate", getGmtCreate())
            .append("updateBy", getUpdateBy())
            .append("gmtModified", getGmtModified())
            .append("remark", getRemark())
            .toString();
    }
}
