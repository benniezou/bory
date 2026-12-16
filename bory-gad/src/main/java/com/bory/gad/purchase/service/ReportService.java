package com.bory.gad.purchase.service;

import com.bory.gad.purchase.dto.ReportQuery;
import com.bory.gad.purchase.vo.ReportVO;

import java.util.List;
import java.util.Map;

/**
 * 采购报表（GAD-02.1.9）。
 *
 * <p>报表编号固定 PR-01～PR-10，目录外一律拒绝；排名按币种分组不跨币种相加；
 * 下钻端点重跑权限与 company_id 收窄，不继承上游过滤（裁决 8）；导出必落 gad_report_export_log。
 */
public interface ReportService {

    /** 报表目录（编号 + 名称），前端报表下拉。 */
    List<Map<String, String>> catalog();

    /** 取数（含列定义与数据状态标注）。 */
    ReportVO query(ReportQuery query);

    /** 供应商排行下钻到交易明细：二次鉴权后按供应商收窄。 */
    ReportVO drillSupplierDetail(ReportQuery query);

    /** 台账行下钻（PR-08 → 执行单）：视图行存在性与公司归属重新校验。 */
    ReportVO drillExecution(ReportQuery query);

    /** 导出取数：同 query 口径，并写导出留痕。@return Excel 行 */
    List<ReportVO.ReportRow> exportRows(ReportQuery query, String fileName);

    /** 导出留痕查询（近 N 条）。 */
    List<Map<String, Object>> exportLogs(Long companyId, String reportCode, Integer limit);
}
