package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.DirectPurchaseLimit;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

/** 直接采购限额 Mapper（配置侧 + 执行时授权校验读取）。 */
@Mapper
public interface DirectPurchaseLimitMapper extends BaseMapper<DirectPurchaseLimit> {

    /** 采购日有效的启用限额（生效区间闭区间）。 */
    @Select("SELECT * FROM gad_direct_purchase_limit"
            + " WHERE company_id = #{companyId} AND status = 'ACTIVE' AND del_flag = '0'"
            + "   AND effective_from <= #{purchaseDate}"
            + "   AND (effective_to IS NULL OR effective_to >= #{purchaseDate})")
    List<DirectPurchaseLimit> selectEffective(@Param("companyId") Long companyId,
                                              @Param("purchaseDate") LocalDate purchaseDate);

    /** 经办人持有的有效角色标识（三重校验之一：角色维度）。 */
    @Select("SELECT r.role_key FROM sys_user_role ur"
            + " JOIN sys_role r ON r.role_id = ur.role_id"
            + " WHERE ur.user_id = #{userId} AND r.status = '0' AND r.del_flag = '0'")
    List<String> selectUserRoleKeys(@Param("userId") Long userId);

    /** 同角色+分类的配置重复检测（uk 里 category_id 为 NULL 时不互斥，服务层补判）。 */
    @Select("SELECT COUNT(1) FROM gad_direct_purchase_limit"
            + " WHERE company_id = #{companyId} AND role_key = #{roleKey} AND del_flag = '0'"
            + "   AND ((#{categoryId} IS NULL AND category_id IS NULL) OR category_id = #{categoryId})"
            + "   AND id <> IFNULL(#{excludeId}, 0)")
    long countSameConfig(@Param("companyId") Long companyId, @Param("roleKey") String roleKey,
                         @Param("categoryId") Long categoryId, @Param("excludeId") Long excludeId);

    /** 分类名（列表展示补全，只读裸 SQL）。 */
    @Select("SELECT c.category_name FROM gad_item_category c"
            + " WHERE c.id = #{categoryId} AND c.company_id = #{companyId} AND c.del_flag = '0' LIMIT 1")
    String selectCategoryName(@Param("companyId") Long companyId, @Param("categoryId") Long categoryId);
}
