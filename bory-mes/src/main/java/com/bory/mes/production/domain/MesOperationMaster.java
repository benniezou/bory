package com.bory.mes.production.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 工序主数据锚点（mes_operation_master，规格 §3.3.1）。
 * <p>
 * 20-40 条由工艺员维护即可上线；一期 ESOP 工序匹配仍走报工单 seq+文本，
 * normalized_name 为报工单 operation_name 的归一化落点，二期切 operation_id 精确匹配（E4）。
 * 残留 mes_routing_operation 14 行不复活为权威（G10/D8 采用值），种子见
 * sql/migration/20261228_esop_v1_seed.sql 第 6 节说明。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@TableName("mes_operation_master")
public class MesOperationMaster extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 工序编码 uk */
    private String opCode;

    private String opName;

    /** 报工单 operation_name 归一化落点 */
    private String normalizedName;

    /** ENABLED/DISABLED */
    private String status;

    private String description;

    @Version
    @TableField("version")
    private Integer version;

    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getOpCode() { return opCode; }
    public void setOpCode(String opCode) { this.opCode = opCode; }

    public String getOpName() { return opName; }
    public void setOpName(String opName) { this.opName = opName; }

    public String getNormalizedName() { return normalizedName; }
    public void setNormalizedName(String normalizedName) { this.normalizedName = normalizedName; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
