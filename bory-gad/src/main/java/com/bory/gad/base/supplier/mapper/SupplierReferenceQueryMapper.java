package com.bory.gad.base.supplier.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 供应商域跨模块只读校验：启用币种、业务单据引用计数。 */
@Mapper
public interface SupplierReferenceQueryMapper {

    @Select("SELECT COUNT(1) FROM md_currency WHERE currency_code = #{currencyCode} AND status = 1")
    int countEnabledCurrency(@Param("currencyCode") String currencyCode);

    /**
     * 统计 17 张 GAD 业务表中对供应商的未删除引用；存在任一引用即阻断主档删除。
     * 有 del_flag 的表过滤未删除记录，无 del_flag 的表按全部历史记录保守阻断。
     */
    @Select("SELECT "
            + "(SELECT COUNT(1) FROM gad_arrival WHERE supplier_id = #{supplierId} AND del_flag = '0') "
            + "+ (SELECT COUNT(1) FROM gad_canteen_expense WHERE supplier_id = #{supplierId}) "
            + "+ (SELECT COUNT(1) FROM gad_contract WHERE supplier_id = #{supplierId}) "
            + "+ (SELECT COUNT(1) FROM gad_dormitory_maintenance_line WHERE supplier_id = #{supplierId}) "
            + "+ (SELECT COUNT(1) FROM gad_expense WHERE supplier_id = #{supplierId}) "
            + "+ (SELECT COUNT(1) FROM gad_invoice_register WHERE supplier_id = #{supplierId} AND del_flag = '0') "
            + "+ (SELECT COUNT(1) FROM gad_item_quotation WHERE supplier_id = #{supplierId} AND del_flag = '0') "
            + "+ (SELECT COUNT(1) FROM gad_item_supplier WHERE supplier_id = #{supplierId}) "
            + "+ (SELECT COUNT(1) FROM gad_meeting_expense WHERE supplier_id = #{supplierId}) "
            + "+ (SELECT COUNT(1) FROM gad_purchase_execution WHERE supplier_id = #{supplierId} AND del_flag = '0') "
            + "+ (SELECT COUNT(1) FROM gad_purchase_order_link WHERE supplier_id = #{supplierId}) "
            + "+ (SELECT COUNT(1) FROM gad_receipt WHERE supplier_id = #{supplierId} AND del_flag = '0') "
            + "+ (SELECT COUNT(1) FROM gad_resource_source WHERE supplier_id = #{supplierId}) "
            + "+ (SELECT COUNT(1) FROM gad_service_provider WHERE supplier_id = #{supplierId} AND del_flag = '0') "
            + "+ (SELECT COUNT(1) FROM gad_vehicle_contract WHERE supplier_id = #{supplierId}) "
            + "+ (SELECT COUNT(1) FROM gad_vehicle_energy_record WHERE supplier_id = #{supplierId}) "
            + "+ (SELECT COUNT(1) FROM gad_vehicle_expense WHERE supplier_id = #{supplierId}) "
            + "AS total")
    long countBusinessReferences(@Param("supplierId") Long supplierId);
}
