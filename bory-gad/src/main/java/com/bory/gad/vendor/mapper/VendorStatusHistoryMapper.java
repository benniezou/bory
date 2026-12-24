package com.bory.gad.vendor.mapper;

import com.bory.gad.vendor.domain.VendorStatusHistory;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 状态变更历史 Mapper。
 *
 * <p><b>不继承 BaseMapper</b>：状态历史是「谁在什么时候把档案从 A 改成 B」的唯一证据，
 * 从接口层面就不提供 update / delete（GAD-BE-04.4.8.11 规范）。
 *
 * <p>idempotency_key 的唯一索引在 DDL 里，重复写入会抛 DuplicateKeyException，
 * 由应用层翻译成「重复提交」并回读上次结果，而不是重试写一次。
 */
@Mapper
public interface VendorStatusHistoryMapper {

    /** 追加一条状态历史。 */
    @Insert("INSERT INTO gad_service_provider_status_history ("
            + "id, service_provider_id, from_status, to_status, action_code, reason, "
            + "before_version, after_version, idempotency_key, request_id, "
            + "operator_id, operator_name_snapshot, operated_at) VALUES ("
            + "#{entity.id}, #{entity.vendorId}, #{entity.fromStatus}, #{entity.toStatus}, "
            + "#{entity.actionCode}, #{entity.reason}, #{entity.beforeVersion}, "
            + "#{entity.afterVersion}, #{entity.idempotencyKey}, #{entity.requestId}, "
            + "#{entity.operatorId}, #{entity.operatorNameSnapshot}, #{entity.operatedAt})")
    int insertRecord(@Param("entity") VendorStatusHistory entity);

    @Select("SELECT id, service_provider_id, from_status, to_status, action_code, reason, before_version, after_version, idempotency_key, request_id, operator_id, operator_name_snapshot, operated_at FROM gad_service_provider_status_history "
            + "WHERE service_provider_id = #{providerId} "
            + "ORDER BY operated_at DESC, id DESC "
            + "LIMIT #{limit} OFFSET #{offset}")
    List<VendorStatusHistory> selectPageByVendorId(
            @Param("providerId") Long providerId,
            @Param("offset") long offset,
            @Param("limit") int limit);

    /**
     * 游标（seek）分页（B-03）：排序键与 {@link #selectPageByVendorId} 逐字一致，
     * 深翻页用 (operated_at, id) 的行内比较替代 OFFSET。
     */
    @Select("SELECT id, service_provider_id, from_status, to_status, action_code, reason, before_version, after_version, idempotency_key, request_id, operator_id, operator_name_snapshot, operated_at FROM gad_service_provider_status_history "
            + "WHERE service_provider_id = #{providerId} "
            + "AND (operated_at < #{cursorTime} "
            + "OR (operated_at = #{cursorTime} AND id < #{cursorId})) "
            + "ORDER BY operated_at DESC, id DESC "
            + "LIMIT #{limit}")
    List<VendorStatusHistory> selectCursorPageByVendorId(
            @Param("providerId") Long providerId,
            @Param("cursorTime") LocalDateTime cursorTime,
            @Param("cursorId") Long cursorId,
            @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM gad_service_provider_status_history "
            + "WHERE service_provider_id = #{providerId}")
    long countByVendorId(@Param("providerId") Long providerId);

    /**
     * 按幂等键回读一条状态变更（唯一键保证最多一条）。
     *
     * <p>用于「同键重试」直接返回上次的确切结果：只回主档当前状态是不够的，
     * 因为执行之后可能又发生了别的变更。
     */
    @Select("SELECT id, service_provider_id, from_status, to_status, action_code, reason, before_version, after_version, idempotency_key, request_id, operator_id, operator_name_snapshot, operated_at FROM gad_service_provider_status_history "
            + "WHERE idempotency_key = #{idempotencyKey} "
            + "LIMIT 1")
    VendorStatusHistory selectByIdempotencyKey(
            @Param("idempotencyKey") String idempotencyKey);
}
