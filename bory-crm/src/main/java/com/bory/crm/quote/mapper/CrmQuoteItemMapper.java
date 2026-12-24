package com.bory.crm.quote.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.crm.quote.domain.CrmQuoteItem;

/**
 * 销售报价明细表 Mapper。
 */
public interface CrmQuoteItemMapper extends BaseMapper<CrmQuoteItem>
{
    /**
     * 物理删除草稿版本的明细，避免与唯一键 (quote_version_id, line_no) 冲突。
     * 仅允许用于草稿版本重建；已提交版本明细不会调用此方法。
     */
    int deleteByVersionId(@Param("versionId") Long versionId, @Param("companyId") Long companyId);
}
