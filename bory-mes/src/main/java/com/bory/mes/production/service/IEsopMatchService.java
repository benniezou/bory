package com.bory.mes.production.service;

import java.util.List;

import com.bory.mes.production.domain.MesEsopMatch;
import com.bory.mes.production.domain.dto.EsopMatchRequestDTO;
import com.bory.mes.production.domain.vo.EsopMatchResultVO;

/**
 * ESOP 匹配服务（§8.1 全 11 步 + §10 三端点分权）。
 * <p>
 * request_key 语义（Z06）：execute=正式落库幂等（同键重放零写）；test=模拟（服务端生成一次性键，
 * 不占用现场幂等空间）；replay=只读快照恒等，绝不重算。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public interface IEsopMatchService
{
    /** 正式匹配（落库；同 request_key 幂等返回既有结果，零写） */
    EsopMatchResultVO execute(EsopMatchRequestDTO request);

    /** 匹配模拟（预演，可选择不落库；配置者排错用，权限 test 与 execute 分权 Z11） */
    EsopMatchResultVO test(EsopMatchRequestDTO request);

    /** 回放：按 matchId 读三快照恒等重建返回，不重算（Z06） */
    EsopMatchResultVO replay(Long matchId);

    /** 匹配解释：按已落库快照重渲染逐维度结构化判定（只读零写，候选级 dimensionResults 透出） */
    EsopMatchResultVO explanation(Long matchId);

    /** 匹配明细（候选 + 命中规则引用） */
    EsopMatchResultVO detail(Long matchId);

    /** 全部候选列表（含未入选；只读快照回放，FE-03 §七） */
    List<EsopMatchResultVO.CandidateVO> candidates(Long matchId);

    /** 匹配快照只读回放（恒等当时，FE-03 §七） */
    EsopMatchResultVO snapshot(Long matchId);

    /** 历史分页查询 */
    com.baomidou.mybatisplus.core.metadata.IPage<MesEsopMatch> selectPage(
            com.baomidou.mybatisplus.extension.plugins.pagination.Page<MesEsopMatch> page, MesEsopMatch query);
}
