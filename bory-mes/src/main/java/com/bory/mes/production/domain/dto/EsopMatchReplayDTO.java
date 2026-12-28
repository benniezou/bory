package com.bory.mes.production.domain.dto;

import java.io.Serializable;

/**
 * ESOP 历史回放请求（FE-03 §七 POST /mes/esop/match/replay；只读快照回放，与 test 重算分离 Z06）。
 *
 * @author bory
 * @date 2026-12-28
 */
public class EsopMatchReplayDTO implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 已落库匹配主记录 ID（只读回放，绝不重算） */
    private Long matchId;

    public Long getMatchId() { return matchId; }
    public void setMatchId(Long matchId) { this.matchId = matchId; }
}
