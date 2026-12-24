package com.bory.gad.vendor.mapper;

import com.bory.gad.vendor.domain.VendorHistory;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 操作历史 Mapper。
 *
 * <p><b>不继承 BaseMapper</b>：继承会从接口层面带出 `updateById` / `deleteById` / `delete`，
 * 谁都能在 Service 里调一次。历史是审计证据，改了就没有证据价值，所以这里
 * 只暴露「一条插入 + 若干查询」，没有可改可删的方法可调（GAD-BE-04.4.8.11 规范）。
 *
 * <p>插入方法刻意命名为 `insertRecord` 而不是 `insert`：BaseMapper 的 `insert` 是
 * `int insert(T entity)`，同名方法在迁移期容易被旧代码误当成同一个入口而漏改。
 *
 * <p>分页暂用 limit 参数，正式接口改成 Page 分页（见落地说明 Q-05）。
 */
@Mapper
public interface VendorHistoryMapper {

    /** 追加一条操作历史。列清单与 DDL 一一对应，不使用 `INSERT ... VALUES` 的省略写法。 */
    @Insert("INSERT INTO gad_service_provider_history ("
            + "id, service_provider_id, operation_type, operation_code, operation_description, "
            + "before_snapshot, after_snapshot, request_id, idempotency_key, "
            + "operator_id, operator_name_snapshot, operated_at) VALUES ("
            + "#{entity.id}, #{entity.vendorId}, #{entity.operationType}, "
            + "#{entity.operationCode}, #{entity.operationDescription}, "
            + "#{entity.beforeSnapshot}, #{entity.afterSnapshot}, #{entity.requestId}, "
            + "#{entity.idempotencyKey}, #{entity.operatorId}, "
            + "#{entity.operatorNameSnapshot}, #{entity.operatedAt})")
    int insertRecord(@Param("entity") VendorHistory entity);

    @Select("SELECT id, service_provider_id, operation_type, operation_code, operation_description, before_snapshot, after_snapshot, request_id, idempotency_key, operator_id, operator_name_snapshot, operated_at FROM gad_service_provider_history "
            + "WHERE service_provider_id = #{providerId} "
            + "ORDER BY operated_at DESC, id DESC "
            + "LIMIT #{limit} OFFSET #{offset}")
    List<VendorHistory> selectPageByVendorId(@Param("providerId") Long providerId,
                                                           @Param("offset") long offset,
                                                           @Param("limit") int limit);

    /**
     * 游标（seek）分页（B-03）：排序键与 {@link #selectPageByVendorId} 逐字一致，
     * 只把 OFFSET 换成对 (operated_at, id) 的行内比较，深翻页不必再扫过被跳过的行。
     * 比较式与 DESC 顺序同向；同秒内的多条靠 id 严格小于兜住，不会漏行也不会重行。
     */
    @Select("SELECT id, service_provider_id, operation_type, operation_code, operation_description, before_snapshot, after_snapshot, request_id, idempotency_key, operator_id, operator_name_snapshot, operated_at FROM gad_service_provider_history "
            + "WHERE service_provider_id = #{providerId} "
            + "AND (operated_at < #{cursorTime} "
            + "OR (operated_at = #{cursorTime} AND id < #{cursorId})) "
            + "ORDER BY operated_at DESC, id DESC "
            + "LIMIT #{limit}")
    List<VendorHistory> selectCursorPageByVendorId(@Param("providerId") Long providerId,
            @Param("cursorTime") LocalDateTime cursorTime,
            @Param("cursorId") Long cursorId,
            @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM gad_service_provider_history "
            + "WHERE service_provider_id = #{providerId}")
    long countByVendorId(@Param("providerId") Long providerId);
}
