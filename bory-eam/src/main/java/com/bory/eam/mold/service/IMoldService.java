package com.bory.eam.mold.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.eam.mold.domain.Mold;
import com.bory.eam.mold.domain.dto.MoldAvailableQuery;
import com.bory.eam.mold.domain.dto.MoldOwnershipDTO;
import com.bory.eam.mold.domain.dto.MoldQuery;
import com.bory.eam.mold.domain.dto.MoldSaveDTO;
import com.bory.eam.mold.domain.dto.MoldScrapDTO;
import com.bory.eam.mold.domain.dto.MoldSiteChangeDTO;
import com.bory.eam.mold.domain.vo.MoldDetailVO;

/**
 * 模具主档服务（design §4.2.1 / §7.1）
 * <p>
 * 建档校验、编号唯一、INIT 寿命台账、稀疏更新、删除守卫与启停都在本层的实现类；
 * 状态变更一律经 IMoldStateService，本接口只提供「提交验收/验收通过」两个业务动作。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IMoldService
{
    /**
     * 分页查询：编码/名称模糊，类型/状态/所有权/预警等级精确。
     */
    IPage<Mold> selectMoldPage(Page<Mold> page, MoldQuery query);

    /**
     * 档案详情：主档 + 适用产品/组件/附件 + 寿命台账/状态历史/位置历史（日志各最近 20 条）。
     */
    MoldDetailVO selectMoldDetail(Long id);

    /**
     * 按主键查询模具主档（跨模块只读端口）。
     *
     * @param id 模具ID
     * @return 模具主档，入参为空或不存在返回 null
     */
    Mold selectMoldById(Long id);

    /**
     * 可用模具（design §7.1 / §5.1 第 4 步同一口径）：enabled=1、AVAILABLE、无 USING；
     * 给定物料/BOM 时，有启用适用产品配置的模具须命中且当天在有效期内，无配置放行。
     */
    List<Mold> selectAvailableMolds(MoldAvailableQuery query);

    /**
     * 建档：状态 DRAFT、enabled=1、寿命基线 0，同事务写 INIT:<id> 台账。
     *
     * @return 新模具ID
     */
    Long insertMold(MoldSaveDTO dto, String operator);

    /**
     * 编辑：编号不可变；所有权/位置变更走专用操作；寿命方式与设计寿命仅草稿且无消耗时允许修改。
     */
    void updateMold(MoldSaveDTO dto, String operator);

    /**
     * 删除：仅 DRAFT/SCRAPPED 且无 USING 使用记录，同事务清理产品/组件/附件。
     */
    void deleteMold(Long id);

    /**
     * 启用/停用：只改 enabled，不动 status；已报废不允许重新启用。
     */
    void changeEnabled(Long id, Integer enabled, String operator);

    /**
     * 提交验收：DRAFT → PENDING_ACCEPTANCE（前置：类型/寿命/所有权齐全）。
     */
    void submitAcceptance(Long id, String operator);

    /**
     * 验收通过：PENDING_ACCEPTANCE → AVAILABLE，并回填验收日期（为空时）。
     */
    void acceptMold(Long id, String operator);

    /**
     * 所有权变更（design §5.5）：离开 COMPANY 时清空固定资产；写状态日志记录旧→新与原因。
     */
    void changeOwnership(Long id, MoldOwnershipDTO dto, String operator);

    /**
     * 位置移动（design §5.5）：更新 site_id/site_name（全路径快照），写 mold_location_log。
     */
    void changeSite(Long id, MoldSiteChangeDTO dto, String operator);

    /**
     * 报废（design §5.5）：非 IN_USE 且无 USING，置 SCRAPPED + enabled=0，写状态日志。
     */
    void scrapMold(Long id, MoldScrapDTO dto, String operator);
}
