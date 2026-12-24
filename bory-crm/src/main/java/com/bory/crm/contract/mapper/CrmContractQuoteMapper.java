package com.bory.crm.contract.mapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.contract.dto.CrmQuoteItemRow;
import com.bory.crm.contract.dto.CrmQuoteVersionRow;

/**
 * CRM-04 对报价模块只读/受控写出的专用 Mapper（不依赖 quote 模块 Java 类）。
 * 写入仅允许更新 crm_quote.convert_contract_time；合同占用的并发校验由锁报价版本行保护。
 */
public interface CrmContractQuoteMapper
{
    CrmQuoteVersionRow selectQuoteVersionForUpdate(@Param("versionId") Long versionId,
            @Param("companyId") Long companyId);

    CrmQuoteVersionRow selectQuoteVersion(@Param("versionId") Long versionId,
            @Param("companyId") Long companyId);

    List<CrmQuoteItemRow> selectQuoteItems(@Param("versionId") Long versionId,
            @Param("companyId") Long companyId);

    BigDecimal sumOccupiedContractAmount(@Param("versionId") Long versionId,
            @Param("companyId") Long companyId);

    int touchQuoteConvertTime(@Param("quoteId") Long quoteId, @Param("companyId") Long companyId,
            @Param("convertTime") LocalDateTime convertTime, @Param("operatorId") Long operatorId);
}
