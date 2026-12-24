package com.bory.mes.production.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 生产工序报工记录，对应数据库表 production_work_report
 * <p>
 * 报工号 RPT-YYYYMM-XXXXX 由编码中心 WORK_REPORT 发号，只追加不修改。
 * 报工是工序过程数，不直接改写库存，也不累加主档 completed_qty —— 完工入库才是产品入账的事实数；
 * 但对 RELEASED 工单的首次报工视为开工，会补写 actual_start_time 并把状态推到 IN_PROGRESS。
 * 工位引用 site 地点树，设备只存 CNERP 口径的设备编码，避免为设备台账再建一张表。
 * 工序报工可挂工作中心主档（work_center.id，Q089）：报工时校验存在且启用并落名称快照。
 * 报工可落报工人 operator_id（sys_user.user_id，Q090）：校验用户存在且未停用、
 * 生产人员档案停用拒报，姓名按用户落 operator_name 快照；未传 ID 沿用自由文本口径。
 * Q091 设备/模具接线：传 equipment_code 时校验存在于 md_equipment 且状态可用
 * （REPAIRING/MAINTENANCE/SCRAPPED 拒报），设备名称按主档落快照；传 mold_id 时
 * 校验模具启用未报废，并接续该模具进行中的模具使用记录（mold_usage，USING）——
 * 同工单直接挂用，AVAILABLE 未上模则按 PRODUCTION 自动上模，异工单占用即拒报，
 * mold_usage_id 落库后下模结算/寿命按报工事实归集。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("production_work_report")
public class ProductionWorkReport extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 报工单号（RPT-YYYYMM-XXXXX，编码中心 WORK_REPORT 发号） */
    private String reportNo;

    /** 工单ID（production_order.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    @NotNull(message = "生产工单不能为空")
    private Long moId;

    /** 工单号快照 */
    private String moNo;

    /** 工序序号（同 BOM 行号口径，10 步进） */
    private Integer operationSeq;

    /** 工序名称 */
    private String operationName;

    /** 工位/产线地点ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long workstationSiteId;

    /** 工位名称快照 */
    private String workstationSiteName;

    /** 工作中心ID（work_center.id，Q089 工序引用主档，可空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long workCenterId;

    /** 工作中心名称快照 */
    private String workCenterName;

    /** 设备编码（CNERP 设备台账口径，可空；Q091 起报工校验存在于 md_equipment 且可用） */
    private String equipmentCode;

    /** 设备名称快照（Q091 报工接线：传 equipmentCode 时按 md_equipment 主档覆盖写入） */
    private String equipmentName;

    /** 模具ID（mold.id，Q091 报工接 AMS 模具使用记录，可空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moldId;

    /** 模具编码快照（报工时按 mold 主档写入） */
    private String moldCode;

    /** 模具名称快照（报工时按 mold 主档写入） */
    private String moldName;

    /** 关联的模具使用记录ID（mold_usage.id，Q091：报工接续既有 USING 记录或自动上模后落库） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moldUsageId;

    /** 报工人用户ID（sys_user.user_id，Q090 落人员事实源，可空 = 历史/自由文本报工） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long operatorId;

    /** 报工人姓名快照（传 operatorId 时按 sys_user 写入；未传保留自由文本口径） */
    private String operatorName;

    /** 本次合格数量 */
    @DecimalMin(value = "0", message = "报工数量不能为负数")
    private BigDecimal qualifiedQty;

    /** 本次报废数量 */
    @DecimalMin(value = "0", message = "报工数量不能为负数")
    private BigDecimal scrapQty;

    /** 实际工时（小时） */
    private BigDecimal workHours;

    /** 报工时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reportTime;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getReportNo() { return reportNo; }
    public void setReportNo(String reportNo) { this.reportNo = reportNo; }

    public Long getMoId() { return moId; }
    public void setMoId(Long moId) { this.moId = moId; }

    public String getMoNo() { return moNo; }
    public void setMoNo(String moNo) { this.moNo = moNo; }

    public Integer getOperationSeq() { return operationSeq; }
    public void setOperationSeq(Integer operationSeq) { this.operationSeq = operationSeq; }

    public String getOperationName() { return operationName; }
    public void setOperationName(String operationName) { this.operationName = operationName; }

    public Long getWorkstationSiteId() { return workstationSiteId; }
    public void setWorkstationSiteId(Long workstationSiteId) { this.workstationSiteId = workstationSiteId; }

    public String getWorkstationSiteName() { return workstationSiteName; }
    public void setWorkstationSiteName(String workstationSiteName) { this.workstationSiteName = workstationSiteName; }

    public Long getWorkCenterId() { return workCenterId; }
    public void setWorkCenterId(Long workCenterId) { this.workCenterId = workCenterId; }

    public String getWorkCenterName() { return workCenterName; }
    public void setWorkCenterName(String workCenterName) { this.workCenterName = workCenterName; }

    public String getEquipmentCode() { return equipmentCode; }
    public void setEquipmentCode(String equipmentCode) { this.equipmentCode = equipmentCode; }

    public String getEquipmentName() { return equipmentName; }
    public void setEquipmentName(String equipmentName) { this.equipmentName = equipmentName; }

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

    public String getMoldCode() { return moldCode; }
    public void setMoldCode(String moldCode) { this.moldCode = moldCode; }

    public String getMoldName() { return moldName; }
    public void setMoldName(String moldName) { this.moldName = moldName; }

    public Long getMoldUsageId() { return moldUsageId; }
    public void setMoldUsageId(Long moldUsageId) { this.moldUsageId = moldUsageId; }

    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }

    public String getOperatorName() { return operatorName; }
    public void setOperatorName(String operatorName) { this.operatorName = operatorName; }

    public BigDecimal getQualifiedQty() { return qualifiedQty; }
    public void setQualifiedQty(BigDecimal qualifiedQty) { this.qualifiedQty = qualifiedQty; }

    public BigDecimal getScrapQty() { return scrapQty; }
    public void setScrapQty(BigDecimal scrapQty) { this.scrapQty = scrapQty; }

    public BigDecimal getWorkHours() { return workHours; }
    public void setWorkHours(BigDecimal workHours) { this.workHours = workHours; }

    public LocalDateTime getReportTime() { return reportTime; }
    public void setReportTime(LocalDateTime reportTime) { this.reportTime = reportTime; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
