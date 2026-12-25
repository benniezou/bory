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
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 统一巡检引擎表 insp_object_config 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("insp_object_config")
public class InspObjectConfig implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("business_domain")
    private String businessDomain; // 业务域：ADM/EAM
    @TableField("item_usage")
    private String itemUsage; // 用途：INSPECTION/SPECIAL/MAINTENANCE
    @TableField("object_type")
    private String objectType; // 对象类型：LOCATION→site.id / EQUIPMENT→md_equipment.id
    @TableField("object_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long objectId; // 对象ID：LOCATION=site.id；EQUIPMENT=md_equipment.id
    @TableField("object_code_snapshot")
    private String objectCodeSnapshot; // 对象编码快照
    @TableField("object_name_snapshot")
    private String objectNameSnapshot; // 对象名称快照
    @TableField("template_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long templateId; // 模板ID，insp_template.id
    @TableField("config_source")
    private String configSource; // 配置来源：TEMPLATE/CUSTOM
    @TableField("enabled")
    private Integer enabled; // 是否启用：0否1是
    @TableField("effective_from")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveFrom; // 生效日期
    @TableField("effective_to")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveTo; // 失效日期
    @TableField("remark")
    private String remark; // 备注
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

    public String getBusinessDomain() {
        return businessDomain;
    }

    public void setBusinessDomain(String businessDomain) {
        this.businessDomain = businessDomain;
    }

    public String getItemUsage() {
        return itemUsage;
    }

    public void setItemUsage(String itemUsage) {
        this.itemUsage = itemUsage;
    }

    public String getObjectType() {
        return objectType;
    }

    public void setObjectType(String objectType) {
        this.objectType = objectType;
    }

    public Long getObjectId() {
        return objectId;
    }

    public void setObjectId(Long objectId) {
        this.objectId = objectId;
    }

    public String getObjectCodeSnapshot() {
        return objectCodeSnapshot;
    }

    public void setObjectCodeSnapshot(String objectCodeSnapshot) {
        this.objectCodeSnapshot = objectCodeSnapshot;
    }

    public String getObjectNameSnapshot() {
        return objectNameSnapshot;
    }

    public void setObjectNameSnapshot(String objectNameSnapshot) {
        this.objectNameSnapshot = objectNameSnapshot;
    }

    public Long getTemplateId() {
        return templateId;
    }

    public void setTemplateId(Long templateId) {
        this.templateId = templateId;
    }

    public String getConfigSource() {
        return configSource;
    }

    public void setConfigSource(String configSource) {
        this.configSource = configSource;
    }

    public Integer getEnabled() {
        return enabled;
    }

    public void setEnabled(Integer enabled) {
        this.enabled = enabled;
    }

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }

    public void setEffectiveFrom(LocalDate effectiveFrom) {
        this.effectiveFrom = effectiveFrom;
    }

    public LocalDate getEffectiveTo() {
        return effectiveTo;
    }

    public void setEffectiveTo(LocalDate effectiveTo) {
        this.effectiveTo = effectiveTo;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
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
