package com.bory.mes.production.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 工序资源要求（设备/模具），对应数据库表 mes_operation_resource（Q091 / BORY-12-0170）。
 * <p>
 * 工艺路线工序（mes_routing_operation.id）对生产资源的需求配置：resource_type
 * 取字典 erp_mes_resource_type，本单接线设备/模具两类（EQUIPMENT → md_equipment.id，
 * MOLD → mold.id），resource_id 指向主档，编码/名称为保存时按主档写入的快照；
 * 字典中的 SKILL/WORK_CENTER 无台账校验口径，接线移交裁定。required_flag=1 表示
 * 该工序的派工/报工必须配备该资源，quantity 为需求数量（同型多台场景，默认 1）。
 * 本表是配置不是事实：更新覆盖、删除物理删，无逻辑删除列。
 * </p>
 *
 * @author bory
 * @date 2026-12-31
 */
@TableName("mes_operation_resource")
public class OperationResource extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 资源类型：设备（md_equipment） */
    public static final String TYPE_EQUIPMENT = "EQUIPMENT";

    /** 资源类型：模具（mold） */
    public static final String TYPE_MOLD = "MOLD";

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 工艺路线工序ID（mes_routing_operation.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    @NotNull(message = "工艺工序不能为空")
    private Long routingOperationId;

    /** 资源类型（字典 erp_mes_resource_type，本单接线 EQUIPMENT/MOLD） */
    @NotBlank(message = "资源类型不能为空")
    @Size(max = 30, message = "资源类型长度不能超过30个字符")
    private String resourceType;

    /** 资源主档ID（EQUIPMENT → md_equipment.id，MOLD → mold.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    @NotNull(message = "资源主档不能为空")
    private Long resourceId;

    /** 资源编码快照（保存时按主档写入） */
    private String resourceCode;

    /** 资源名称快照（保存时按主档写入） */
    private String resourceName;

    /** 是否必需（1 必需 0 可选） */
    private Integer requiredFlag;

    /** 需求数量（默认 1） */
    @DecimalMin(value = "0", message = "需求数量不能为负数")
    private BigDecimal quantity;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getRoutingOperationId() { return routingOperationId; }
    public void setRoutingOperationId(Long routingOperationId) { this.routingOperationId = routingOperationId; }

    public String getResourceType() { return resourceType; }
    public void setResourceType(String resourceType) { this.resourceType = resourceType; }

    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }

    public String getResourceCode() { return resourceCode; }
    public void setResourceCode(String resourceCode) { this.resourceCode = resourceCode; }

    public String getResourceName() { return resourceName; }
    public void setResourceName(String resourceName) { this.resourceName = resourceName; }

    public Integer getRequiredFlag() { return requiredFlag; }
    public void setRequiredFlag(Integer requiredFlag) { this.requiredFlag = requiredFlag; }

    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
}
