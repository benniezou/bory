package com.bory.crm.quote.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.crm.quote.domain.CrmQuoteApproval;

/**
 * 销售报价审批记录表 Mapper。
 */
public interface CrmQuoteApprovalMapper extends BaseMapper<CrmQuoteApproval>
{
    List<CrmQuoteApproval> selectByQuoteId(@Param("quoteId") Long quoteId, @Param("companyId") Long companyId);

    List<CrmQuoteApproval> selectByVersionId(@Param("versionId") Long versionId, @Param("companyId") Long companyId);

    int selectMaxRound(@Param("versionId") Long versionId, @Param("companyId") Long companyId);
}
