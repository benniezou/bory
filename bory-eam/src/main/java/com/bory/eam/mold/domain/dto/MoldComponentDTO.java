package com.bory.eam.mold.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 组件档案新增/编辑入参（design §4.2.3）
 * <p>
 * component_code 模具内唯一、status 枚举由 IMoldComponentService 校验；
 * current_life 不在入参内（只由寿命链路维护）。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public class MoldComponentDTO
{
    /** 组件编号（模具内唯一） */
    @NotBlank(message = "组件编号不能为空")
    @Size(max = 64, message = "组件编号长度不能超过64")
    private String componentCode;

    /** 组件名称 */
    @NotBlank(message = "组件名称不能为空")
    @Size(max = 150, message = "组件名称长度不能超过150")
    private String componentName;

    /** 组件类型（模仁/镶件/顶针/滑块等） */
    @Size(max = 50, message = "组件类型长度不能超过50")
    private String componentType;

    /** 对应备件物料ID（V1 仅记录，不扣库存） */
    private Long materialId;

    /** 规格 */
    @Size(max = 200, message = "规格长度不能超过200")
    private String specification;

    /** 数量 */
    @DecimalMin(value = "0", message = "数量不能为负")
    private BigDecimal quantity;

    /** 组件寿命方式 */
    @Size(max = 30, message = "寿命方式长度不能超过30")
    private String lifeMethod;

    /** 设计寿命 */
    @DecimalMin(value = "0", message = "设计寿命不能为负")
    private BigDecimal designLife;

    /** 状态：NORMAL/REPLACED/DISABLED */
    @Size(max = 20, message = "状态长度不能超过20")
    private String status;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过500")
    private String remark;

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

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
