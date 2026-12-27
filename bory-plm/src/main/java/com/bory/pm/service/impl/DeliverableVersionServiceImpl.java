package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.domain.DeliverableVersion;
import com.bory.pm.domain.ProjectDeliverable;
import com.bory.pm.domain.dto.DeliverableHandoverDTO;
import com.bory.pm.domain.dto.DeliverableVersionReviewDTO;
import com.bory.pm.domain.dto.DeliverableVersionSaveDTO;
import com.bory.pm.domain.dto.DeliverableWaiveDTO;
import com.bory.pm.mapper.DeliverableVersionMapper;
import com.bory.pm.mapper.ProjectDeliverableMapper;
import com.bory.pm.service.IDeliverableVersionService;
import com.bory.pm.service.IProjectService;
import com.bory.pm.service.SopReferenceReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 交付物版本服务实现（pm-spec §1.3/§2.2/§8.2）
 *
 * @author bory
 * @date 2026-12-27
 */
@Service
public class DeliverableVersionServiceImpl implements IDeliverableVersionService
{
    private static final Logger log = LoggerFactory.getLogger(DeliverableVersionServiceImpl.class);

    /** 允许创建新版本的交付状态（WAIVED 豁免留痕后同样封版，规则⑤视为满足） */
    private static final Set<String> FROZEN_DELIVERY_STATUSES =
            Set.of(ProjectConstants.DELIVERY_HANDOVER, ProjectConstants.DELIVERY_WAIVED);

    /** 状态机转换表（SUPERSEDED 派生不落库，A03 PM-G53） */
    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            ProjectConstants.VERSION_DRAFT, Set.of(ProjectConstants.VERSION_SUBMITTED,
                    ProjectConstants.VERSION_WITHDRAWN),
            ProjectConstants.VERSION_SUBMITTED, Set.of(ProjectConstants.VERSION_UNDER_REVIEW,
                    ProjectConstants.VERSION_ACCEPTED, ProjectConstants.VERSION_REJECTED,
                    ProjectConstants.VERSION_WITHDRAWN),
            ProjectConstants.VERSION_UNDER_REVIEW, Set.of(ProjectConstants.VERSION_ACCEPTED,
                    ProjectConstants.VERSION_REJECTED, ProjectConstants.VERSION_WITHDRAWN),
            ProjectConstants.VERSION_ACCEPTED, Set.of(),
            ProjectConstants.VERSION_REJECTED, Set.of(ProjectConstants.VERSION_WITHDRAWN),
            ProjectConstants.VERSION_WITHDRAWN, Set.of());

    private final DeliverableVersionMapper versionMapper;
    private final ProjectDeliverableMapper deliverableMapper;
    private final IProjectService projectService;
    private final SopReferenceReader sopReferenceReader;

    public DeliverableVersionServiceImpl(DeliverableVersionMapper versionMapper,
                                           ProjectDeliverableMapper deliverableMapper,
                                           IProjectService projectService,
                                           SopReferenceReader sopReferenceReader)
    {
        this.versionMapper = versionMapper;
        this.deliverableMapper = deliverableMapper;
        this.projectService = projectService;
        this.sopReferenceReader = sopReferenceReader;
    }

    @Override
    public List<DeliverableVersion> listVersions(Long deliverableId)
    {
        ProjectDeliverable deliverable = requireDeliverable(deliverableId);
        projectService.requireProjectReadAccess(deliverable.getProjectId());
        LambdaQueryWrapper<DeliverableVersion> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(DeliverableVersion::getDeliverableId, deliverableId)
                .orderByDesc(DeliverableVersion::getGmtCreate)
                .orderByDesc(DeliverableVersion::getId);
        return versionMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createVersion(Long deliverableId, DeliverableVersionSaveDTO dto)
    {
        if (dto == null || !StringUtils.hasText(dto.getVersionNo()))
        {
            throw new ServiceException("版本号不能为空");
        }
        ProjectDeliverable deliverable = requireDeliverable(deliverableId);
        projectService.requireEditableProject(deliverable.getProjectId());
        if (FROZEN_DELIVERY_STATUSES.contains(deliverable.getDeliveryStatus()))
        {
            throw new ServiceException("交付物已移交/已豁免封版，禁止再提交新版本（不变量二）："
                    + deliverable.getDeliveryStatus());
        }
        String sourceType = StringUtils.hasText(dto.getSourceType())
                ? dto.getSourceType() : sourceTypeOf(deliverable);
        // 冗余自主档仅作一致性校验，不改变主档语义（AUDIT-002 §5.2）
        if (dto.getSourceType() != null && !Objects.equals(dto.getSourceType(), sourceTypeOf(deliverable)))
        {
            throw new ServiceException("版本 source_type 与主档权威归属不一致："
                    + dto.getSourceType() + " ≠ " + sourceTypeOf(deliverable));
        }
        // 同成果同版本号唯一（校验①）
        LambdaQueryWrapper<DeliverableVersion> dup = Wrappers.lambdaQuery();
        dup.eq(DeliverableVersion::getDeliverableId, deliverableId)
                .eq(DeliverableVersion::getVersionNo, dto.getVersionNo().trim());
        if (versionMapper.selectCount(dup) > 0)
        {
            throw new ServiceException("同交付物同版本号已存在版本行：" + dto.getVersionNo());
        }

        DeliverableVersion version = new DeliverableVersion();
        version.setDeliverableId(deliverableId);
        version.setVersionNo(dto.getVersionNo().trim());
        version.setSourceType(sourceType);
        if (ProjectConstants.SOURCE_REFERENCE.equals(sourceType))
        {
            // 校验③：REFERENCE 权威三项齐（module 取主档）且禁存文件三件套
            if (!StringUtils.hasText(deliverable.getAuthorityModule()))
            {
                throw new ServiceException("主档缺少权威模块(authority_module)，REFERENCE 版本无法建立");
            }
            requireText(dto.getAuthorityObjectId(), "REFERENCE 版本的权威对象ID");
            requireText(dto.getAuthorityVersion(), "REFERENCE 版本的权威版本号");
            rejectIfPresent(dto.getFileId(), "REFERENCE 版本禁止存 file_id（引用权威对象本身，非附件副本）");
            rejectIfPresent(dto.getFileVersionId(), "REFERENCE 版本禁止存 file_version_id");
            if (StringUtils.hasText(dto.getContentHash()))
            {
                throw new ServiceException("REFERENCE 版本禁止存 content_hash");
            }
            version.setAuthorityObjectId(dto.getAuthorityObjectId().trim());
            version.setAuthorityVersion(dto.getAuthorityVersion().trim());
            // 悬空不修：引用缺失/暂不可校验仅登记日志（§2.1 / Q118 范式），不阻断
            inspectSopReference(deliverable, version);
        }
        else
        {
            // 校验②：NATIVE 必须 file_id 且 authority_* 全空；content_hash 必填
            if (dto.getFileId() == null)
            {
                throw new ServiceException("NATIVE 版本必须提供 file_id");
            }
            requireText(dto.getContentHash(), "NATIVE 版本的内容哈希");
            if (StringUtils.hasText(dto.getAuthorityObjectId())
                    || StringUtils.hasText(dto.getAuthorityVersion()))
            {
                throw new ServiceException("NATIVE 版本禁止填写 authority 权威引用字段");
            }
            version.setFileId(dto.getFileId());
            // file_version_id 依赖 DMS sys_file_version（同批补齐项），可暂缓传空
            version.setFileVersionId(dto.getFileVersionId());
            version.setContentHash(dto.getContentHash().trim());
        }
        version.setSubmitStatus(ProjectConstants.VERSION_DRAFT);
        version.setFrozenFlag(0);
        version.setRemark(dto.getRemark());
        versionMapper.insert(version);
        return version.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean submit(Long versionId)
    {
        DeliverableVersion version = requireVersion(versionId);
        requireTransition(version, ProjectConstants.VERSION_SUBMITTED);
        requireDeliverableEditable(version.getDeliverableId());
        version.setSubmitStatus(ProjectConstants.VERSION_SUBMITTED);
        version.setSubmittedBy(SecurityUtils.getUsername());
        version.setSubmittedAt(LocalDateTime.now());
        return updateVersion(version, "提交版本");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean startReview(Long versionId)
    {
        DeliverableVersion version = requireVersion(versionId);
        requireTransition(version, ProjectConstants.VERSION_UNDER_REVIEW);
        requireDeliverableEditable(version.getDeliverableId());
        version.setSubmitStatus(ProjectConstants.VERSION_UNDER_REVIEW);
        return updateVersion(version, "进入评审");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean review(Long versionId, DeliverableVersionReviewDTO dto)
    {
        if (dto == null || !StringUtils.hasText(dto.getResult()))
        {
            throw new ServiceException("评审结论不能为空");
        }
        if (!StringUtils.hasText(dto.getOpinion()))
        {
            throw new ServiceException("评审意见不能为空（验收证据四要素：评审人/时间/结论/意见）");
        }
        boolean accept = ProjectConstants.VERSION_REVIEW_ACCEPT.equals(dto.getResult());
        if (!accept && !ProjectConstants.VERSION_REVIEW_REJECT.equals(dto.getResult()))
        {
            throw new ServiceException("评审结论仅支持 ACCEPT/REJECT");
        }
        DeliverableVersion version = requireVersion(versionId);
        String target = accept ? ProjectConstants.VERSION_ACCEPTED : ProjectConstants.VERSION_REJECTED;
        requireTransition(version, target);
        requireDeliverableEditable(version.getDeliverableId());
        // 评审人只能署当前登录人本人（Q116 防代签同款纪律）
        version.setSubmitStatus(target);
        version.setReviewResult(accept ? ProjectConstants.VERSION_REVIEW_ACCEPT
                : ProjectConstants.VERSION_REVIEW_REJECT);
        version.setReviewOpinion(dto.getOpinion());
        version.setReviewerUserId(SecurityUtils.getUserId());
        version.setReviewedAt(LocalDateTime.now());
        return updateVersion(version, accept ? "版本验收通过" : "版本评审驳回");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean withdraw(Long versionId)
    {
        DeliverableVersion version = requireVersion(versionId);
        requireTransition(version, ProjectConstants.VERSION_WITHDRAWN);
        requireDeliverableEditable(version.getDeliverableId());
        version.setSubmitStatus(ProjectConstants.VERSION_WITHDRAWN);
        return updateVersion(version, "撤回版本");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean waive(Long deliverableId, DeliverableWaiveDTO dto)
    {
        if (dto == null || !StringUtils.hasText(dto.getReason()))
        {
            throw new ServiceException("豁免原因不能为空（WAIVED 必须留原因且经授权，PM-T40）");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "交付物");
        ProjectDeliverable deliverable = requireDeliverable(deliverableId);
        projectService.requireEditableProject(deliverable.getProjectId());
        if (ProjectConstants.DELIVERY_HANDOVER.equals(deliverable.getDeliveryStatus()))
        {
            throw new ServiceException("已移交的交付物不能再豁免");
        }
        deliverable.setDeliveryStatus(ProjectConstants.DELIVERY_WAIVED);
        deliverable.setRemark(appendNote(deliverable.getRemark(),
                "WAIVED(" + SecurityUtils.getUsername() + ")：" + dto.getReason().trim()));
        deliverable.setVersion(dto.getVersion());
        int rows = deliverableMapper.updateById(deliverable);
        OptimisticLockUtils.checkUpdated(rows, "交付物");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean handover(Long deliverableId, DeliverableHandoverDTO dto)
    {
        ProjectDeliverable deliverable = requireDeliverable(deliverableId);
        projectService.requireEditableProject(deliverable.getProjectId());
        if (ProjectConstants.DELIVERY_HANDOVER.equals(deliverable.getDeliveryStatus()))
        {
            throw new ServiceException("交付物已移交，不能重复移交");
        }
        // 移交前置：存在 ACCEPTED 版本行（版本行未启用时按主档已验收/已交付存量口径兼容）
        LambdaQueryWrapper<DeliverableVersion> acceptedWrapper = Wrappers.lambdaQuery();
        acceptedWrapper.eq(DeliverableVersion::getDeliverableId, deliverableId)
                .eq(DeliverableVersion::getSubmitStatus, ProjectConstants.VERSION_ACCEPTED);
        List<DeliverableVersion> accepted = versionMapper.selectList(acceptedWrapper);
        if (accepted.isEmpty() && !ProjectConstants.DELIVERY_VALID.contains(deliverable.getDeliveryStatus()))
        {
            throw new ServiceException("交付物不存在已验收(ACCEPTED)版本行，不能移交");
        }
        // 不变量二：HANDOVER 后已验收版本行冻结（frozen_flag=1），禁再提交新版
        LocalDateTime now = LocalDateTime.now();
        for (DeliverableVersion version : accepted)
        {
            LambdaUpdateWrapper<DeliverableVersion> freeze = Wrappers.lambdaUpdate();
            freeze.set(DeliverableVersion::getFrozenFlag, 1)
                    .set(DeliverableVersion::getFrozenAt, now)
                    .eq(DeliverableVersion::getId, version.getId())
                    .eq(DeliverableVersion::getSubmitStatus, ProjectConstants.VERSION_ACCEPTED);
            versionMapper.update(null, freeze);
        }
        deliverable.setDeliveryStatus(ProjectConstants.DELIVERY_HANDOVER);
        if (deliverable.getDeliveredAt() == null)
        {
            deliverable.setDeliveredAt(now);
        }
        if (dto != null && dto.getVersion() != null)
        {
            OptimisticLockUtils.requireVersion(dto.getVersion(), "交付物");
            deliverable.setVersion(dto.getVersion());
        }
        if (dto != null && StringUtils.hasText(dto.getRemark()))
        {
            deliverable.setRemark(appendNote(deliverable.getRemark(),
                    "HANDOVER(" + SecurityUtils.getUsername() + ")：" + dto.getRemark().trim()));
        }
        int rows = deliverableMapper.updateById(deliverable);
        OptimisticLockUtils.checkUpdated(rows, "交付物");
        return true;
    }

    @Override
    public List<Long> listDeliverableIdsWithAcceptedVersion(List<Long> deliverableIds)
    {
        if (deliverableIds == null || deliverableIds.isEmpty())
        {
            return List.of();
        }
        LambdaQueryWrapper<DeliverableVersion> wrapper = Wrappers.lambdaQuery();
        wrapper.select(DeliverableVersion::getDeliverableId)
                .in(DeliverableVersion::getDeliverableId, deliverableIds)
                .eq(DeliverableVersion::getSubmitStatus, ProjectConstants.VERSION_ACCEPTED);
        return versionMapper.selectList(wrapper).stream()
                .map(DeliverableVersion::getDeliverableId)
                .distinct()
                .collect(Collectors.toList());
    }

    @Override
    public List<Long> listExitMissingDeliverableIds(Long projectId, Long phaseId)
    {
        LambdaQueryWrapper<ProjectDeliverable> dWrapper = Wrappers.lambdaQuery();
        dWrapper.eq(ProjectDeliverable::getProjectId, projectId)
                .eq(phaseId != null, ProjectDeliverable::getPhaseId, phaseId);
        List<ProjectDeliverable> deliverables = deliverableMapper.selectList(dWrapper);
        List<ProjectDeliverable> required = deliverables.stream()
                .filter(d -> Integer.valueOf(1).equals(d.getRequiredFlag())
                        && Integer.valueOf(1).equals(d.getAcceptRequired()))
                .collect(Collectors.toList());
        if (required.isEmpty())
        {
            return List.of();
        }
        Set<Long> acceptedIds = listDeliverableIdsWithAcceptedVersion(required.stream()
                .map(ProjectDeliverable::getId).collect(Collectors.toList())).stream()
                .collect(Collectors.toSet());
        return required.stream()
                // 存量兼容：版本行机制启用前（DDL 未执行/未建版本），有效交付状态视为满足
                .filter(d -> !acceptedIds.contains(d.getId())
                        && !ProjectConstants.DELIVERY_VALID.contains(d.getDeliveryStatus()))
                .map(ProjectDeliverable::getId)
                .collect(Collectors.toList());
    }

    /* ================= 内部方法 ================= */

    private void inspectSopReference(ProjectDeliverable deliverable, DeliverableVersion version)
    {
        if (!"SOP".equals(deliverable.getAuthorityModule()))
        {
            return;
        }
        SopReferenceReader.Result result = sopReferenceReader.inspect(
                parseLongQuietly(version.getAuthorityObjectId()), null);
        if (result != SopReferenceReader.Result.OK)
        {
            // 悬空登记=关联异常不阻断（§2.1 四级降级展示）
            log.warn("交付物版本 SOP 引用暂不可校验/悬空（登记关联异常，不阻断）：deliverableId={} "
                    + "authorityObjectId={} result={}", version.getDeliverableId(),
                    version.getAuthorityObjectId(), result);
        }
    }

    private static Long parseLongQuietly(String value)
    {
        try
        {
            return value == null ? null : Long.valueOf(value.trim());
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }

    private static String sourceTypeOf(ProjectDeliverable deliverable)
    {
        return StringUtils.hasText(deliverable.getSourceType())
                ? deliverable.getSourceType() : ProjectConstants.SOURCE_NATIVE;
    }

    private static void requireText(String value, String label)
    {
        if (!StringUtils.hasText(value))
        {
            throw new ServiceException(label + "不能为空");
        }
    }

    private static void rejectIfPresent(Object value, String message)
    {
        if (value != null)
        {
            throw new ServiceException(message);
        }
    }

    private static String appendNote(String remark, String note)
    {
        String base = StringUtils.hasText(remark) ? remark.trim() + "；" : "";
        String merged = base + note;
        return merged.length() <= 500 ? merged : merged.substring(0, 500);
    }

    private DeliverableVersion requireVersion(Long versionId)
    {
        DeliverableVersion version = versionMapper.selectById(versionId);
        if (version == null)
        {
            throw new ServiceException("交付物版本行不存在或已删除");
        }
        if (Integer.valueOf(1).equals(version.getFrozenFlag()))
        {
            throw new ServiceException("版本行已冻结（HANDOVER 后禁再变更），不能执行该动作");
        }
        return version;
    }

    private ProjectDeliverable requireDeliverable(Long deliverableId)
    {
        ProjectDeliverable deliverable = deliverableMapper.selectById(deliverableId);
        if (deliverable == null)
        {
            throw new ServiceException("交付物不存在或已删除");
        }
        return deliverable;
    }

    private void requireDeliverableEditable(Long deliverableId)
    {
        ProjectDeliverable deliverable = requireDeliverable(deliverableId);
        projectService.requireEditableProject(deliverable.getProjectId());
    }

    private void requireTransition(DeliverableVersion version, String target)
    {
        Set<String> allowed = TRANSITIONS.getOrDefault(version.getSubmitStatus(), Set.of());
        if (!allowed.contains(target))
        {
            throw new ServiceException("版本状态不允许从 " + version.getSubmitStatus()
                    + " 直接变更为 " + target + "（ACCEPTED 后当前性由主档派生，SUPERSEDED 不落库）");
        }
    }

    private boolean updateVersion(DeliverableVersion version, String action)
    {
        // ACCEPTED 行不可达此处（转换表封死）；ACCEPTED 后 content_hash 禁改（校验④）
        int rows = versionMapper.updateById(version);
        OptimisticLockUtils.checkUpdated(rows, "交付物版本" + action);
        return true;
    }
}
