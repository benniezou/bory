package com.bory.mes.production.domain.dto;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * ESOP 匹配请求（§10.3；test/execute 分权后共用载荷，match_mode 由端点决定不可由请求指定）。
 * <p>
 * requestKey：调用方生成（终端=工位+报工上下文+操作序号或 UUID），同一逻辑请求重试不变（8.8）；
 * 模拟重算=新 request_key 新行（Z06 三动作拆分），正式=落库幂等，回放=只读快照恒等（replay 端点不重算）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public class EsopMatchRequestDTO implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 幂等键（正式匹配必填；模拟缺省服务端生成一次性键） */
    private String requestKey;
    /** 报工单主键（正式匹配挂接键；给出时服务端按报工单九要素只读补全上下文） */
    private Long reportId;
    private Long moId;
    private String moNo;
    private Long productId;
    private String productCode;
    private Integer operationSeq;
    private String operationName;
    private Long workstationSiteId;
    private String equipmentCode;
    private Long moldId;
    private Long moldUsageId;
    /** 模具类型（Q9 一期判定输入） */
    private String moldTypeCode;
    private String equipmentTypeCode;
    private Long bomId;
    private String bomVersion;
    private Long operatorId;
    /** 匹配基准时刻；缺省=当前时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime contextTime;
    /** ORDER_DESIGN/MANUAL（缺省按 reportId 有无推导） */
    private String contextSource;
    /** 指定规则行链版本重算（仅 TEST 模拟生效：候选集限定为该具体行，含非 ACTIVE 行预演；FORMAL 忽略并提示） */
    private Long applicabilityRowId;

    public String getRequestKey() { return requestKey; }
    public void setRequestKey(String requestKey) { this.requestKey = requestKey; }

    public Long getReportId() { return reportId; }
    public void setReportId(Long reportId) { this.reportId = reportId; }

    public Long getMoId() { return moId; }
    public void setMoId(Long moId) { this.moId = moId; }

    public String getMoNo() { return moNo; }
    public void setMoNo(String moNo) { this.moNo = moNo; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public String getProductCode() { return productCode; }
    public void setProductCode(String productCode) { this.productCode = productCode; }

    public Integer getOperationSeq() { return operationSeq; }
    public void setOperationSeq(Integer operationSeq) { this.operationSeq = operationSeq; }

    public String getOperationName() { return operationName; }
    public void setOperationName(String operationName) { this.operationName = operationName; }

    public Long getWorkstationSiteId() { return workstationSiteId; }
    public void setWorkstationSiteId(Long workstationSiteId) { this.workstationSiteId = workstationSiteId; }

    public String getEquipmentCode() { return equipmentCode; }
    public void setEquipmentCode(String equipmentCode) { this.equipmentCode = equipmentCode; }

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

    public Long getMoldUsageId() { return moldUsageId; }
    public void setMoldUsageId(Long moldUsageId) { this.moldUsageId = moldUsageId; }

    public String getMoldTypeCode() { return moldTypeCode; }
    public void setMoldTypeCode(String moldTypeCode) { this.moldTypeCode = moldTypeCode; }

    public String getEquipmentTypeCode() { return equipmentTypeCode; }
    public void setEquipmentTypeCode(String equipmentTypeCode) { this.equipmentTypeCode = equipmentTypeCode; }

    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }

    public String getBomVersion() { return bomVersion; }
    public void setBomVersion(String bomVersion) { this.bomVersion = bomVersion; }

    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }

    public LocalDateTime getContextTime() { return contextTime; }
    public void setContextTime(LocalDateTime contextTime) { this.contextTime = contextTime; }

    public String getContextSource() { return contextSource; }
    public void setContextSource(String contextSource) { this.contextSource = contextSource; }

    public Long getApplicabilityRowId() { return applicabilityRowId; }
    public void setApplicabilityRowId(Long applicabilityRowId) { this.applicabilityRowId = applicabilityRowId; }
}
