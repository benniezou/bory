package com.bory.mes.production.service.esop;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ESOP 匹配上下文（§8.1 步骤2，取自报工单九要素；ProductionWorkReport 只读引用、不写回）。
 * <p>
 * 必需项：productId + operationSeq/operationName + contextTime + contextSource；
 * 路线（routing）一期恒空不参与校验（M04/C25），BOM/工位缺失按 ANY 处理不判不完整。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public class EsopMatchContext implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** ①工单 */
    private Long moId;
    private String moNo;
    /** ②工序（一期文本锚点 seq+name） */
    private Integer operationSeq;
    private String operationName;
    /** ③工位 */
    private Long workstationSiteId;
    /** ⑤设备（按编码判定 Q9/G11） */
    private String equipmentCode;
    /** 设备类型（维度8 判定输入，可空） */
    private String equipmentTypeCode;
    /** ⑥模具 */
    private Long moldId;
    private Long moldUsageId;
    /** 模具类型（维度10 判定输入，G01 降级期按类型） */
    private String moldTypeCode;
    /** ⑦操作人 */
    private Long operatorId;
    /** 产品（必需维度1） */
    private Long productId;
    private String productCode;
    /** BOM（维度5，可空） */
    private Long bomId;
    private String bomVersion;
    /** 路线（维度6/7，一期恒空恒 ANY） */
    private Long routingId;
    private Long routingVersionId;
    /** 匹配基准时刻（必需） */
    private LocalDateTime contextTime;
    /** ORDER_DESIGN/MANUAL/REPLAY（必需；不得回写订单表 B4） */
    private String contextSource;
    /** 报工单主键（正式匹配挂接键1，可空=管理端模拟） */
    private Long reportId;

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

    public String getEquipmentCode() { return equipmentCode; }
    public void setEquipmentCode(String equipmentCode) { this.equipmentCode = equipmentCode; }

    public String getEquipmentTypeCode() { return equipmentTypeCode; }
    public void setEquipmentTypeCode(String equipmentTypeCode) { this.equipmentTypeCode = equipmentTypeCode; }

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

    public Long getMoldUsageId() { return moldUsageId; }
    public void setMoldUsageId(Long moldUsageId) { this.moldUsageId = moldUsageId; }

    public String getMoldTypeCode() { return moldTypeCode; }
    public void setMoldTypeCode(String moldTypeCode) { this.moldTypeCode = moldTypeCode; }

    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public String getProductCode() { return productCode; }
    public void setProductCode(String productCode) { this.productCode = productCode; }

    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }

    public String getBomVersion() { return bomVersion; }
    public void setBomVersion(String bomVersion) { this.bomVersion = bomVersion; }

    public Long getRoutingId() { return routingId; }
    public void setRoutingId(Long routingId) { this.routingId = routingId; }

    public Long getRoutingVersionId() { return routingVersionId; }
    public void setRoutingVersionId(Long routingVersionId) { this.routingVersionId = routingVersionId; }

    public LocalDateTime getContextTime() { return contextTime; }
    public void setContextTime(LocalDateTime contextTime) { this.contextTime = contextTime; }

    public String getContextSource() { return contextSource; }
    public void setContextSource(String contextSource) { this.contextSource = contextSource; }

    public Long getReportId() { return reportId; }
    public void setReportId(Long reportId) { this.reportId = reportId; }

    /** 九要素上下文快照成员（key 顺序固定，canonical 序列化用） */
    public java.util.Map<String, Object> toSnapshotMap()
    {
        java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put("moId", moId == null ? null : String.valueOf(moId));
        map.put("moNo", moNo);
        map.put("operationSeq", operationSeq);
        map.put("operationName", operationName);
        map.put("workstationSiteId", workstationSiteId == null ? null : String.valueOf(workstationSiteId));
        map.put("equipmentCode", equipmentCode);
        map.put("equipmentTypeCode", equipmentTypeCode);
        map.put("moldId", moldId == null ? null : String.valueOf(moldId));
        map.put("moldUsageId", moldUsageId == null ? null : String.valueOf(moldUsageId));
        map.put("moldTypeCode", moldTypeCode);
        map.put("operatorId", operatorId == null ? null : String.valueOf(operatorId));
        map.put("productId", productId == null ? null : String.valueOf(productId));
        map.put("productCode", productCode);
        map.put("bomId", bomId == null ? null : String.valueOf(bomId));
        map.put("bomVersion", bomVersion);
        map.put("routingId", routingId == null ? null : String.valueOf(routingId));
        map.put("routingVersionId", routingVersionId == null ? null : String.valueOf(routingVersionId));
        map.put("contextTime", contextTime == null ? null : contextTime.toString());
        map.put("contextSource", contextSource);
        map.put("reportId", reportId == null ? null : String.valueOf(reportId));
        return map;
    }
}
