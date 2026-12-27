package com.bory.pm.service;

import com.bory.pm.domain.DeliverableVersion;
import com.bory.pm.domain.dto.DeliverableHandoverDTO;
import com.bory.pm.domain.dto.DeliverableVersionReviewDTO;
import com.bory.pm.domain.dto.DeliverableVersionSaveDTO;
import com.bory.pm.domain.dto.DeliverableWaiveDTO;

import java.util.List;

/**
 * 交付物版本服务（pm-spec §8.2）
 * <p>
 * 六态状态机：DRAFT→SUBMITTED→UNDER_REVIEW→ACCEPTED/REJECTED；SUBMITTED/UNDER_REVIEW/
 * REJECTED→WITHDRAWN；ACCEPTED 终态（SUPERSEDED 由主档当前性派生，不落库）。
 * EXIT 机器判据（AUDIT-002 §九）：required_flag=1 且 accept_required=1 的交付物
 * 须存在 ACCEPTED 版本行——{@link #listExitMissingDeliverableIds} 供结项/阶段门检查计算。
 *
 * @author bory
 * @date 2026-12-27
 */
public interface IDeliverableVersionService
{
    /** 版本列表（按创建时间倒序） */
    List<DeliverableVersion> listVersions(Long deliverableId);

    /** 创建版本行（DRAFT）：按主档 source_type 跑 NATIVE/REFERENCE 二分校验②③，同成果同版本号唯一① */
    Long createVersion(Long deliverableId, DeliverableVersionSaveDTO dto);

    /** 提交：仅 DRAFT→SUBMITTED；主档已移交（HANDOVER）禁止 */
    boolean submit(Long versionId);

    /** 进入评审：仅 SUBMITTED→UNDER_REVIEW */
    boolean startReview(Long versionId);

    /** 评审裁决：SUBMITTED/UNDER_REVIEW→ACCEPTED/REJECTED，落评审四要素（验收证据可追溯） */
    boolean review(Long versionId, DeliverableVersionReviewDTO dto);

    /** 撤回：DRAFT/SUBMITTED/UNDER_REVIEW/REJECTED→WITHDRAWN；ACCEPTED 不可撤回（当前性由主档派生） */
    boolean withdraw(Long versionId);

    /** 豁免：主档 delivery_status→WAIVED，原因必填留痕（PM-T40） */
    boolean waive(Long deliverableId, DeliverableWaiveDTO dto);

    /** 移交：要求存在 ACCEPTED 版本行；主档 delivery_status→HANDOVER，ACCEPTED 版本行 frozen_flag=1（不变量二） */
    boolean handover(Long deliverableId, DeliverableHandoverDTO dto);

    /** 指定交付物集合中存在 ACCEPTED 版本行的子集（EXIT 判据计算用） */
    List<Long> listDeliverableIdsWithAcceptedVersion(List<Long> deliverableIds);

    /**
     * 结项/阶段门 EXIT 判据：返回 required_flag=1 且 accept_required=1、既无 ACCEPTED 版本行
     * 又未达存量有效交付状态（DELIVERY_VALID，含 WAIVED）的交付物ID列表。
     */
    List<Long> listExitMissingDeliverableIds(Long projectId, Long phaseId);
}
