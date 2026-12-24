package com.bory.system.service;

/**
 * 统一删除日志服务。
 * <p>
 * 各业务域删除单据前调用，记录删除人、时间、原因与删除前关键字段快照；
 * 与业务删除共用事务，业务回滚时日志一并回滚。
 * </p>
 *
 * @author bory
 * @date 2026-12-12
 */
public interface IDeleteLogService
{
    /**
     * 记录一条删除日志
     *
     * @param module         模块：SCM/ERP/MD/MES/PMC/FMS
     * @param bizType        业务类型：SUPPLIER/MATERIAL/BOM/PURCHASE_ORDER 等
     * @param bizId          业务主键
     * @param bizCode        业务编码快照（单号/料号/工单号）
     * @param beforeSnapshot 删除前关键字段快照，服务内序列化为 JSON
     * @param reason         删除原因，可为空
     * @param operator       操作人；为空时取当前登录用户，未登录回落 SYSTEM
     */
    void record(String module, String bizType, Long bizId, String bizCode,
            Object beforeSnapshot, String reason, String operator);
}
