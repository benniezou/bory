package com.bory.gad.visitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.visitor.domain.VisitorCheckin;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface VisitorCheckinMapper extends BaseMapper<VisitorCheckin> {

    /** 限制名单命中检查（DENY 且生效中，按档案/证件摘要/手机号摘要任一匹配）。 */
    @Select("SELECT COUNT(*) FROM gad_visitor_restriction WHERE company_id = #{companyId} AND del_flag = '0' AND status = 'ACTIVE' AND restriction_type = 'DENY' AND (effective_to IS NULL OR effective_to > NOW()) AND ((visitor_id IS NOT NULL AND visitor_id = #{visitorId}) OR (identity_hash IS NOT NULL AND #{identityHash} IS NOT NULL AND identity_hash = #{identityHash}) OR (mobile_hash IS NOT NULL AND #{mobileHash} IS NOT NULL AND mobile_hash = #{mobileHash}))")
    int countActiveDenyRestriction(@Param("companyId") Long companyId, @Param("visitorId") Long visitorId,
                                   @Param("identityHash") String identityHash, @Param("mobileHash") String mobileHash);
}
