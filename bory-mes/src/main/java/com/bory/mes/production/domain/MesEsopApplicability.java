package com.bory.mes.production.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * ESOP 适用规则（mes_esop_applicability，规格 §3.2.1）——行链版本不可变。
 * <p>
 * 同 applicability_code 多行=行链版本（version_seq 递增）；ACTIVE 行不改业务字段，
 * 调整=同一事务「关旧行 expire_time=新行 effective_time + 插新 DRAFT → 发布 ACTIVE」。
 * 12 维度条件各配 EXACT/ANY 模式（未知≠通配）；路线两列恒空、模式恒 ANY（Y04 置灰）；
 * 生效区间左闭右开 [effective_time, expire_time)（Y11/M10）。
 * 规则必须指向具体 SOP（Y08）；sop_version_id 可空=跟随当前有效版本（Q6 采用值）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@TableName("mes_esop_applicability")
public class MesEsopApplicability extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 规则编号（编码中心 ESOP_RULE；同 code 多行=行链，非唯一） */
    private String applicabilityCode;

    /** 链内序号 */
    private Integer versionSeq;

    /** DRAFT/ACTIVE/INACTIVE/STALE（字典 mes_esop_rule_status） */
    private String ruleStatus;

    private String ruleName;

    /** 引用 sop_master.id（跨模块无 FK；Y08 必须指向具体 SOP） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopId;

    /** Q6 采用值：可空=跟随 SOP 当前有效版本 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopVersionId;

    /** 维度1 产品 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productId;
    /** EXACT/ANY */
    private String productMatchMode;

    /** 维度2 产品系列（一期预留灰显） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productSeriesId;
    private String productSeriesMatchMode;

    /** 维度3 产品类别（一期预留灰显） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productCategoryId;
    private String productCategoryMatchMode;

    /** 维度4 工序：一期文本锚点 seq+name */
    private Integer operationSeq;
    private String operationName;
    private String operationMatchMode;
    /** 二期切主档锚点 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long operationId;

    /** 维度5 BOM 版本 */
    private String bomVersion;
    private String bomMatchMode;

    /** 维度6/7 路线——一期恒空恒 ANY（Y04/M04） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long routingId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long routingVersionId;
    private String routingMatchMode;

    /** 维度8 设备类型 */
    private String equipmentTypeCode;
    private String equipmentTypeMatchMode;

    /** 维度9 指定设备（按编码，一期落值 Q9/G11） */
    private String equipmentCode;
    private String equipmentMatchMode;

    /** 维度10 模具类型（一期落值） */
    private String moldTypeCode;
    private String moldTypeMatchMode;

    /** 维度11 指定模具（二期，一期置灰） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moldId;
    private String moldMatchMode;

    /** 维度12 工位 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long workstationSiteId;
    private String workstationMatchMode;

    /** 生效区间起点（含） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime effectiveTime;

    /** 生效区间终点（不含）；空=无预设结束 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireTime;

    /** 仅同 SOP 同版本内归并排序用（M09），不做跨 SOP 筛选 */
    private Integer priority;

    /** 行链换版原因（关旧建新必填，M11） */
    private String changeReason;

    /** 乐观锁版本号（对齐 @Version，不用布尔锁 C7） */
    @Version
    @TableField("version")
    private Integer version;

    /** 删除标志（0存在 2删除） */
    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getApplicabilityCode() { return applicabilityCode; }
    public void setApplicabilityCode(String applicabilityCode) { this.applicabilityCode = applicabilityCode; }

    public Integer getVersionSeq() { return versionSeq; }
    public void setVersionSeq(Integer versionSeq) { this.versionSeq = versionSeq; }

    public String getRuleStatus() { return ruleStatus; }
    public void setRuleStatus(String ruleStatus) { this.ruleStatus = ruleStatus; }

    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }

    public Long getSopId() { return sopId; }
    public void setSopId(Long sopId) { this.sopId = sopId; }

    public Long getSopVersionId() { return sopVersionId; }
    public void setSopVersionId(Long sopVersionId) { this.sopVersionId = sopVersionId; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public String getProductMatchMode() { return productMatchMode; }
    public void setProductMatchMode(String productMatchMode) { this.productMatchMode = productMatchMode; }

    public Long getProductSeriesId() { return productSeriesId; }
    public void setProductSeriesId(Long productSeriesId) { this.productSeriesId = productSeriesId; }

    public String getProductSeriesMatchMode() { return productSeriesMatchMode; }
    public void setProductSeriesMatchMode(String productSeriesMatchMode) { this.productSeriesMatchMode = productSeriesMatchMode; }

    public Long getProductCategoryId() { return productCategoryId; }
    public void setProductCategoryId(Long productCategoryId) { this.productCategoryId = productCategoryId; }

    public String getProductCategoryMatchMode() { return productCategoryMatchMode; }
    public void setProductCategoryMatchMode(String productCategoryMatchMode) { this.productCategoryMatchMode = productCategoryMatchMode; }

    public Integer getOperationSeq() { return operationSeq; }
    public void setOperationSeq(Integer operationSeq) { this.operationSeq = operationSeq; }

    public String getOperationName() { return operationName; }
    public void setOperationName(String operationName) { this.operationName = operationName; }

    public String getOperationMatchMode() { return operationMatchMode; }
    public void setOperationMatchMode(String operationMatchMode) { this.operationMatchMode = operationMatchMode; }

    public Long getOperationId() { return operationId; }
    public void setOperationId(Long operationId) { this.operationId = operationId; }

    public String getBomVersion() { return bomVersion; }
    public void setBomVersion(String bomVersion) { this.bomVersion = bomVersion; }

    public String getBomMatchMode() { return bomMatchMode; }
    public void setBomMatchMode(String bomMatchMode) { this.bomMatchMode = bomMatchMode; }

    public Long getRoutingId() { return routingId; }
    public void setRoutingId(Long routingId) { this.routingId = routingId; }

    public Long getRoutingVersionId() { return routingVersionId; }
    public void setRoutingVersionId(Long routingVersionId) { this.routingVersionId = routingVersionId; }

    public String getRoutingMatchMode() { return routingMatchMode; }
    public void setRoutingMatchMode(String routingMatchMode) { this.routingMatchMode = routingMatchMode; }

    public String getEquipmentTypeCode() { return equipmentTypeCode; }
    public void setEquipmentTypeCode(String equipmentTypeCode) { this.equipmentTypeCode = equipmentTypeCode; }

    public String getEquipmentTypeMatchMode() { return equipmentTypeMatchMode; }
    public void setEquipmentTypeMatchMode(String equipmentTypeMatchMode) { this.equipmentTypeMatchMode = equipmentTypeMatchMode; }

    public String getEquipmentCode() { return equipmentCode; }
    public void setEquipmentCode(String equipmentCode) { this.equipmentCode = equipmentCode; }

    public String getEquipmentMatchMode() { return equipmentMatchMode; }
    public void setEquipmentMatchMode(String equipmentMatchMode) { this.equipmentMatchMode = equipmentMatchMode; }

    public String getMoldTypeCode() { return moldTypeCode; }
    public void setMoldTypeCode(String moldTypeCode) { this.moldTypeCode = moldTypeCode; }

    public String getMoldTypeMatchMode() { return moldTypeMatchMode; }
    public void setMoldTypeMatchMode(String moldTypeMatchMode) { this.moldTypeMatchMode = moldTypeMatchMode; }

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

    public String getMoldMatchMode() { return moldMatchMode; }
    public void setMoldMatchMode(String moldMatchMode) { this.moldMatchMode = moldMatchMode; }

    public Long getWorkstationSiteId() { return workstationSiteId; }
    public void setWorkstationSiteId(Long workstationSiteId) { this.workstationSiteId = workstationSiteId; }

    public String getWorkstationMatchMode() { return workstationMatchMode; }
    public void setWorkstationMatchMode(String workstationMatchMode) { this.workstationMatchMode = workstationMatchMode; }

    public LocalDateTime getEffectiveTime() { return effectiveTime; }
    public void setEffectiveTime(LocalDateTime effectiveTime) { this.effectiveTime = effectiveTime; }

    public LocalDateTime getExpireTime() { return expireTime; }
    public void setExpireTime(LocalDateTime expireTime) { this.expireTime = expireTime; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
