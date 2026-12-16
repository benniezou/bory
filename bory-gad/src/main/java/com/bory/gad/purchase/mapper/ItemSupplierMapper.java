package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.ItemSupplier;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 物品供应商关联 Mapper。
 *
 * <p>本表无 version_no / del_flag：状态流转用带状态前置条件的裸 SQL 原子更新
 * （返回 0 行 = 状态被他人变更，编排层翻译成冲突提示）；所有语句都带 company_id。
 */
@Mapper
public interface ItemSupplierMapper extends BaseMapper<ItemSupplier> {

    /** SV-E01：同物品+同供应商唯一（uk_gad_item_supplier）。 */
    @Select("SELECT COUNT(1) FROM gad_item_supplier"
            + " WHERE company_id = #{companyId} AND item_id = #{itemId} AND supplier_id = #{supplierId}")
    long countSamePair(@Param("companyId") Long companyId, @Param("itemId") Long itemId,
                       @Param("supplierId") Long supplierId);

    /** 状态原子流转：from 不匹配即 0 行（无乐观锁列，条件更新就是 CAS）。 */
    @Update("UPDATE gad_item_supplier SET status = #{toStatus}, updated_by = #{operatorId},"
            + "     updated_at = NOW(3)"
            + " WHERE id = #{id} AND company_id = #{companyId} AND status = #{fromStatus}")
    int updateStatus(@Param("companyId") Long companyId, @Param("id") Long id,
                     @Param("fromStatus") String fromStatus, @Param("toStatus") String toStatus,
                     @Param("operatorId") Long operatorId);

    /** 终止：落终止时间与原因（SV-E08 终态；仅 terminate 端点使用，不做通用状态修改）。 */
    @Update("UPDATE gad_item_supplier SET status = 'TERMINATED', terminated_at = NOW(3),"
            + "     terminate_reason = #{reason}, is_default = 0, is_preferred = 0,"
            + "     updated_by = #{operatorId}, updated_at = NOW(3)"
            + " WHERE id = #{id} AND company_id = #{companyId} AND status <> 'TERMINATED'")
    int terminate(@Param("companyId") Long companyId, @Param("id") Long id,
                  @Param("reason") String reason, @Param("operatorId") Long operatorId);

    /** 同物品其余记录的默认位让位（is_default 唯一性：同物品至多一个默认供应商）。 */
    @Update("UPDATE gad_item_supplier SET is_default = 0, updated_at = NOW(3)"
            + " WHERE company_id = #{companyId} AND item_id = #{itemId} AND supplier_id <> #{keepSupplierId}"
            + "   AND is_default = 1 AND status = 'ACTIVE'")
    int demoteOthersDefault(@Param("companyId") Long companyId, @Param("itemId") Long itemId,
                            @Param("keepSupplierId") Long keepSupplierId);

    /** 同物品其余记录的优选位让位（is_preferred 唯一性同上）。 */
    @Update("UPDATE gad_item_supplier SET is_preferred = 0, updated_at = NOW(3)"
            + " WHERE company_id = #{companyId} AND item_id = #{itemId} AND supplier_id <> #{keepSupplierId}"
            + "   AND is_preferred = 1 AND status = 'ACTIVE'")
    int demoteOthersPreferred(@Param("companyId") Long companyId, @Param("itemId") Long itemId,
                              @Param("keepSupplierId") Long keepSupplierId);

    /** 请购/比价下拉：仅 ACTIVE 合作中（SV-E07：待确认、暂停、终止一律不出现）。 */
    @Select("SELECT * FROM gad_item_supplier WHERE company_id = #{companyId} AND item_id = #{itemId}"
            + " AND status = 'ACTIVE' ORDER BY is_default DESC, is_preferred DESC, id ASC")
    List<ItemSupplier> selectActiveByItem(@Param("companyId") Long companyId, @Param("itemId") Long itemId);
}
