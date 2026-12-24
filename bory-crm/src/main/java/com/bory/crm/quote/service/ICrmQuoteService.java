package com.bory.crm.quote.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.crm.quote.domain.CrmQuote;
import com.bory.crm.quote.dto.CrmQuoteDtos;
import com.bory.crm.quote.vo.CrmQuoteConvertibleVO;
import com.bory.crm.quote.vo.CrmQuoteDetailVO;
import com.bory.crm.quote.vo.CrmQuoteSourceContractVO;
import com.bory.crm.quote.vo.CrmQuoteVO;
import com.bory.crm.quote.vo.CrmQuoteVersionVO;

/**
 * 销售报价服务接口。
 */
public interface ICrmQuoteService
{
    IPage<CrmQuoteVO> page(Page<CrmQuote> page, CrmQuoteDtos.Query query);

    CrmQuoteDetailVO get(Long id, Long versionId);

    CrmQuoteDetailVO create(CrmQuoteDtos.CreateRequest request, Long operatorId);

    CrmQuoteVersionVO createVersion(Long quoteId, CrmQuoteDtos.VersionCreateRequest request, Long operatorId);

    CrmQuoteVersionVO updateVersion(Long versionId, CrmQuoteDtos.VersionUpdateRequest request, Long operatorId);

    CrmQuoteVersionVO submit(Long versionId, CrmQuoteDtos.SubmitRequest request, Long operatorId);

    CrmQuoteVersionVO confirm(Long versionId, CrmQuoteDtos.ConfirmRequest request, Long operatorId);

    CrmQuoteVersionVO reject(Long versionId, CrmQuoteDtos.RejectRequest request, Long operatorId);

    CrmQuoteConvertibleVO convertible(Long versionId);

    List<CrmQuoteSourceContractVO> contracts(Long versionId);
}
