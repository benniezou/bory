package com.bory.crm.quote.vo;

import java.util.List;

/**
 * 销售报价详情 VO：报价基本信息 + 版本列表 + 当前版本 + 指定版本 + 审批记录。
 */
public record CrmQuoteDetailVO(
        CrmQuoteVO quote,
        List<CrmQuoteVersionVO> versions,
        CrmQuoteVersionVO currentVersion,
        CrmQuoteVersionVO selectedVersion,
        List<CrmQuoteApprovalVO> approvals)
{
}
