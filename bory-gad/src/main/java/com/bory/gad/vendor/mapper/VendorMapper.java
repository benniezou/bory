package com.bory.gad.vendor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.vendor.domain.Vendor;
import com.bory.gad.vendor.dto.VendorPageQuery;
import com.bory.gad.vendor.service.VendorDataScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 行政服务商主档 Mapper。
 *
 * <p>三个方法走 XML（`resources/mapper/gad/vendor/VendorMapper.xml`）：
 * 它们都带公司范围条件，且是「范围 + 多个可选筛选」的动态组合，
 * 放 XML 比链式 Wrapper 更容易人工核对条件有没有漏。
 *
 * <p><b>XML 里的列名必须是 del_flag / version_no</b>：规格稿写的是
 * deleted_flag / version，两条都会直接报 Unknown column。
 *
 * <p>分页依赖 MyBatis-Plus 的 PaginationInnerInterceptor；未注册时
 * {@link #selectPageAccessible} 会退化成全表查询，这一点必须在配置层核对。
 */
@Mapper
public interface VendorMapper extends BaseMapper<Vendor> {

    /**
     * 分页查询（公司范围进 SQL，可选筛选由 query 提供）。
     */
    IPage<Vendor> selectPageAccessible(
            IPage<Vendor> page,
            @Param("query") VendorPageQuery query,
            @Param("scope") VendorDataScope scope);

    /**
     * 按 ID 取详情，同时限定公司范围与未删除。
     *
     * <p>用它替代 selectById + Java 层判权限：后者会把无权记录读进内存再丢弃。
     */
    Vendor selectAccessibleById(
            @Param("id") Long id,
            @Param("scope") VendorDataScope scope);

    /**
     * 按「版本号 + 状态」更新主档基础字段。
     *
     * <p>只更新可编辑字段 + version_no + 审计列；不改 company_id、supplier_id、
     * provider_no、供应商快照、status、del_flag。
     *
     * <p>{@code expectedStatus} 是调用方在事务外读到的状态：把它也作为条件，
     * 是为了挡住「读完之后别人把状态改了」这一类丢失更新——只靠版本号挡不住
     * 状态动作（动作会独立递增版本，但如果读与写之间发生了暂停/关闭，
     * 这里仍必须失败）。传 null 时不追加状态条件。
     *
     * @return 影响行数，调用方必须校验等于 1
     */
    int updateBaseInfoWithVersion(
            @Param("entity") Vendor entity,
            @Param("expectedVersion") Integer expectedVersion,
            @Param("expectedStatus") String expectedStatus,
            @Param("scope") VendorDataScope scope);

    /**
     * 按「版本号 + 旧状态」更新状态（GAD-BE-04.4.8.6）。
     *
     * <p>四个条件缺一不可：id、version_no、status、del_flag。
     * 先查状态再无条件下发，是并发下最典型的双写覆盖；
     * 只锁行不带版本条件，又会让「版本冲突」无法和「状态已变」区分。
     *
     * <p>同时刷新 status_reason 与 status_changed_at：主档上的这两个字段
     * 是「最近一次状态变更」的冗余，详情页首屏就靠它，不查历史表。
     *
     * @return 影响行数，必须等于 1
     */
    int updateStatusWithVersion(
            @Param("providerId") Long providerId,
            @Param("expectedVersion") Integer expectedVersion,
            @Param("expectedStatus") String expectedStatus,
            @Param("targetStatus") String targetStatus,
            @Param("statusReason") String statusReason,
            @Param("operatorId") Long operatorId,
            @Param("updatedAt") java.time.LocalDateTime updatedAt,
            @Param("scope") VendorDataScope scope);

    /**
     * 批量按 ID 读取，公司范围同样进 SQL（GAD-BE-04.4.8.11.2）。
     *
     * <p><b>替代 BaseMapper.selectBatchIds</b>：后者不带任何范围条件，
     * 一旦被调用就是跨公司读取；本方法把范围写进 SQL，空集合在 Java 层就要拒绝
     * （`IN ()` 是语法错误，不是空结果）。
     *
     * <p>当前没有业务调用方，是为批量导出/批量打印预留的安全入口。
     */
    java.util.List<Vendor> selectByIdsAccessible(
            @Param("ids") java.util.List<Long> ids,
            @Param("scope") VendorDataScope scope);
}
