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

/** 统一巡检引擎表 insp_api_mapping 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("insp_api_mapping")
public class InspApiMapping implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("api_config_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long apiConfigId; // API配置ID，insp_api_config.id
    @TableField("item_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long itemId; // 项目ID，insp_item.id
    @TableField("target_field")
    private String targetField; // 映射目标字段
    @TableField("request_mapping")
    private String requestMapping; // 请求参数映射
    @TableField("response_path")
    private String responsePath; // 响应取值路径
    @TableField("value_transform")
    private String valueTransform; // 值转换配置
    @TableField("null_policy")
    private String nullPolicy; // 空值策略：ERROR/EMPTY/DEFAULT
    @TableField("enabled")
    private Integer enabled; // 是否启用：0否1是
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

    public Long getApiConfigId() {
        return apiConfigId;
    }

    public void setApiConfigId(Long apiConfigId) {
        this.apiConfigId = apiConfigId;
    }

    public Long getItemId() {
        return itemId;
    }

    public void setItemId(Long itemId) {
        this.itemId = itemId;
    }

    public String getTargetField() {
        return targetField;
    }

    public void setTargetField(String targetField) {
        this.targetField = targetField;
    }

    public String getRequestMapping() {
        return requestMapping;
    }

    public void setRequestMapping(String requestMapping) {
        this.requestMapping = requestMapping;
    }

    public String getResponsePath() {
        return responsePath;
    }

    public void setResponsePath(String responsePath) {
        this.responsePath = responsePath;
    }

    public String getValueTransform() {
        return valueTransform;
    }

    public void setValueTransform(String valueTransform) {
        this.valueTransform = valueTransform;
    }

    public String getNullPolicy() {
        return nullPolicy;
    }

    public void setNullPolicy(String nullPolicy) {
        this.nullPolicy = nullPolicy;
    }

    public Integer getEnabled() {
        return enabled;
    }

    public void setEnabled(Integer enabled) {
        this.enabled = enabled;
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
