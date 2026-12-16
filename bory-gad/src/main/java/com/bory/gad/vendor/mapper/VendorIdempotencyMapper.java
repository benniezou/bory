package com.bory.gad.vendor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vendor.domain.VendorIdempotency;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 幂等记录 Mapper。
 *
 * <p>只有两件事：插入（靠唯一键拦截重复）与按键回读（拿到上次的结果）。
 * 不提供 update / delete：记录与业务事务同生同灭，靠事务回滚清掉，不靠手工删。
 */
@Mapper
public interface VendorIdempotencyMapper
        extends BaseMapper<VendorIdempotency> {

    @Select("SELECT id, business_type, idempotency_key, request_fingerprint, result_id, created_at FROM gad_service_provider_idempotency "
            + "WHERE business_type = #{businessType} "
            + "  AND idempotency_key = #{idempotencyKey} "
            + "LIMIT 1")
    VendorIdempotency selectByBusinessKey(
            @Param("businessType") String businessType,
            @Param("idempotencyKey") String idempotencyKey);
}
