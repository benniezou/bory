package com.bory.gad.base.idempotency.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.base.idempotency.domain.GadIdempotencyRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * GAD 公共业务幂等控制 Mapper。
 *
 * <p>只提供按 (idempotency_key) 查询与锁定，不提供物理删除入口。
 */
@Mapper
public interface GadIdempotencyRecordMapper extends BaseMapper<GadIdempotencyRecord> {

    String COLUMNS = "id, idempotency_key, business_domain, business_type, action_code,"
            + " request_digest, process_status, business_id, response_snapshot, error_code,"
            + " error_message, created_at, completed_at, expires_at";

    /** 按 (idempotency_key) 查询幂等记录。 */
    @Select("SELECT " + COLUMNS + " FROM gad_idempotency_record"
            + " WHERE idempotency_key = #{idempotencyKey} LIMIT 1")
    GadIdempotencyRecord selectByKey(
                                            @Param("idempotencyKey") String idempotencyKey);

    /** 事务内锁定幂等记录行（SELECT ... FOR UPDATE），状态判定必须在锁内完成。 */
    @Select("SELECT " + COLUMNS + " FROM gad_idempotency_record"
            + " WHERE idempotency_key = #{idempotencyKey}"
            + " LIMIT 1 FOR UPDATE")
    GadIdempotencyRecord selectByKeyForUpdate(
                                                     @Param("idempotencyKey") String idempotencyKey);
}
