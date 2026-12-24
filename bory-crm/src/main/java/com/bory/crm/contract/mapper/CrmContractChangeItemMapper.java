package com.bory.crm.contract.mapper;

import java.util.List;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.contract.domain.CrmContractChangeItem;

public interface CrmContractChangeItemMapper extends BaseMapper<CrmContractChangeItem>
{
    List<CrmContractChangeItem> selectByChangeId(@Param("changeId") Long changeId,
            @Param("companyId") Long companyId);
}
