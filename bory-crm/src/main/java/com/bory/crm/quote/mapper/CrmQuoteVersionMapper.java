package com.bory.crm.quote.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.crm.quote.domain.CrmQuoteVersion;

/**
 * 销售报价版本表 Mapper。
 */
public interface CrmQuoteVersionMapper extends BaseMapper<CrmQuoteVersion>
{
    CrmQuoteVersion selectForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);

    CrmQuoteVersion selectByQuoteAndNo(@Param("quoteId") Long quoteId, @Param("versionNo") Integer versionNo,
            @Param("companyId") Long companyId);

    int countConfirmed(@Param("quoteId") Long quoteId, @Param("excludeVersionId") Long excludeVersionId,
            @Param("companyId") Long companyId);
}
