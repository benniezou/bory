package com.bory.outsource.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.outsource.domain.OsQcRecord;
import com.bory.outsource.domain.dto.OsQcJudgeDTO;
import com.bory.outsource.domain.vo.OsQcRecordDetailVO;

/**
 * 委外质检服务：待检/已检分页、详情与判定入口。
 * <p>判定只做记录锁定与状态守卫，放行动作统一委托 {@link SubcontractPassProcessor}，
 * 与免检行的自动放行走同一条逻辑。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IOutsourceQcService
{
    /**
     * 分页查询：订单/判定结果/质检单号或收货单号关键字。
     */
    IPage<OsQcRecord> selectQcPage(Page<OsQcRecord> page, OsQcRecord query);

    /**
     * 聚合详情：质检记录 + 收货单 + 收货明细 + 订单行。
     */
    OsQcRecordDetailVO selectQcDetail(Long id);

    /**
     * 判定放行：锁记录，仅 PENDING 可判；已判定重复提交抛 OS_QC_ALREADY_JUDGED。
     *
     * @throws com.bory.common.exception.ServiceException 记录不存在 / 已判定 /
     *         数量不守恒或倒冲不足（委托处理器抛出）
     */
    void judge(Long id, OsQcJudgeDTO dto, String operator);
}
