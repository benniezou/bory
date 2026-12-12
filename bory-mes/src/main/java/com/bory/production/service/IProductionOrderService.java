package com.bory.production.service;

import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.production.domain.ProductionOrder;
import com.bory.production.domain.ProductionWorkReport;
import com.bory.production.domain.dto.MoCompleteRequest;
import com.bory.production.domain.dto.MoPickRequest;
import com.bory.production.domain.vo.MoReleaseResultVO;
import com.bory.production.domain.vo.WorkshopLoadVO;

/**
 * 生产工单服务
 * <p>
 * 状态机：DRAFT →（下达锁料）RELEASED →（首次领料/报工）IN_PROGRESS
 * →（完工入库）PARTIAL_COMPLETED / COMPLETED；DRAFT/RELEASED 可 CANCELLED，
 * 一旦领料或完工入账即禁止作废（需先处理库存单据）。
 * 库存动作全部委托 bory-inventory：锁料写 inv_reservation，领料走 PRODUCTION_PICK 出库单，
 * 完工入库走 PRODUCTION 入库单，本服务只维护工单自身数量与状态。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public interface IProductionOrderService
{
    /**
     * 工单分页查询（工单号/产品模糊，状态/类型/齐套/车间精确）
     */
    IPage<ProductionOrder> selectMoPage(Page<ProductionOrder> page, ProductionOrder query);

    /**
     * 工单详情：主档 + 用料行（含未领量）+ 工序报工记录
     */
    ProductionOrder selectMoById(Long id);

    /**
     * 新建草稿工单：工单号由编码中心 PRODUCTION_ORDER 发号。
     * <p>
     * 未传用料行时按产品「已发布 + 默认版本」制造 BOM 单层展开；传了用料行则原样落库，
     * 需求数量按 计划数量 × 单耗 × (1 + 损耗率/100) 重算。
     * </p>
     *
     * @return 新工单ID
     */
    Long createMo(ProductionOrder mo, String operator);

    /**
     * 修改草稿工单：用料行整单重建，计划数量变更时同步重算需求数量
     */
    void updateMo(ProductionOrder mo, String operator);

    /**
     * 批量删除草稿工单（用料行物理清理）
     *
     * @return 受影响的行数
     */
    int deleteMoByIds(Long[] ids);

    /**
     * 下达工单并按发料仓库 FIFO 预占库存，缺口同步写入 MRP 采购建议。
     * <p>
     * 可对已下达工单重复调用做补锁：只锁未预占的差额，已有 OPEN 建议会被更新而非重复新增。
     * </p>
     *
     * @param moId               工单ID
     * @param warehouseSiteId    默认发料仓库，仅用于用料行未指定仓库时兜底
     * @param operator           操作人
     */
    MoReleaseResultVO releaseMo(Long moId, Long warehouseSiteId, String operator);

    /**
     * 生产领料：按发料仓库分组生成 PRODUCTION_PICK 出库单并立即过账，
     * 命中预占的行由出库引擎核销预占，过账后回写用料行已领数量。
     *
     * @return 生成的出库单号列表
     */
    List<String> pickMaterials(MoPickRequest request, String operator);

    /**
     * 工序报工：追加一条报工记录，并把已下达工单推进为生产中；
     * 同工单同工序累计（合格+报废）不得超过工单计划数量，超报直接拒绝。
     *
     * @return 落库后的报工记录
     */
    ProductionWorkReport reportWork(ProductionWorkReport report, String operator);

    /**
     * 完工入库：生成 PRODUCTION 入库单并走完「提交 → 审核 → 过账」，回写完工数量与工单状态；
     * 整单完工时释放剩余预占。已完工（COMPLETED）工单再次提交由状态校验拒绝，
     * 累计完工数量不得超过计划数量；工单已存在有效报工时，累计完工还不得超过累计合格报工量。
     *
     * @return 入库单ID
     */
    Long completeMo(MoCompleteRequest request, String operator);

    /**
     * 作废工单：释放全部有效预占，本工单的 OPEN 建议置为 IGNORED。
     */
    void cancelMo(Long moId, String operator);

    /**
     * 车间负荷汇总
     */
    List<WorkshopLoadVO> selectWorkshopLoadSummary(Long workshopSiteId, LocalDate beginDate, LocalDate endDate);
}
