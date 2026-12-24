package com.bory.crm.quote.mapper;

import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.crm.quote.domain.CrmQuote;
import com.bory.crm.quote.dto.CrmQuoteDtos;
import com.bory.crm.quote.vo.CrmQuoteSourceContractVO;

/**
 * 销售报价主表 Mapper。
 */
public interface CrmQuoteMapper extends BaseMapper<CrmQuote>
{
    IPage<CrmQuote> selectQuotePage(IPage<CrmQuote> page, @Param("q") CrmQuoteDtos.Query query,
            @Param("companyId") Long companyId);

    CrmQuote selectForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);

    BigDecimal sumOccupiedAmount(@Param("versionId") Long versionId, @Param("companyId") Long companyId);

    List<CrmQuoteSourceContractVO> selectSourceContracts(@Param("versionId") Long versionId,
            @Param("companyId") Long companyId);
}
