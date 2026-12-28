package com.bory.mes.production.domain.dto;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.format.annotation.DateTimeFormat;

/**
 * FE-08 追溯看板统计查询参数（GET /mes/esop/dashboard/**，口径见设计文档 §三～§六/BI01～BI10）。
 * <p>
 * dateFrom/dateTo 按 ISO yyyy-MM-dd 绑定（@DateTimeFormat）。
 * 一期筛选载体核对（以 sql/migration/20261228_esop_v1_ddl.sql 实况为准）：
 * <ul>
 *   <li>可生效：productId（mes_esop_match.product_id）、operationSeq（执行/匹配两表均有，
 *       一期工序锚点 seq+文本 F1-4）、equipmentCode（mes_esop_execution.equipment_code）、
 *       moldId、stationSiteId（workstation_site_id）；</li>
 *   <li>无落值载体（只回 limitationNote，不臆算）：productSeriesId（一期规则列预留恒 ANY）、
 *       operationCode（工序编码与执行侧 seq 无映射载体）、sopCategory（分类在 SOP 侧，本模块无列）。</li>
 * </ul>
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public class EsopDashboardQueryDTO implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 统计时间轴起（含）。执行域=mes_esop_execution.start_time；异常域=mes_esop_issue.create_time（BI01 各端点响应明示） */
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate dateFrom;
    /** 统计时间轴止（含当日，SQL 侧取 < dateTo+1day） */
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate dateTo;

    /** 产品系列——一期无落值载体，传入仅回 limitationNote */
    private Long productSeriesId;
    private Long productId;
    /** 工序编码——一期执行锚点为 seq，编码无映射载体，传入仅回 limitationNote */
    private String operationCode;
    /** 工序序号（一期锚点，可生效） */
    private Integer operationSeq;
    /** 设备编码（执行表落 equipment_code，非设备 ID） */
    private String equipmentCode;
    private Long moldId;
    /** 工位（workstation_site_id，非编码） */
    private Long stationSiteId;
    /** SOP 分类——分类主档在 SOP 侧，本模块无列，传入仅回 limitationNote */
    private String sopCategory;

    /** 分组维度：product/operation/equipment/mold/team/sopVersion（team 一期 UNSUPPORTED FE-G74） */
    private String dimension;

    /** 覆盖缺口/分页参数 */
    private Integer pageNum;
    private Integer pageSize;

    /** 超期判定阈值（小时）——处理时限 SLA 无权威载体，一期默认 72h（与时长分桶 >3d 边界一致），可传参覆盖 */
    private Long overdueHours;

    /** 取数时刻（服务端内部注入，as-of 口径；客户端传入无效，服务层覆盖） */
    private LocalDateTime asOf;

    public LocalDate getDateFrom() { return dateFrom; }
    public void setDateFrom(LocalDate dateFrom) { this.dateFrom = dateFrom; }

    public LocalDate getDateTo() { return dateTo; }
    public void setDateTo(LocalDate dateTo) { this.dateTo = dateTo; }

    public Long getProductSeriesId() { return productSeriesId; }
    public void setProductSeriesId(Long productSeriesId) { this.productSeriesId = productSeriesId; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public String getOperationCode() { return operationCode; }
    public void setOperationCode(String operationCode) { this.operationCode = operationCode; }

    public Integer getOperationSeq() { return operationSeq; }
    public void setOperationSeq(Integer operationSeq) { this.operationSeq = operationSeq; }

    public String getEquipmentCode() { return equipmentCode; }
    public void setEquipmentCode(String equipmentCode) { this.equipmentCode = equipmentCode; }

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

    public Long getStationSiteId() { return stationSiteId; }
    public void setStationSiteId(Long stationSiteId) { this.stationSiteId = stationSiteId; }

    public String getSopCategory() { return sopCategory; }
    public void setSopCategory(String sopCategory) { this.sopCategory = sopCategory; }

    public String getDimension() { return dimension; }
    public void setDimension(String dimension) { this.dimension = dimension; }

    public Integer getPageNum() { return pageNum; }
    public void setPageNum(Integer pageNum) { this.pageNum = pageNum; }

    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }

    public Long getOverdueHours() { return overdueHours; }
    public void setOverdueHours(Long overdueHours) { this.overdueHours = overdueHours; }

    public LocalDateTime getAsOf() { return asOf; }
    public void setAsOf(LocalDateTime asOf) { this.asOf = asOf; }
}
