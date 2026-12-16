package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.FinanceSyncLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 财务同步日志（表 gad_finance_sync_log，只追加）。
 *
 * <p>没有 UPDATE / DELETE：同步结果是不可回溯的历史，重放靠幂等表，
 * 幂等未命中时按 (company, batch, sync_type) 唯一键找上一批原样返回。
 */
@Mapper
public interface FinanceSyncLogMapper extends BaseMapper<FinanceSyncLog> {

    @Select("SELECT * FROM gad_finance_sync_log WHERE company_id = #{companyId}"
            + " AND sync_batch_no = #{syncBatchNo} AND sync_type = #{syncType} LIMIT 1")
    FinanceSyncLog selectByBatch(@Param("companyId") Long companyId,
                                 @Param("syncBatchNo") String syncBatchNo,
                                 @Param("syncType") String syncType);

    /** 期间内该同步类型的最近批次（月结判断付款数据是否已回读）。 */
    @Select("SELECT * FROM gad_finance_sync_log WHERE company_id = #{companyId} AND sync_type = #{syncType}"
            + " AND (period_key = #{periodKey} OR period_key IS NULL) ORDER BY synced_at DESC LIMIT 1")
    FinanceSyncLog selectLatestByPeriod(@Param("companyId") Long companyId,
                                        @Param("syncType") String syncType,
                                        @Param("periodKey") String periodKey);

    /** 某期间是否已有成功批次（决定月结能否置 FINAL）。 */
    @Select("SELECT COUNT(1) FROM gad_finance_sync_log WHERE company_id = #{companyId}"
            + " AND sync_type = #{syncType} AND period_key = #{periodKey} AND status = 'SUCCESS'")
    long countSuccessByPeriod(@Param("companyId") Long companyId,
                              @Param("syncType") String syncType,
                              @Param("periodKey") String periodKey);

    /** 最近若干条（台账同步历史抽屉）。 */
    @Select("SELECT * FROM gad_finance_sync_log WHERE company_id = #{companyId}"
            + " ORDER BY synced_at DESC, id DESC LIMIT #{limit}")
    List<FinanceSyncLog> selectRecent(@Param("companyId") Long companyId, @Param("limit") int limit);

    /** 失败批次数（报表口径提示，不改业务状态）。 */
    @Select("SELECT COUNT(1) FROM gad_finance_sync_log WHERE company_id = #{companyId}"
            + " AND status IN ('FAILED','MISSING') AND period_key = #{periodKey}")
    long countFailedByPeriod(@Param("companyId") Long companyId, @Param("periodKey") String periodKey);
}
