package com.bory.gad.vendor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vendor.domain.VendorLocation;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 服务区域关联 Mapper。
 *
 * <p>排序固定为「主要地点在前，再按 sort_order、id」，
 * 前端详情直接按返回顺序渲染，不需要再排一次。
 *
 * <p>{@link #deleteByVendorId} 是「整体替换」语义用的：修改服务区域时
 * 先删旧关联再插新关联。关联行没有删除标记列，删了就是删了；
 * 变更历史由 gad_service_provider_history 记录，不依赖本表留痕。
 */
@Mapper
public interface VendorLocationMapper extends BaseMapper<VendorLocation> {

    @Select("SELECT id, service_provider_id, location_id, location_code_snapshot, location_name_snapshot, location_path_snapshot, is_primary, sort_order, created_by, created_at FROM gad_service_provider_location "
            + "WHERE service_provider_id = #{providerId} "
            + "ORDER BY is_primary DESC, sort_order ASC, id ASC "
            + "LIMIT #{limit}")
    List<VendorLocation> selectByVendorId(@Param("providerId") Long providerId,
                                                        @Param("limit") int limit);

    @Delete("DELETE FROM gad_service_provider_location "
            + "WHERE service_provider_id = #{providerId}")
    int deleteByVendorId(@Param("providerId") Long providerId);

    /**
     * 批量插入关联行。
     *
     * <p><b>调用方必须保证 items 非空</b>：空集合会拼出非法 SQL
     * （{@code VALUES} 后面什么都没有）。Service 层在调用前判空并跳过。
     *
     * <p>用一条多值 INSERT 而不是循环单插：一次往返、失败整体失败，
     * 不会出现「插了两条、第三条冲突」这种半成品状态。
     */
    @Insert("<script>"
            + "INSERT INTO gad_service_provider_location "
            + "(id, service_provider_id, location_id, location_code_snapshot, "
            + " location_name_snapshot, location_path_snapshot, is_primary, sort_order, "
            + " created_by, created_at) VALUES "
            + "<foreach collection='items' item='item' separator=','>"
            + "(#{item.id}, #{item.vendorId}, #{item.locationId}, "
            + " #{item.locationCodeSnapshot}, #{item.locationNameSnapshot}, "
            + " #{item.locationPathSnapshot}, #{item.isPrimary}, #{item.sortOrder}, "
            + " #{item.createdBy}, #{item.createdAt})"
            + "</foreach>"
            + "</script>")
    int batchInsert(@Param("items") List<VendorLocation> items);
}
