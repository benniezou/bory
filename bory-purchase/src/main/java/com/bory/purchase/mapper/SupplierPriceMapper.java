package com.bory.purchase.mapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.purchase.domain.SupplierPrice;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 供应商采购价格 Mapper
 *
 * @author bory
 * @date 2026-11-29
 */
public interface SupplierPriceMapper extends BaseMapper<SupplierPrice>
{
    /**
     * 查询与待保存价格「同供货关系 + 同价格类型」且「数量区间交叉 + 有效期交叉」的已有阶梯。
     * <p>
     * 交叉判定：新下限 ≤ 旧上限（旧上限为空视为无穷大），且 新上限为空或新上限 ≥ 旧下限。
     * excludeId 用于修改时排除自身。
     * </p>
     */
    @Select("select * from supplier_price where del_flag = '0' "
            + "and supplier_material_id = #{supplierMaterialId} and price_type = #{priceType} "
            + "and (#{excludeId} is null or id <> #{excludeId}) "
            + "and effective_date <= #{expiryDate} and expiry_date >= #{effectiveDate} "
            + "and (max_qty is null or min_qty <= #{maxQty} or #{maxQty} is null) "
            + "and (max_qty is null or max_qty >= #{minQty})")
    List<SupplierPrice> selectOverlappingPrices(@Param("supplierMaterialId") Long supplierMaterialId,
                                                @Param("priceType") String priceType,
                                                @Param("effectiveDate") LocalDate effectiveDate,
                                                @Param("expiryDate") LocalDate expiryDate,
                                                @Param("minQty") BigDecimal minQty,
                                                @Param("maxQty") BigDecimal maxQty,
                                                @Param("excludeId") Long excludeId);

    /**
     * 查询某供货关系在基日、某数量下生效的价格阶梯。
     * <p>
     * 排序即取价优先级：特殊批复价 &gt; 协议价 &gt; 临时价，同类型取数量下限最高的档位
     * （更精准的阶梯），同档位取最新创建的一条。
     * </p>
     */
    @Select("select * from supplier_price where del_flag = '0' and supplier_material_id = #{supplierMaterialId} "
            + "and price_status = 'ACTIVE' "
            + "and effective_date <= #{baseDate} and expiry_date >= #{baseDate} "
            + "and min_qty <= #{qty} and (max_qty is null or max_qty >= #{qty}) "
            + "order by field(price_type, 'SPECIAL', 'AGREEMENT', 'SPOT'), min_qty desc, create_time desc")
    List<SupplierPrice> selectValidPrices(@Param("supplierMaterialId") Long supplierMaterialId,
                                          @Param("baseDate") LocalDate baseDate,
                                          @Param("qty") BigDecimal qty);
}
