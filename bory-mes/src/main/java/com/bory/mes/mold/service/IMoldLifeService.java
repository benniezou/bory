package com.bory.mes.mold.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.mes.mold.domain.Mold;
import com.bory.mes.mold.domain.MoldLifeRecord;
import com.bory.mes.mold.domain.dto.AdjustLifeDTO;
import com.bory.mes.mold.domain.dto.ChangeDesignLifeDTO;
import com.bory.mes.mold.domain.dto.MoldLifeRecordQuery;
import com.bory.mes.mold.domain.dto.MoldWarningQuery;
import com.bory.mes.mold.domain.dto.ReleaseLifeDTO;
import com.bory.mes.mold.domain.vo.MoldLifeRecordVO;
import com.bory.mes.mold.domain.vo.WarningRefreshResult;

/**
 * 模具寿命服务（design §5.4 / §7.3 / §9）
 * <p>
 * 台账、人工调整、设计寿命修改、超寿命放行与预警刷新的唯一入口：
 * 调整/放行固定先锁 mold 行再校验；台账 ADJUST:&lt;雪花ID&gt; 只追加；
 * 状态变更一律走 {@link IMoldStateService}，本服务不直接改 status。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IMoldLifeService
{
    /**
     * 寿命台账分页（模具/变动类型/时间范围，按 create_time 倒序）
     */
    IPage<MoldLifeRecordVO> selectRecordPage(Page<MoldLifeRecord> page, MoldLifeRecordQuery query);

    /**
     * 人工调整累计寿命（design §5.4）：change_qty 可正可负，调整后不得为负；
     * 写 ADJUST:&lt;雪花ID&gt; 台账，原因必填；不自动解锁，锁定态需走放行。
     */
    MoldLifeRecord adjustLife(AdjustLifeDTO dto, String operator);

    /**
     * 修改设计寿命（design §5.4 基线变更）：必须 > 0，原因必填；
     * 重算 remaining_life/life_rate/warning_life/预警等级，写状态日志留痕，
     * 不改变模具状态（不自动解锁）。
     */
    Mold changeDesignLife(ChangeDesignLifeDTO dto, String operator);

    /**
     * 超寿命放行（design §5.4）：qty &gt; 0 累加 life_release_qty；
     * 额度足以覆盖超寿命量且状态 LOCKED 时恢复 AVAILABLE，并写状态日志
     * （含放行量/审批人/原因）。
     */
    Mold releaseLife(Long moldId, ReleaseLifeDTO dto, String operator);

    /**
     * 寿命预警列表（design §7.3）：默认只返回 WARNING/ALARM/CRITICAL，
     * 按 CRITICAL → ALARM → WARNING、寿命比例降序排序。
     */
    IPage<Mold> selectWarningPage(Page<Mold> page, MoldWarningQuery query);

    /**
     * 预警刷新（design §9，供 moldLifeWarningTask 调用）：按类型阈值重算
     * life_warning_level；对超寿命但未锁定的 AVAILABLE/REPAIRING 模具兜底锁定。
     * 幂等：等级未变不更新，状态已锁定不再写日志。
     */
    WarningRefreshResult refreshWarningLevels();
}
