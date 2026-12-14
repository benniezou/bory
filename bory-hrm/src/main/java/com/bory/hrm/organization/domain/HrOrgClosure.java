package com.bory.hrm.organization.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.TableName;

/**
 * HRM 组织闭包关系，对应 hr_org_closure（组合主键 ancestor_id + descendant_id）。
 * <p>
 * 不继承 BaseEntity、无 del_flag、无代理主键：闭包行随组织创建/移动整体删插，
 * 逻辑删除会破坏闭包语义。查询/写入均走 HrOrgClosureMapper 的显式列语句。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_org_closure")
public class HrOrgClosure
{
    /** 祖先组织ID */
    private Long ancestorId;

    /** 后代组织ID */
    private Long descendantId;

    /** 公司ID */
    private Long companyId;

    /** 层级距离，自身为0 */
    private Integer depth;

    /** 创建时间（DB DEFAULT CURRENT_TIMESTAMP） */
    private LocalDateTime createTime;

    public Long getAncestorId()
    {
        return ancestorId;
    }

    public void setAncestorId(Long ancestorId)
    {
        this.ancestorId = ancestorId;
    }

    public Long getDescendantId()
    {
        return descendantId;
    }

    public void setDescendantId(Long descendantId)
    {
        this.descendantId = descendantId;
    }

    public Long getCompanyId()
    {
        return companyId;
    }

    public void setCompanyId(Long companyId)
    {
        this.companyId = companyId;
    }

    public Integer getDepth()
    {
        return depth;
    }

    public void setDepth(Integer depth)
    {
        this.depth = depth;
    }

    public LocalDateTime getCreateTime()
    {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime)
    {
        this.createTime = createTime;
    }
}
