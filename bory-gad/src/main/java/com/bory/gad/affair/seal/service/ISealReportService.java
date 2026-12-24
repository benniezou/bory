package com.bory.gad.affair.seal.service;

import com.bory.gad.affair.seal.dto.SealReportQuery;
import com.bory.gad.affair.seal.vo.SealApplicationReportVO;
import com.bory.gad.affair.seal.vo.SealArchiveReportVO;
import com.bory.gad.affair.seal.vo.SealContractReportVO;
import com.bory.gad.affair.seal.vo.SealCounterpartyReportVO;
import com.bory.gad.affair.seal.vo.SealExpiryWarningVO;
import com.bory.gad.affair.seal.vo.SealUsageRecordVO;
import com.bory.gad.affair.seal.vo.SealUsageReportVO;

import java.util.List;

/** 印章统计报表服务接口（SEAL-01..07）。 */
public interface ISealReportService {

    /** SEAL-01 印章档案统计（按类型/状态）。 */
    List<SealArchiveReportVO> archiveReport(SealReportQuery query);

    /** SEAL-02 印章使用统计（按印章/月份/部门）。 */
    List<SealUsageReportVO> usageReport(SealReportQuery query);

    /** SEAL-03 用印申请统计（按申请状态）。 */
    List<SealApplicationReportVO> applicationReport(SealReportQuery query);

    /** SEAL-04 合同金额统计（按币种/文件类型，不同币种不混加）。 */
    List<SealContractReportVO> contractReport(SealReportQuery query);

    /** SEAL-05 合同到期预警（即将到期/已到期）。 */
    List<SealExpiryWarningVO> expiryWarningReport(SealReportQuery query);

    /** SEAL-06 对方公司统计（按对方/币种）。 */
    List<SealCounterpartyReportVO> counterpartyReport(SealReportQuery query);

    /** SEAL-07 印章使用明细（按印章完整使用历史）。 */
    List<SealUsageRecordVO> usageDetailReport(SealReportQuery query);
}
