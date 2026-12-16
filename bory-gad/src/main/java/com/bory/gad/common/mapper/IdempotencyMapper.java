package com.bory.gad.common.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.common.domain.IdempotencyRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 幂等记录 Mapper：只插入与按键回读，不提供更新/删除。 */
@Mapper
public interface IdempotencyMapper extends BaseMapper<IdempotencyRecord> {

    @Select("SELECT id, company_id, business_type, idempotency_key, request_fingerprint, result_id, created_by, created_at "
            + "FROM gad_idempotency WHERE business_type = #{businessType} AND idempotency_key = #{idempotencyKey} LIMIT 1")
    IdempotencyRecord selectByBusinessKey(@Param("businessType") String businessType,
                                          @Param("idempotencyKey") String idempotencyKey);
}
