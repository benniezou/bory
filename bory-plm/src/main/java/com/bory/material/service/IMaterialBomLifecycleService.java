package com.bory.material.service;

import java.util.List;

import com.bory.material.domain.MaterialBomEcnLog;
import com.bory.material.domain.MaterialBomItem;

/**
 * BOM 生命周期Service接口（草稿明细保存、复制升版、发布生效、ECN 记录）
 * <p>
 * 三条硬约束：① 只有草稿允许改明细；② 升版生成新草稿并自动开一张待审 ECN；
 * ③ 发布在成品物料行锁内串行切换默认版本，旧默认版本自动归档。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface IMaterialBomLifecycleService
{
    /**
     * 受控保存草稿 BOM 子件明细（强制校验草稿状态 + 防循环引用，整表替换）
     *
     * @param bomId    BOM主键ID
     * @param itemList 子件明细（含可选替代料）
     * @param operator 操作人账号
     */
    void saveBomItemsControlled(Long bomId, List<MaterialBomItem> itemList, String operator);

    /**
     * BOM 版本复制升版：生成新草稿、复制子件与替代料，并创建待审 ECN 记录
     *
     * @param sourceBomId  源BOM主键ID
     * @param newBomNo     新BOM单号，留空由编码中心发号
     * @param newVersion   新版本号，留空按源版本号自增
     * @param changeReason 变更原因
     * @param operator     操作人账号
     * @return 新BOM主键ID
     */
    Long upgradeBomVersion(Long sourceBomId, String newBomNo, String newVersion, String changeReason, String operator);

    /**
     * BOM 发布生效：加成品物料行锁、归档旧默认版本、激活当前版本并写回 ECN 差异
     *
     * @param bomId    BOM主键ID
     * @param operator 操作人账号
     */
    void publishBom(Long bomId, String operator);

    /**
     * BOM 归档（BORY-12-0132）：仅允许「已发布 -> 已归档」，归档同时取消默认版本标志，
     * 引擎侧（只认已发布+默认）自然不再展开该版本，并写一条 ECN 留痕。
     *
     * @param bomId    BOM主键ID
     * @param operator 操作人账号
     */
    void archiveBom(Long bomId, String operator);

    /**
     * BOM 取消归档：仅允许「已归档 -> 已发布」恢复为默认生效版本；
     * 同一成品同类型下已存在其它已发布版本时拒绝，避免破坏「唯一生效版本」不变式。
     *
     * @param bomId    BOM主键ID
     * @param operator 操作人账号
     */
    void unarchiveBom(Long bomId, String operator);

    /**
     * 查询成品物料对应的 ECN 工程变更记录
     *
     * @param parentMaterialId 成品物料ID
     * @return 变更记录集合（按创建时间倒序）
     */
    List<MaterialBomEcnLog> listEcnLogsByParentMaterial(Long parentMaterialId);
}
