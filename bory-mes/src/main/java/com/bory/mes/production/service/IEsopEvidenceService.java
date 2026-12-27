package com.bory.mes.production.service;

import java.util.List;

import com.bory.mes.production.domain.MesEsopEvidence;
import com.bory.mes.production.domain.dto.EsopEvidenceRegisterDTO;

/**
 * ESOP 证据服务（§3.2.7 五要素 + DMS file_id 引用；绑定同事务闭环，不留 TEMPORARY 孤儿 A03-30/FE-G45）。
 *
 * @author bory
 * @date 2026-12-28
 */
public interface IEsopEvidenceService
{
    /** 登记证据（file_id 引用 DMS；缺文件引用→绑定 FAILED 提示重采） */
    Long register(EsopEvidenceRegisterDTO dto);

    /** 主管复核（PENDING→CONFIRMED/REJECTED） */
    int review(Long evidenceId, String reviewStatus, String comment);

    /** 作废（追加式，不做物理删除；void 四字段留痕） */
    int voidEvidence(Long evidenceId, String reason);

    List<MesEsopEvidence> listByExecution(Long executionId);

    List<MesEsopEvidence> selectList(MesEsopEvidence query);

    MesEsopEvidence selectById(Long id);
}
