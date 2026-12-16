package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.StockIssue;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface StockIssueMapper extends BaseMapper<StockIssue> {

    /** 退库来源合法性（02.2.3 §3.1）：来源领用单必须已发放生效且属本公司。 */
    @Select("SELECT COUNT(1) FROM gad_stock_issue WHERE id = #{issueId} AND company_id = #{companyId}"
            + " AND status = 'ISSUED'")
    long countIssuedSource(@Param("companyId") Long companyId, @Param("issueId") Long issueId);
}
