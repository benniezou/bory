package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.ItemQuotation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 物品报价 Mapper。
 *
 * <p>报价历史只追加不覆盖（Q1/G4）；当前有效报价 = 未删除、已确认、未作废、未被更正
 * 且失效日≥今天的最新一条（02.1.2 §5.3）；作废/更正/确认均为 CAS 状态位更新，
 * 记录保留在历史中（Q4/Q5/Q6）。
 */
@Mapper
public interface ItemQuotationMapper extends BaseMapper<ItemQuotation> {

    /** 报价编号唯一（uk_gad_quotation_no：company_id + quotation_no + del_flag）。 */
    @Select("SELECT COUNT(1) FROM gad_item_quotation"
            + " WHERE company_id = #{companyId} AND quotation_no = #{quotationNo} AND del_flag = '0'")
    long countSameNo(@Param("companyId") Long companyId, @Param("quotationNo") String quotationNo);

    /** 历史列表（物品×供应商维度，倒序；过期报价保留展示但不参与比价，Q3）。 */
    @Select("SELECT * FROM gad_item_quotation WHERE company_id = #{companyId} AND item_id = #{itemId}"
            + " AND del_flag = '0'"
            + " AND (#{supplierId} IS NULL OR supplier_id = #{supplierId})"
            + " ORDER BY created_at DESC, id DESC LIMIT #{limit}")
    List<ItemQuotation> selectHistory(@Param("companyId") Long companyId, @Param("itemId") Long itemId,
                                      @Param("supplierId") Long supplierId, @Param("limit") int limit);

    /** 当前有效报价（请购预估单价默认带出，02.1.3 §3；口径同 02.1.2 §5.3）。 */
    @Select("SELECT * FROM gad_item_quotation WHERE company_id = #{companyId} AND item_id = #{itemId}"
            + " AND del_flag = '0' AND is_confirmed = 1 AND is_void = 0 AND is_corrected = 0"
            + " AND (valid_from IS NULL OR valid_from <= CURDATE()) AND valid_to >= CURDATE()"
            + " AND (#{supplierId} IS NULL OR supplier_id = #{supplierId})"
            + " ORDER BY created_at DESC, id DESC LIMIT 1")
    ItemQuotation selectCurrentEffective(@Param("companyId") Long companyId, @Param("itemId") Long itemId,
                                         @Param("supplierId") Long supplierId);

    /** CAS 确认（Q4：仅未确认、未作废、未被更正的记录可确认）。 */
    @Update("UPDATE gad_item_quotation"
            + " SET is_confirmed = 1, updated_by = #{operator}, updated_at = NOW(),"
            + "     version_no = version_no + 1"
            + " WHERE id = #{id} AND company_id = #{companyId} AND del_flag = '0'"
            + "   AND is_confirmed = 0 AND is_void = 0 AND is_corrected = 0")
    int markConfirmed(@Param("id") Long id, @Param("companyId") Long companyId,
                      @Param("operator") Long operator);

    /** CAS 作废（Q5：is_void=1 + 原因必填，记录保留历史，不逻辑删除）。 */
    @Update("UPDATE gad_item_quotation"
            + " SET is_void = 1, void_reason = #{reason}, updated_by = #{operator}, updated_at = NOW(),"
            + "     version_no = version_no + 1"
            + " WHERE id = #{id} AND company_id = #{companyId} AND del_flag = '0'"
            + "   AND is_void = 0")
    int markVoid(@Param("id") Long id, @Param("companyId") Long companyId,
                 @Param("reason") String reason, @Param("operator") Long operator);

    /** CAS 标记被更正（Q6：更正链仅一层，已作废/已被更正不可再更正）。 */
    @Update("UPDATE gad_item_quotation"
            + " SET is_corrected = 1, correct_reason = #{reason}, updated_by = #{operator},"
            + "     updated_at = NOW(), version_no = version_no + 1"
            + " WHERE id = #{id} AND company_id = #{companyId} AND del_flag = '0'"
            + "   AND is_corrected = 0 AND is_void = 0")
    int markCorrected(@Param("id") Long id, @Param("companyId") Long companyId,
                      @Param("reason") String reason, @Param("operator") Long operator);
}
