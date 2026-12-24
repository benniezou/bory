package com.bory.customer.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 客户标签字典实体，对应数据库表 customer_tag
 * <p>
 * 标签由种子脚本预置，本期不提供维护页面；客户与标签的绑定关系存 customer_tag_rel。
 * tag_code 在同一时刻唯一（生成列 uk_tag_code 兜底，软删后释放）。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("customer_tag")
public class CustomerTag extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 标签编码 */
    @NotBlank(message = "标签编码不能为空")
    @Size(max = 32, message = "标签编码长度不能超过32个字符")
    private String tagCode;

    /** 标签名称 */
    @NotBlank(message = "标签名称不能为空")
    @Size(max = 64, message = "标签名称长度不能超过64个字符")
    private String tagName;

    /** 标签分组：GENERAL/CREDIT/INDUSTRY/REGION */
    @Size(max = 32, message = "标签分组长度不能超过32个字符")
    private String tagGroup;

    /** 展示色值 */
    @Size(max = 16, message = "色值长度不能超过16个字符")
    private String colorHex;

    /** 状态：0启用，1停用 */
    @Pattern(regexp = "[01]", message = "标签状态只能是0（启用）或1（停用）")
    private String status;

    /** 排序 */
    private Integer sortOrder;

    /** 删除标志：0存在，2删除 */
    @TableField("del_flag")
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTagCode() { return tagCode; }
    public void setTagCode(String tagCode) { this.tagCode = tagCode; }

    public String getTagName() { return tagName; }
    public void setTagName(String tagName) { this.tagName = tagName; }

    public String getTagGroup() { return tagGroup; }
    public void setTagGroup(String tagGroup) { this.tagGroup = tagGroup; }

    public String getColorHex() { return colorHex; }
    public void setColorHex(String colorHex) { this.colorHex = colorHex; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("tagCode", getTagCode())
                .append("tagName", getTagName())
                .append("tagGroup", getTagGroup())
                .append("colorHex", getColorHex())
                .append("status", getStatus())
                .append("sortOrder", getSortOrder())
                .toString();
    }
}
