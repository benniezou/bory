package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.PurchaseRequestChange;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 请购变更留痕 Mapper（只追加，不提供通用修改入口；SQL 必带 company_id 谓词）。 */
@Mapper
public interface PurchaseRequestChangeMapper extends BaseMapper<PurchaseRequestChange> {

    /** 变更历史列表：时间倒序，公司隔离。 */
    @Select("SELECT * FROM gad_purchase_request_change"
            + " WHERE company_id = #{companyId} AND request_id = #{requestId} AND del_flag = '0'"
            + " ORDER BY created_at DESC, id DESC")
    List<PurchaseRequestChange> selectByRequest(@Param("companyId") Long companyId,
                                                @Param("requestId") Long requestId);
}
