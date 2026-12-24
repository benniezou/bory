package com.bory.mes.mold.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 模具组件档案（design §4.2.3）
 * <p>
 * 物理删除；唯一键 uk_mold_component(mold_id, component_code)。
 * current_life 只允许由后续寿命链路维护，新增归零、编辑不改。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@TableName("mold_component")
public class MoldComponent extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属模具ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moldId;

    /** 组件编号（模具内唯一） */
    private String componentCode;

    /** 组件名称 */
    private String componentName;

    /** 组件类型（模仁/镶件/顶针/滑块等） */
    private String componentType;

    /** 对应备件物料ID（V1 仅记录，不扣库存） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 规格 */
    private String specification;

    /** 数量 */
    private BigDecimal quantity;

    /** 组件寿命方式 */
    private String lifeMethod;

    /** 设计寿命 */
    private BigDecimal designLife;

    /** 当前累计寿命（只由寿命链路维护） */
    private BigDecimal currentLife;

    /** 状态：NORMAL/REPLACED/DISABLED */
    private String status;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

    public String getComponentCode() { return componentCode; }
    public void setComponentCode(String componentCode) { this.componentCode = componentCode; }

    public String getComponentName() { return componentName; }
    public void setComponentName(String componentName) { this.componentName = componentName; }

    public String getComponentType() { return componentType; }
    public void setComponentType(String componentType) { this.componentType = componentType; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }

    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }

    public String getLifeMethod() { return lifeMethod; }
    public void setLifeMethod(String lifeMethod) { this.lifeMethod = lifeMethod; }

    public BigDecimal getDesignLife() { return designLife; }
    public void setDesignLife(BigDecimal designLife) { this.designLife = designLife; }

    public BigDecimal getCurrentLife() { return currentLife; }
    public void setCurrentLife(BigDecimal currentLife) { this.currentLife = currentLife; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
