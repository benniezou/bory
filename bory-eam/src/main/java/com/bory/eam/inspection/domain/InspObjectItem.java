package com.bory.eam.inspection.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 统一巡检引擎表 insp_object_item 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("insp_object_item")
public class InspObjectItem implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("object_config_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long objectConfigId; // 对象配置ID，insp_object_config.id
    @TableField("item_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long itemId; // 项目ID，insp_item.id
    @TableField("config_action")
    private String configAction; // 动作：ADD新增/OVERRIDE覆盖/REMOVE移除
    @TableField("sort_no")
    private Integer sortNo; // 排序号
    @TableField("is_required")
    private Integer isRequired; // 是否必填：0否1是
    @TableField("allow_na")
    private Integer allowNa; // 是否允许不适用：0否1是
    @TableField("require_photo")
    private Integer requirePhoto; // 是否要求照片：0否1是
    @TableField("require_remark")
    private Integer requireRemark; // 是否要求备注：0否1是
    @TableField("item_override")
    private String itemOverride; // 对象级项目配置覆盖
    @TableField("create_by")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long createBy; // 创建人ID
    @TableField("create_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime; // 创建时间
    @TableField("update_by")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long updateBy; // 更新人ID
    @TableField("update_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime; // 更新时间
    @TableField("del_flag")
    @TableLogic(value = "0", delval = "2")
    private String delFlag; // 删除标志

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getObjectConfigId() {
        return objectConfigId;
    }

    public void setObjectConfigId(Long objectConfigId) {
        this.objectConfigId = objectConfigId;
    }

    public Long getItemId() {
        return itemId;
    }

    public void setItemId(Long itemId) {
        this.itemId = itemId;
    }

    public String getConfigAction() {
        return configAction;
    }

    public void setConfigAction(String configAction) {
        this.configAction = configAction;
    }

    public Integer getSortNo() {
        return sortNo;
    }

    public void setSortNo(Integer sortNo) {
        this.sortNo = sortNo;
    }

    public Integer getIsRequired() {
        return isRequired;
    }

    public void setIsRequired(Integer isRequired) {
        this.isRequired = isRequired;
    }

    public Integer getAllowNa() {
        return allowNa;
    }

    public void setAllowNa(Integer allowNa) {
        this.allowNa = allowNa;
    }

    public Integer getRequirePhoto() {
        return requirePhoto;
    }

    public void setRequirePhoto(Integer requirePhoto) {
        this.requirePhoto = requirePhoto;
    }

    public Integer getRequireRemark() {
        return requireRemark;
    }

    public void setRequireRemark(Integer requireRemark) {
        this.requireRemark = requireRemark;
    }

    public String getItemOverride() {
        return itemOverride;
    }

    public void setItemOverride(String itemOverride) {
        this.itemOverride = itemOverride;
    }

    public Long getCreateBy() {
        return createBy;
    }

    public void setCreateBy(Long createBy) {
        this.createBy = createBy;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public Long getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(Long updateBy) {
        this.updateBy = updateBy;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }
}
