package com.bory.gad.resource.usage.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceMaintenance;
import com.bory.gad.resource.usage.domain.ResourceMaintenanceLine;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceActionRequest;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceFinishRequest;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceLineRequest;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceLinesRequest;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceQuery;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceUpsertRequest;
import com.bory.gad.resource.usage.mapper.ResourceMaintenanceLineMapper;
import com.bory.gad.resource.usage.mapper.ResourceMaintenanceMapper;
import com.bory.gad.resource.usage.service.IResourceMaintenanceService;
import com.bory.gad.resource.usage.vo.ResourceMaintenanceLineVO;
import com.bory.gad.resource.usage.vo.ResourceMaintenanceVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 办公资源维护编排（gad_resource_maintenance / gad_resource_maintenance_line）。
 *
 * <p>流程：DRAFT → PLANNED → PROCESSING（开始时资源档案状态回写 MAINTENANCE）→ WAIT_ACCEPTANCE（必填维护结果）
 * → COMPLETED（验收人不得为制单人；资源处于 MAINTENANCE 时回写 AVAILABLE）；DRAFT/PLANNED/PROCESSING 可取消
 * （PROCESSING 取消时资源 MAINTENANCE 回写 AVAILABLE）；明细仅在 DRAFT/PLANNED 允许整体替换。
 * 资源若为 DRAFT/SCRAPPED/CLOSED 禁止维护。
 */
@Service
public class ResourceMaintenanceServiceImpl implements IResourceMaintenanceService {

    private static final String BIZ = ResourceMaintenanceTxService.BIZ;

    private final ResourceMaintenanceTxService txService;

    private final ResourceMaintenanceMapper maintenanceMapper;

    private final ResourceMaintenanceLineMapper lineMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceMaintenanceServiceImpl(ResourceMaintenanceTxService txService,
                                          ResourceMaintenanceMapper maintenanceMapper,
                                          ResourceMaintenanceLineMapper lineMapper,
                                          ResourceArchiveMapper archiveMapper,
                                          BusinessNumberGenerator numberGenerator,
                                          IdempotencyGuard idempotencyGuard,
                                          CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.maintenanceMapper = maintenanceMapper;
        this.lineMapper = lineMapper;
        this.archiveMapper = archiveMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ResourceMaintenanceVO> page(ResourceMaintenanceQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = UsageSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceMaintenance> page = new Page<>(pageNum, pageSize);
        String keyword = UsageSupport.trimToNull(query.getKeyword());
        var wrapper = Wrappers.<ResourceMaintenance>lambdaQuery()
                .eq(ResourceMaintenance::getCompanyId, companyId)
                .eq(query.getResourceId() != null, ResourceMaintenance::getResourceId, query.getResourceId())
                .eq(StringUtils.hasText(query.getStatus()), ResourceMaintenance::getStatus,
                        UsageSupport.upperOrNull(query.getStatus()))
                .eq(StringUtils.hasText(query.getMaintenanceType()),
                        ResourceMaintenance::getMaintenanceType,
                        UsageSupport.upperOrNull(query.getMaintenanceType()))
                .eq(StringUtils.hasText(query.getSourceType()), ResourceMaintenance::getSourceType,
                        UsageSupport.upperOrNull(query.getSourceType()))
                .like(keyword != null, ResourceMaintenance::getMaintenanceNo, keyword)
                .orderByDesc(ResourceMaintenance::getCreatedAt)
                .orderByDesc(ResourceMaintenance::getId);
        IPage<ResourceMaintenance> source = maintenanceMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ResourceMaintenanceVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(ResourceMaintenanceServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceMaintenanceVO detail(Long companyId, Long id) {
        ResourceMaintenance maintenance = requireAccessible(companyId, id, false);
        List<ResourceMaintenanceLine> lines = loadLines(maintenance.getId());
        ResourceMaintenanceVO vo = toVO(maintenance);
        vo.setLines(lines.stream().map(ResourceMaintenanceServiceImpl::toLineVO)
                .collect(Collectors.toList()));
        return vo;
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ResourceMaintenanceUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = UsageSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        ResourceMaintenance maintenance = buildFields(request);
        List<ResourceMaintenanceLine> lines = normalizeLines(request.getLines());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_CREATE,
                UsageSupport.str(companyId), headerFingerprint(maintenance), linesFingerprint(lines)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireMaintainableResource(companyId, maintenance.getResourceId());
        String maintenanceNo = numberGenerator.next(UsageConstants.NUMBER_MAINTENANCE, null);
        if (!StringUtils.hasText(maintenanceNo)) {
            throw new ServiceException("维护单号生成失败");
        }
        maintenance.setCompanyId(companyId);
        maintenance.setMaintenanceNo(maintenanceNo);
        maintenance.setCreatedBy(operator.getOperatorId());
        maintenance.setStatus(UsageConstants.MAINTENANCE_STATUS_DRAFT);
        return String.valueOf(txService.create(maintenance, lines, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ResourceMaintenanceUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long maintenanceId = ValueFormats.requireId(id, "维护单ID");
        Long companyId = UsageSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        ResourceMaintenance patch = buildFields(request);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_UPDATE,
                UsageSupport.str(maintenanceId), UsageSupport.str(companyId), headerFingerprint(patch)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceMaintenance current = requireAccessible(companyId, maintenanceId, true);
        if (!UsageConstants.MAINTENANCE_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿状态的维护任务允许修改，当前状态：" + current.getStatus());
        }
        requireMaintainableResource(companyId, patch.getResourceId());
        patch.setId(current.getId());
        txService.update(current, patch, operator, key, fingerprint);
    }

    @Override
    public void replaceLines(Long companyId, Long id, ResourceMaintenanceLinesRequest request,
                             String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        if (request.getLines() == null) {
            throw new ServiceException("维护项目明细不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long maintenanceId = ValueFormats.requireId(id, "维护单ID");
        List<ResourceMaintenanceLine> lines = normalizeLines(request.getLines());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_REPLACE_LINES,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(maintenanceId),
                linesFingerprint(lines)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceMaintenance current = requireAccessible(resolvedCompanyId, maintenanceId, true);
        if (!UsageConstants.MAINTENANCE_LINES_EDITABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("仅草稿或已计划状态的维护任务允许维护明细，当前状态："
                    + current.getStatus());
        }
        txService.replaceLines(current, lines, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void plan(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long maintenanceId = ValueFormats.requireId(id, "维护单ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_PLAN,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(maintenanceId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceMaintenance current = requireAccessible(resolvedCompanyId, maintenanceId, true);
        if (!UsageConstants.MAINTENANCE_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿状态的维护任务允许计划，当前状态：" + current.getStatus());
        }
        txService.plan(current, operator, key, fingerprint);
    }

    @Override
    public void start(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long maintenanceId = ValueFormats.requireId(id, "维护单ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_START,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(maintenanceId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceMaintenance current = requireAccessible(resolvedCompanyId, maintenanceId, true);
        if (!UsageConstants.MAINTENANCE_STATUS_PLANNED.equals(current.getStatus())) {
            throw new ServiceException("仅已计划状态的维护任务允许开始，当前状态：" + current.getStatus());
        }
        ResourceArchive resource = requireMaintainableResource(resolvedCompanyId, current.getResourceId());
        txService.start(current, resource, operator, key, fingerprint);
    }

    @Override
    public void finish(Long companyId, Long id, ResourceMaintenanceFinishRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long maintenanceId = ValueFormats.requireId(id, "维护单ID");
        String resultDescription = ValueFormats.requireText(request.getResultDescription(), "维护结果",
                UsageConstants.RESULT_DESC_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_FINISH,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(maintenanceId), resultDescription));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceMaintenance current = requireAccessible(resolvedCompanyId, maintenanceId, true);
        if (!UsageConstants.MAINTENANCE_STATUS_PROCESSING.equals(current.getStatus())) {
            throw new ServiceException("仅处理中状态的维护任务允许完成，当前状态：" + current.getStatus());
        }
        txService.finish(current, resultDescription, operator, key, fingerprint);
    }

    @Override
    public void accept(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long maintenanceId = ValueFormats.requireId(id, "维护单ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_ACCEPT,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(maintenanceId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceMaintenance current = requireAccessible(resolvedCompanyId, maintenanceId, true);
        if (!UsageConstants.MAINTENANCE_STATUS_WAIT_ACCEPTANCE.equals(current.getStatus())) {
            throw new ServiceException("仅待验收状态的维护任务允许验收，当前状态：" + current.getStatus());
        }
        if (current.getCreatedBy() != null
                && current.getCreatedBy().equals(operator.getOperatorId())) {
            throw new ServiceException("验收人不得为制单人");
        }
        txService.accept(current, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, ResourceMaintenanceActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long maintenanceId = ValueFormats.requireId(id, "维护单ID");
        String reason = ValueFormats.requireText(
                UsageSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                "取消原因", UsageConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, UsageConstants.ACTION_CANCEL,
                UsageSupport.str(resolvedCompanyId), UsageSupport.str(maintenanceId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceMaintenance current = requireAccessible(resolvedCompanyId, maintenanceId, true);
        if (!UsageConstants.MAINTENANCE_CANCELLABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("当前状态不允许取消维护任务：" + current.getStatus());
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 校验与装配

    private ResourceMaintenance requireAccessible(Long companyId, Long id, boolean write) {
        Long resolvedCompanyId = UsageSupport.requireCompany(companyId);
        Long maintenanceId = ValueFormats.requireId(id, "维护单ID");
        ResourceMaintenance maintenance = maintenanceMapper.selectById(maintenanceId);
        if (maintenance == null || !resolvedCompanyId.equals(maintenance.getCompanyId())) {
            throw new ServiceException("维护任务不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return maintenance;
    }

    private ResourceArchive requireMaintainableResource(Long companyId, Long resourceId) {
        Long resolvedResourceId = ValueFormats.requireId(resourceId, "维护资源ID");
        ResourceArchive resource = archiveMapper.selectById(resolvedResourceId);
        if (resource == null || !companyId.equals(resource.getCompanyId())) {
            throw new ServiceException("维护资源不存在或无权访问");
        }
        if (UsageConstants.RESOURCE_BLOCKED_STATUSES.contains(resource.getStatus())) {
            throw new ServiceException("资源当前状态不允许维护：" + resource.getStatus());
        }
        return resource;
    }

    private List<ResourceMaintenanceLine> loadLines(Long maintenanceId) {
        List<ResourceMaintenanceLine> lines = lineMapper.selectList(
                Wrappers.<ResourceMaintenanceLine>lambdaQuery()
                        .eq(ResourceMaintenanceLine::getMaintenanceId, maintenanceId)
                        .orderByAsc(ResourceMaintenanceLine::getLineNo)
                        .orderByAsc(ResourceMaintenanceLine::getId));
        return lines == null ? new ArrayList<>() : lines;
    }

    private static ResourceMaintenance buildFields(ResourceMaintenanceUpsertRequest request) {
        Long resourceId = ValueFormats.requireId(request.getResourceId(), "维护资源ID");
        String maintenanceType = UsageSupport.normalizeRequired(request.getMaintenanceType(),
                UsageConstants.MAINTENANCE_TYPES, "维护类型");
        String sourceType = UsageSupport.normalizeRequired(request.getSourceType(),
                UsageConstants.MAINTENANCE_SOURCE_TYPES, "来源类型");
        LocalDateTime planStartAt = request.getPlanStartAt();
        LocalDateTime planEndAt = request.getPlanEndAt();
        if (planStartAt != null && planEndAt != null && !planStartAt.isBefore(planEndAt)) {
            throw new ServiceException("计划结束时间必须晚于计划开始时间");
        }
        UsageSupport.checkOptionalId(request.getProviderId(), "行政服务商ID");
        UsageSupport.checkOptionalId(request.getResponsibleId(), "责任人ID");
        String maintenanceContent = ValueFormats.trimToNull(request.getMaintenanceContent(),
                UsageConstants.DESCRIPTION_MAX_LEN, "维护内容");
        String resultDescription = ValueFormats.trimToNull(request.getResultDescription(),
                UsageConstants.RESULT_DESC_MAX_LEN, "维护结果");
        BigDecimal costAmount = request.getCostAmount() == null
                ? null : ValueFormats.requireNotNegative(request.getCostAmount(), "维护费用");
        String currencyCode = ValueFormats.trimToNull(request.getCurrencyCode(),
                UsageConstants.CURRENCY_MAX_LEN, "币种");
        ResourceMaintenance maintenance = new ResourceMaintenance();
        maintenance.setResourceId(resourceId);
        maintenance.setMaintenanceType(maintenanceType);
        maintenance.setSourceType(sourceType);
        maintenance.setPlanStartAt(planStartAt);
        maintenance.setPlanEndAt(planEndAt);
        maintenance.setProviderId(request.getProviderId());
        maintenance.setResponsibleId(request.getResponsibleId());
        maintenance.setMaintenanceContent(maintenanceContent);
        maintenance.setResultDescription(resultDescription);
        maintenance.setCostAmount(costAmount);
        maintenance.setCurrencyCode(currencyCode);
        maintenance.setRuleVersion(request.getRuleVersion());
        return maintenance;
    }

    private static List<ResourceMaintenanceLine> normalizeLines(
            List<ResourceMaintenanceLineRequest> requests) {
        List<ResourceMaintenanceLine> lines = new ArrayList<>();
        if (requests == null) {
            return lines;
        }
        int index = 0;
        for (ResourceMaintenanceLineRequest request : requests) {
            index++;
            if (request == null) {
                throw new ServiceException("维护项目明细不能为空");
            }
            String itemCode = ValueFormats.requireText(request.getItemCode(), "维护项目编码",
                    UsageConstants.ITEM_CODE_MAX_LEN);
            String itemName = ValueFormats.requireText(request.getItemName(), "维护项目名称",
                    UsageConstants.ITEM_NAME_MAX_LEN);
            String standardDesc = ValueFormats.trimToNull(request.getStandardDesc(),
                    UsageConstants.STANDARD_DESC_MAX_LEN, "标准要求");
            String resultDesc = ValueFormats.trimToNull(request.getResultDesc(),
                    UsageConstants.ITEM_RESULT_DESC_MAX_LEN, "实际结果");
            String resultStatus = UsageSupport.normalizeOptional(request.getResultStatus(),
                    UsageConstants.MAINTENANCE_LINE_RESULT_STATUSES, "项目结果", null);
            BigDecimal costAmount = request.getCostAmount() == null
                    ? null : ValueFormats.requireNotNegative(request.getCostAmount(), "项目费用");
            String remark = ValueFormats.trimToNull(request.getRemark(), UsageConstants.REMARK_MAX_LEN,
                    "明细备注");
            ResourceMaintenanceLine line = new ResourceMaintenanceLine();
            line.setLineNo(index);
            line.setItemCode(itemCode);
            line.setItemName(itemName);
            line.setStandardDesc(standardDesc);
            line.setResultDesc(resultDesc);
            line.setResultStatus(resultStatus);
            line.setCostAmount(costAmount);
            line.setRemark(remark);
            lines.add(line);
        }
        return lines;
    }

    private static String headerFingerprint(ResourceMaintenance maintenance) {
        return UsageSupport.listFingerprint(Arrays.asList(
                UsageSupport.str(maintenance.getResourceId()),
                maintenance.getMaintenanceType(),
                maintenance.getSourceType(),
                UsageSupport.str(maintenance.getPlanStartAt()),
                UsageSupport.str(maintenance.getPlanEndAt()),
                UsageSupport.str(maintenance.getProviderId()),
                UsageSupport.str(maintenance.getResponsibleId()),
                UsageSupport.str(maintenance.getMaintenanceContent()),
                UsageSupport.str(maintenance.getResultDescription()),
                UsageSupport.str(maintenance.getCostAmount()),
                UsageSupport.str(maintenance.getCurrencyCode()),
                UsageSupport.str(maintenance.getRuleVersion())));
    }

    private static String linesFingerprint(List<ResourceMaintenanceLine> lines) {
        if (lines == null) {
            return "NULL";
        }
        List<String> parts = new ArrayList<>();
        for (ResourceMaintenanceLine line : lines) {
            parts.add(line.getLineNo() + "|" + line.getItemCode() + "|" + line.getItemName() + "|"
                    + UsageSupport.str(line.getStandardDesc()) + "|" + UsageSupport.str(line.getResultDesc())
                    + "|" + UsageSupport.str(line.getResultStatus()) + "|"
                    + UsageSupport.str(line.getCostAmount()) + "|" + UsageSupport.str(line.getRemark()));
        }
        return UsageSupport.listFingerprint(parts);
    }

    private static ResourceMaintenanceVO toVO(ResourceMaintenance maintenance) {
        ResourceMaintenanceVO vo = new ResourceMaintenanceVO();
        vo.setId(ValueFormats.id(maintenance.getId()));
        vo.setCompanyId(ValueFormats.id(maintenance.getCompanyId()));
        vo.setMaintenanceNo(maintenance.getMaintenanceNo());
        vo.setResourceId(ValueFormats.id(maintenance.getResourceId()));
        vo.setMaintenanceType(maintenance.getMaintenanceType());
        vo.setSourceType(maintenance.getSourceType());
        vo.setPlanStartAt(ValueFormats.dateTime(maintenance.getPlanStartAt()));
        vo.setPlanEndAt(ValueFormats.dateTime(maintenance.getPlanEndAt()));
        vo.setActualStartAt(ValueFormats.dateTime(maintenance.getActualStartAt()));
        vo.setActualEndAt(ValueFormats.dateTime(maintenance.getActualEndAt()));
        vo.setProviderId(ValueFormats.id(maintenance.getProviderId()));
        vo.setResponsibleId(ValueFormats.id(maintenance.getResponsibleId()));
        vo.setMaintenanceContent(maintenance.getMaintenanceContent());
        vo.setResultDescription(maintenance.getResultDescription());
        vo.setCostAmount(ValueFormats.decimal(maintenance.getCostAmount()));
        vo.setCurrencyCode(maintenance.getCurrencyCode());
        vo.setStatus(maintenance.getStatus());
        vo.setAcceptedBy(ValueFormats.id(maintenance.getAcceptedBy()));
        vo.setAcceptedAt(ValueFormats.dateTime(maintenance.getAcceptedAt()));
        vo.setRuleVersion(maintenance.getRuleVersion());
        vo.setCreatedBy(ValueFormats.id(maintenance.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(maintenance.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(maintenance.getUpdatedAt()));
        return vo;
    }

    private static ResourceMaintenanceLineVO toLineVO(ResourceMaintenanceLine line) {
        ResourceMaintenanceLineVO vo = new ResourceMaintenanceLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setMaintenanceId(ValueFormats.id(line.getMaintenanceId()));
        vo.setLineNo(line.getLineNo());
        vo.setItemCode(line.getItemCode());
        vo.setItemName(line.getItemName());
        vo.setStandardDesc(line.getStandardDesc());
        vo.setResultDesc(line.getResultDesc());
        vo.setResultStatus(line.getResultStatus());
        vo.setCostAmount(ValueFormats.decimal(line.getCostAmount()));
        vo.setRemark(line.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(line.getCreatedAt()));
        return vo;
    }
}
