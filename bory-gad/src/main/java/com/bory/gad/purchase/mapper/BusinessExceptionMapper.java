package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.BusinessExceptionOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 采购业务异常工单（表 gad_business_exception）。
 *
 * <p>同源防重（02.1.10 §12）：同一 (exception_type, source_type, source_id) 只允许一张未关闭单，
 * 已存在时返回原单，不再新建——否则异常池会被重复单淹没。
 */
@Mapper
public interface BusinessExceptionMapper extends BaseMapper<BusinessExceptionOrder> {

    @Select("SELECT * FROM gad_business_exception WHERE company_id = #{companyId} AND del_flag = '0'"
            + " AND exception_type = #{exceptionType} AND source_type = #{sourceType}"
            + " AND source_id = #{sourceId} AND status NOT IN ('CLOSED','CANCELLED') ORDER BY id DESC LIMIT 1")
    BusinessExceptionOrder selectOpenBySource(@Param("companyId") Long companyId,
                                             @Param("exceptionType") String exceptionType,
                                             @Param("sourceType") String sourceType,
                                             @Param("sourceId") Long sourceId);

    /** 未关闭异常数（台账 / PR-01 附列；RESOLVED 仍算未关闭）。 */
    @Select("SELECT COUNT(1) FROM gad_business_exception WHERE company_id = #{companyId} AND del_flag = '0'"
            + " AND status NOT IN ('CLOSED','CANCELLED')")
    long countOpen(@Param("companyId") Long companyId);

    /** 长期未关闭异常（超期 > 15 天）清单，纳入月报附列。 */
    @Select("SELECT id, exception_no AS exceptionNo, exception_type AS exceptionType,"
            + " severity, status, due_date AS dueDate, overdue_days AS overdueDays,"
            + " reopen_count AS reopenCount, assigned_to AS assignedTo"
            + " FROM gad_business_exception WHERE company_id = #{companyId} AND del_flag = '0'"
            + " AND status NOT IN ('CLOSED','CANCELLED')"
            + " ORDER BY reopen_count DESC, due_date ASC LIMIT 200")
    List<Map<String, Object>> selectAging(@Param("companyId") Long companyId);

    /** 按状态聚合（PR-10 异常分布）。 */
    @Select("SELECT status, COUNT(1) AS rowCount FROM gad_business_exception"
            + " WHERE company_id = #{companyId} AND del_flag = '0' GROUP BY status ORDER BY status")
    List<Map<String, Object>> groupByStatus(@Param("companyId") Long companyId);

    /** 重开次数排行：长期反复重开的异常要暴露出来（02.1.10 §3.2）。 */
    @Select("SELECT COUNT(1) FROM gad_business_exception WHERE company_id = #{companyId} AND del_flag = '0'"
            + " AND reopen_count > 0 AND status NOT IN ('CLOSED','CANCELLED')")
    long countReopened(@Param("companyId") Long companyId);
}
