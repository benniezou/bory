package com.bory.system.constant;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 统一删除日志（sys_delete_log）已接入域清单（BORY-12-0046）。
 * <p>
 * 登记口径：业务删除点已在服务层调用 {@code ISysDeleteLogService.record}，
 * 条目格式 {@code 模块/业务类型}，与写入 sys_delete_log 的 module、biz_type 列一致。
 * 新增域接入时必须同步登记本清单（单测
 * {@code SysDeleteLogServiceImplTest} 固化了当前清单快照，防漏登记/防误删）。
 * </p>
 * <p>
 * 尚未接入且已有域内变更日志兜底的：customer（customer_change_log）、site（site_change_log）；
 * 其余域（客户/销售/库存/QMS/PLM/AMS 等）接入范围待审计队列表逐域排期确认。
 * </p>
 *
 * @author bory
 * @date 2026-12-12
 */
public final class SysDeleteLogRegisteredDomains
{
    /** ERP：供应商主档删除（SupplierServiceImpl#deleteSupplierByIds） */
    public static final String ERP_SUPPLIER = "ERP/SUPPLIER";

    /** ERP：采购订单删除（PurchaseOrderServiceImpl） */
    public static final String ERP_PURCHASE_ORDER = "ERP/PURCHASE_ORDER";

    /** ERP：采购申请删除（PurchaseRequisitionServiceImpl） */
    public static final String ERP_PURCHASE_REQUISITION = "ERP/PURCHASE_REQUISITION";

    /** MD：物料主档删除（MaterialServiceImpl） */
    public static final String MD_MATERIAL = "MD/MATERIAL";

    /** MD：BOM 删除（MaterialBomServiceImpl） */
    public static final String MD_BOM = "MD/BOM";

    /** MES：MRP 计划删除（MrpPlanServiceImpl） */
    public static final String MES_MRP_PLAN = "MES/MRP_PLAN";

    /** MES：生产工单删除（ProductionOrderServiceImpl） */
    public static final String MES_PRODUCTION_ORDER = "MES/PRODUCTION_ORDER";

    /** PMC：需求删除（PmcDemandServiceImpl） */
    public static final String PMC_DEMAND = "PMC/DEMAND";

    /** PMC：变更单删除（PmcChangeServiceImpl） */
    public static final String PMC_CHANGE_ORDER = "PMC/CHANGE_ORDER";

    /** FMS：凭证删除（FmVoucherServiceImpl） */
    public static final String FMS_VOUCHER = "FMS/VOUCHER";

    /** 已接入清单（只读） */
    public static final Set<String> REGISTERED;

    static
    {
        Set<String> set = new LinkedHashSet<>();
        set.add(ERP_SUPPLIER);
        set.add(ERP_PURCHASE_ORDER);
        set.add(ERP_PURCHASE_REQUISITION);
        set.add(MD_MATERIAL);
        set.add(MD_BOM);
        set.add(MES_MRP_PLAN);
        set.add(MES_PRODUCTION_ORDER);
        set.add(PMC_DEMAND);
        set.add(PMC_CHANGE_ORDER);
        set.add(FMS_VOUCHER);
        REGISTERED = java.util.Collections.unmodifiableSet(set);
    }

    /**
     * 判断某删除点所属 模块/业务类型 是否已登记接入。
     *
     * @param module  模块：ERP/MD/MES/PMC/FMS
     * @param bizType 业务类型：SUPPLIER/MATERIAL/BOM 等
     * @return true 表示该组合在已接入清单内
     */
    public static boolean isRegistered(String module, String bizType)
    {
        return module != null && bizType != null && REGISTERED.contains(module + "/" + bizType);
    }

    private SysDeleteLogRegisteredDomains()
    {
    }
}
