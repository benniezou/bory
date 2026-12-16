package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.MonthClose;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface MonthCloseMapper extends BaseMapper<MonthClose> {

    /** 期间内未被取代、未取消的批次（重跑与新登记都要先看它，已结账期间拒绝改写业务单据）。 */
    @Select("SELECT * FROM gad_month_close WHERE company_id = #{companyId} AND period_key = #{periodKey}"
            + " AND close_state IN ('PROVISIONAL','FINAL') AND del_flag = '0'"
            + " ORDER BY version_no DESC, id DESC LIMIT 1")
    MonthClose selectActiveBatch(@Param("companyId") Long companyId, @Param("periodKey") String periodKey);

    /** 期间内全部批次（含 SUPERSEDED，重跑历史要看得见）。 */
    @Select("SELECT * FROM gad_month_close WHERE company_id = #{companyId} AND period_key = #{periodKey}"
            + " AND del_flag = '0' ORDER BY id DESC")
    List<MonthClose> selectByPeriod(@Param("companyId") Long companyId, @Param("periodKey") String periodKey);

    /** 同期间同批次类型的进行中批次（防并发重复起批）。 */
    @Select("SELECT COUNT(1) FROM gad_month_close WHERE company_id = #{companyId} AND period_key = #{periodKey}"
            + " AND batch_type = #{batchType} AND status IN ('DRAFT','SUBMITTED') AND del_flag = '0'"
            + " AND id <> #{excludeId}")
    long countInFlightBatch(@Param("companyId") Long companyId, @Param("periodKey") String periodKey,
                            @Param("batchType") String batchType, @Param("excludeId") Long excludeId);

    /** 该公司已结账期间清单（报表标注「已结账」）。 */
    @Select("SELECT period_key FROM gad_month_close WHERE company_id = #{companyId}"
            + " AND close_state IN ('PROVISIONAL','FINAL') AND del_flag = '0' GROUP BY period_key")
    List<String> selectSettledPeriods(@Param("companyId") Long companyId);
}
