package com.bory.gad.visitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.visitor.domain.VisitorRestriction;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface VisitorRestrictionMapper extends BaseMapper<VisitorRestriction> {

    /**
     * 到期自动失效（幂等维护语句）：将本公司生效中且已过失效时间的限制记录置 EXPIRED 并推进版本号。
     */
    @Update("UPDATE gad_visitor_restriction SET status = 'EXPIRED', updated_at = NOW(3), version_no = version_no + 1 "
            + "WHERE company_id = #{companyId} AND del_flag = '0' AND status = 'ACTIVE' "
            + "AND effective_to IS NOT NULL AND effective_to <= NOW()")
    int expireOverdue(@Param("companyId") Long companyId);
}
