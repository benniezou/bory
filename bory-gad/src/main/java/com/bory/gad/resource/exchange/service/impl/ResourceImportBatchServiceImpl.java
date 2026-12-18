package com.bory.gad.resource.exchange.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceBatch;
import com.bory.gad.resource.archive.domain.ResourceStatusHistory;
import com.bory.gad.resource.archive.domain.ResourceVersion;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.category.constants.ResourceCategoryConstants;
import com.bory.gad.resource.category.domain.ResourceCategory;
import com.bory.gad.resource.category.mapper.ResourceCategoryMapper;
import com.bory.gad.resource.exchange.constants.ExchangeConstants;
import com.bory.gad.resource.exchange.domain.ResourceImportBatch;
import com.bory.gad.resource.exchange.domain.ResourceImportLine;
import com.bory.gad.resource.exchange.dto.ResourceImportBatchCreateRequest;
import com.bory.gad.resource.exchange.dto.ResourceImportBatchQuery;
import com.bory.gad.resource.exchange.dto.ResourceImportCancelRequest;
import com.bory.gad.resource.exchange.dto.ResourceImportLineRequest;
import com.bory.gad.resource.exchange.dto.ResourceImportLinesRequest;
import com.bory.gad.resource.exchange.mapper.ResourceImportBatchMapper;
import com.bory.gad.resource.exchange.mapper.ResourceImportLineMapper;
import com.bory.gad.resource.exchange.service.IResourceImportBatchService;
import com.bory.gad.resource.exchange.vo.ResourceImportBatchDetailVO;
import com.bory.gad.resource.exchange.vo.ResourceImportBatchVO;
import com.bory.gad.resource.exchange.vo.ResourceImportLineVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 办公资源导入批次服务：批次创建/明细替换、逐行预检（标准化/分类校验/重复检测）与人工确认建档。
 */
@Service
public class ResourceImportBatchServiceImpl implements IResourceImportBatchService {

    private static final Logger log = LoggerFactory.getLogger(ResourceImportBatchServiceImpl.class);

    private static final String BIZ = ExchangeConstants.BIZ_IMPORT;

    private static final int ERROR_MESSAGE_MAX_LEN = ExchangeConstants.ERROR_MESSAGE_MAX_LEN;

    private final ResourceImportBatchTxService txService;

    private final ResourceImportBatchMapper batchMapper;

    private final ResourceImportLineMapper lineMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final ResourceCategoryMapper categoryMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceImportBatchServiceImpl(ResourceImportBatchTxService txService,
                                         ResourceImportBatchMapper batchMapper,
                                         ResourceImportLineMapper lineMapper,
                                         ResourceArchiveMapper archiveMapper,
                                         ResourceCategoryMapper categoryMapper,
                                         BusinessNumberGenerator numberGenerator,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.batchMapper = batchMapper;
        this.lineMapper = lineMapper;
        this.archiveMapper = archiveMapper;
        this.categoryMapper = categoryMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ResourceImportBatchVO> page(ResourceImportBatchQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExchangeSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceImportBatch> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ResourceImportBatch>lambdaQuery()
                .eq(ResourceImportBatch::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getImportType()), ResourceImportBatch::getImportType,
                        ExchangeSupport.upperOrNull(query.getImportType()))
                .eq(StringUtils.hasText(query.getStatus()), ResourceImportBatch::getStatus,
                        ExchangeSupport.upperOrNull(query.getStatus()))
                .orderByDesc(ResourceImportBatch::getCreatedAt)
                .orderByDesc(ResourceImportBatch::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(ResourceImportBatch::getBatchNo, kw)
                    .or().like(ResourceImportBatch::getFileName, kw));
        }
        IPage<ResourceImportBatch> source = batchMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ResourceImportBatchVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceImportBatchDetailVO detail(Long companyId, Long id) {
        ResourceImportBatch batch = requireAccessible(companyId, id, false);
        ResourceImportBatchDetailVO vo = new ResourceImportBatchDetailVO();
        fillVO(vo, batch);
        List<ResourceImportLine> lines = loadLines(batch.getId());
        vo.setLines(lines.stream().map(this::toLineVO).collect(Collectors.toList()));
        return vo;
    }

    // ------------------------------------------------------------ 创建 / 明细替换

    @Override
    public String create(ResourceImportBatchCreateRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExchangeSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String importType = ExchangeSupport.normalizeRequired(request.getImportType(),
                ExchangeConstants.IMPORT_TYPES, "导入类型");
        String fileName = ValueFormats.requireText(request.getFileName(), "原始文件名",
                ExchangeConstants.FILE_NAME_MAX_LEN);
        ExchangeSupport.checkOptionalId(request.getFileRelationId(), "文件附件关系ID");
        String fileHash = ValueFormats.trimToNull(request.getFileHash(),
                ExchangeConstants.FILE_HASH_MAX_LEN, "文件摘要");
        List<ResourceImportLine> lines = normalizeLines(request.getLines());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ExchangeConstants.ACTION_CREATE,
                ExchangeSupport.str(companyId), importType, fileName,
                ExchangeSupport.str(request.getFileRelationId()), fileHash, linesFingerprint(lines)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        String batchNo = numberGenerator.next(ExchangeConstants.NUMBER_IMPORT, null);
        if (!StringUtils.hasText(batchNo)) {
            throw new ServiceException("导入批次号生成失败");
        }
        ResourceImportBatch batch = new ResourceImportBatch();
        batch.setCompanyId(companyId);
        batch.setBatchNo(batchNo);
        batch.setImportType(importType);
        batch.setFileName(fileName);
        batch.setFileRelationId(request.getFileRelationId());
        batch.setFileHash(fileHash);
        batch.setStatus(ExchangeConstants.IMPORT_STATUS_UPLOADED);
        batch.setOperatorId(operator.getOperatorId());
        return String.valueOf(txService.create(batch, lines, operator, key, fingerprint));
    }

    @Override
    public void replaceLines(Long companyId, Long id, ResourceImportLinesRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExchangeSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long batchId = ValueFormats.requireId(id, "导入批次ID");
        List<ResourceImportLine> lines = normalizeLines(request.getLines());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ExchangeConstants.ACTION_REPLACE_LINES,
                ExchangeSupport.str(resolvedCompanyId), ExchangeSupport.str(batchId), linesFingerprint(lines)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceImportBatch current = requireAccessible(resolvedCompanyId, batchId, true);
        if (!ExchangeConstants.IMPORT_LINES_EDITABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("仅上传或预检异常状态的导入批次允许维护明细，当前状态：" + current.getStatus());
        }
        txService.replaceLines(current, lines, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 预检

    @Override
    public void precheck(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExchangeSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long batchId = ValueFormats.requireId(id, "导入批次ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ExchangeConstants.ACTION_PRECHECK,
                ExchangeSupport.str(resolvedCompanyId), ExchangeSupport.str(batchId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceImportBatch current = requireAccessible(resolvedCompanyId, batchId, true);
        if (!ExchangeConstants.IMPORT_PRECHECKABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("仅上传或预检异常状态的导入批次允许预检，当前状态：" + current.getStatus());
        }
        List<ResourceImportLine> lines = loadLines(batchId);
        Set<String> seenSerials = new HashSet<>();
        int validRows = 0;
        int errorRows = 0;
        for (ResourceImportLine line : lines) {
            String source = StringUtils.hasText(line.getNormalizedData())
                    ? line.getNormalizedData() : line.getRawData();
            ParsedResource fields;
            try {
                Map<String, Object> data = ExchangeSupport.parseJsonObject(source, "导入数据");
                fields = parseFields(data, current);
                requireActiveCategory(current.getCompanyId(), fields.categoryId);
            } catch (ServiceException ex) {
                log.warn("资源导入预检明细校验失败: companyId={}, batchId={}, lineId={}",
                        current.getCompanyId(), batchId, line.getId(), ex);
                markInvalid(line, ex.getMessage());
                errorRows++;
                continue;
            }
            if (fields.serialNo != null) {
                ResourceArchive existing = findExistingBySerial(current.getCompanyId(), fields.serialNo);
                if (existing != null) {
                    markDuplicate(line, existing.getId());
                    errorRows++;
                    continue;
                }
                if (!seenSerials.add(fields.serialNo)) {
                    markDuplicate(line, null);
                    errorRows++;
                    continue;
                }
            }
            line.setStatus(ExchangeConstants.LINE_STATUS_VALID);
            line.setNormalizedData(canonicalJson(fields));
            line.setErrorMessage(null);
            line.setValidationResult(ExchangeSupport.toJson(validResult()));
            line.setDuplicateResourceId(null);
            validRows++;
        }
        String targetStatus = errorRows == 0 && validRows > 0
                ? ExchangeConstants.IMPORT_STATUS_READY : ExchangeConstants.IMPORT_STATUS_ERROR;
        txService.precheck(current, lines, validRows, errorRows, targetStatus, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 确认导入

    @Override
    public void confirm(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExchangeSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long batchId = ValueFormats.requireId(id, "导入批次ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ExchangeConstants.ACTION_CONFIRM,
                ExchangeSupport.str(resolvedCompanyId), ExchangeSupport.str(batchId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceImportBatch current = requireAccessible(resolvedCompanyId, batchId, true);
        if (!ExchangeConstants.IMPORT_STATUS_READY.equals(current.getStatus())) {
            throw new ServiceException("仅预检就绪状态的导入批次允许确认导入，当前状态：" + current.getStatus());
        }
        List<ResourceImportLine> lines = loadLines(batchId);
        List<ResourceImportBatchTxService.ConfirmItem> items = new ArrayList<>();
        for (ResourceImportLine line : lines) {
            if (!ExchangeConstants.LINE_STATUS_VALID.equals(line.getStatus())) {
                continue;
            }
            Map<String, Object> data = ExchangeSupport.parseJsonObject(line.getNormalizedData(), "标准化数据");
            ParsedResource fields = parseFields(data, current);
            String resourceCode = numberGenerator.next(ExchangeConstants.NUMBER_RESOURCE, null);
            if (!StringUtils.hasText(resourceCode)) {
                throw new ServiceException("资源编码生成失败");
            }
            LocalDateTime now = LocalDateTime.now();
            ResourceArchive resource = new ResourceArchive();
            resource.setCompanyId(resolvedCompanyId);
            resource.setCategoryId(fields.categoryId);
            resource.setResourceCode(resourceCode);
            resource.setResourceName(fields.resourceName);
            resource.setManagementMode(fields.managementMode);
            resource.setBrand(fields.brand);
            resource.setModel(fields.model);
            resource.setSpecification(fields.specification);
            resource.setSerialNo(fields.serialNo);
            resource.setAcquisitionType(fields.acquisitionType);
            resource.setQuantity(fields.quantity);
            resource.setUnitCode(fields.unitCode);
            resource.setStatus(ResourceArchiveConstants.STATUS_AVAILABLE);
            resource.setOwnershipStatus(ResourceArchiveConstants.OWNERSHIP_STATUS_UNASSIGNED);
            resource.setManagerDeptId(fields.managerDeptId);
            resource.setDescription(fields.description);
            resource.setVersionNo(1);
            resource.setCreatedBy(operator.getOperatorId());
            resource.setUpdatedBy(operator.getOperatorId());
            resource.setCreatedAt(now);
            resource.setUpdatedAt(now);
            ResourceVersion version = new ResourceVersion();
            version.setVersionNo(1);
            version.setBeforeSnapshot(null);
            version.setChangeType(ResourceArchiveConstants.CHANGE_TYPE_CREATE);
            version.setChangeReason(ExchangeConstants.IMPORT_REASON);
            version.setAfterSnapshot(ExchangeSupport.resourceSnapshot(resource));
            version.setSubmitterId(operator.getOperatorId());
            version.setSubmittedAt(now);
            version.setEffectiveAt(now);
            ResourceStatusHistory history = new ResourceStatusHistory();
            history.setBeforeStatus(null);
            history.setAfterStatus(ResourceArchiveConstants.STATUS_AVAILABLE);
            history.setChangeReason(ExchangeConstants.IMPORT_REASON);
            history.setSourceType(ExchangeConstants.SOURCE_TYPE_IMPORT);
            history.setOperatorId(operator.getOperatorId());
            history.setOperatedAt(now);
            ResourceBatch resourceBatch = null;
            if (ResourceArchiveConstants.MODE_BATCH.equals(fields.managementMode)) {
                resourceBatch = ExchangeSupport.initialBatch(resourceCode, fields.quantity, fields.unitCode);
            }
            items.add(new ResourceImportBatchTxService.ConfirmItem(
                    line, resource, version, history, resourceBatch));
        }
        if (items.isEmpty()) {
            throw new ServiceException("导入批次没有有效明细");
        }
        txService.confirm(current, items, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 取消

    @Override
    public void cancel(Long companyId, Long id, ResourceImportCancelRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExchangeSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long batchId = ValueFormats.requireId(id, "导入批次ID");
        String rawReason = request == null ? null
                : ExchangeSupport.firstNonBlank(request.getReason(), request.getChangeReason());
        String reason = ValueFormats.trimToNull(rawReason, ExchangeConstants.REASON_MAX_LEN, "取消原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ExchangeConstants.ACTION_CANCEL,
                ExchangeSupport.str(resolvedCompanyId), ExchangeSupport.str(batchId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceImportBatch current = requireAccessible(resolvedCompanyId, batchId, true);
        if (!ExchangeConstants.IMPORT_CANCELLABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("当前状态不允许取消导入批次：" + current.getStatus());
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 校验与装配

    private ResourceImportBatch requireAccessible(Long companyId, Long id, boolean write) {
        Long resolvedCompanyId = ExchangeSupport.requireCompany(companyId);
        Long batchId = ValueFormats.requireId(id, "导入批次ID");
        ResourceImportBatch batch = batchMapper.selectById(batchId);
        if (batch == null || !resolvedCompanyId.equals(batch.getCompanyId())) {
            throw new ServiceException("导入批次不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return batch;
    }

    private List<ResourceImportLine> loadLines(Long batchId) {
        List<ResourceImportLine> lines = lineMapper.selectList(Wrappers.<ResourceImportLine>lambdaQuery()
                .eq(ResourceImportLine::getBatchId, batchId)
                .orderByAsc(ResourceImportLine::getRowNo)
                .orderByAsc(ResourceImportLine::getId));
        return lines == null ? new ArrayList<>() : lines;
    }

    private List<ResourceImportLine> normalizeLines(List<ResourceImportLineRequest> requests) {
        List<ResourceImportLine> result = new ArrayList<>();
        if (requests == null) {
            return result;
        }
        Set<Integer> rowNos = new HashSet<>();
        Set<String> idempotencyKeys = new HashSet<>();
        for (ResourceImportLineRequest request : requests) {
            if (request == null) {
                throw new ServiceException("导入明细不能为空");
            }
            Integer rowNo = request.getRowNo();
            if (rowNo == null) {
                throw new ServiceException("Excel行号不能为空");
            }
            if (rowNo <= 0) {
                throw new ServiceException("Excel行号必须大于 0");
            }
            if (!rowNos.add(rowNo)) {
                throw new ServiceException("导入明细行号重复：" + rowNo);
            }
            String lineKey = ValueFormats.requireText(request.getIdempotencyKey(), "明细幂等标识",
                    ExchangeConstants.LINE_KEY_MAX_LEN);
            if (!idempotencyKeys.add(lineKey)) {
                throw new ServiceException("导入明细幂等标识重复：" + lineKey);
            }
            String originalRecordKey = ValueFormats.trimToNull(request.getOriginalRecordKey(),
                    ExchangeConstants.ORIGINAL_RECORD_KEY_MAX_LEN, "原系统记录标识");
            String rawData = ExchangeSupport.requireJson(request.getRawData(), "原始导入数据");
            String normalizedData = ExchangeSupport.normalizeJsonOrNull(request.getNormalizedData(), "标准化数据");
            String validationResult = ExchangeSupport.normalizeJsonOrNull(request.getValidationResult(), "校验结果");
            String errorMessage = ExchangeSupport.trimToNull(request.getErrorMessage());
            ResourceImportLine line = new ResourceImportLine();
            line.setRowNo(rowNo);
            line.setIdempotencyKey(lineKey);
            line.setOriginalRecordKey(originalRecordKey);
            line.setRawData(rawData);
            line.setNormalizedData(normalizedData);
            line.setValidationResult(validationResult);
            line.setErrorMessage(errorMessage);
            line.setStatus(ExchangeConstants.LINE_STATUS_PENDING);
            result.add(line);
        }
        return result;
    }

    private ParsedResource parseFields(Map<String, Object> data, ResourceImportBatch batch) {
        String resourceName = ExchangeSupport.mapText(data, "resourceName", "资源名称");
        if (!StringUtils.hasText(resourceName)) {
            throw new ServiceException("资源名称不能为空");
        }
        resourceName = ValueFormats.requireText(resourceName, "资源名称",
                ResourceArchiveConstants.NAME_MAX_LEN);
        Long categoryId = ExchangeSupport.mapLong(data, "categoryId", "资源分类ID");
        if (categoryId == null || categoryId <= 0L) {
            throw new ServiceException("资源分类ID不能为空");
        }
        String managementMode = ExchangeSupport.upperOrNull(
                ExchangeSupport.mapText(data, "managementMode", "管理形态"));
        if (managementMode == null) {
            managementMode = batch.getImportType();
        }
        if (!ResourceArchiveConstants.MANAGEMENT_MODES.contains(managementMode)) {
            throw new ServiceException("管理形态不正确：" + managementMode);
        }
        BigDecimal rawQuantity = ExchangeSupport.mapDecimal(data, "quantity", "资源数量");
        BigDecimal quantity;
        if (ResourceArchiveConstants.MODE_INDIVIDUAL.equals(managementMode)) {
            quantity = BigDecimal.ONE;
        } else if (ResourceArchiveConstants.MODE_BATCH.equals(managementMode)) {
            if (rawQuantity == null) {
                throw new ServiceException("批量资源数量不能为空");
            }
            quantity = ValueFormats.requirePositive(rawQuantity, "资源数量");
        } else {
            quantity = rawQuantity == null ? BigDecimal.ONE
                    : ValueFormats.requirePositive(rawQuantity, "资源数量");
        }
        String acquisitionType = ExchangeSupport.normalizeOptional(
                ExchangeSupport.mapText(data, "acquisitionType", "取得方式"),
                ResourceArchiveConstants.ACQUISITION_TYPES, "取得方式",
                ResourceArchiveConstants.DEFAULT_ACQUISITION_TYPE);
        Long managerDeptId = ExchangeSupport.mapLong(data, "managerDeptId", "管理责任部门ID");
        if (managerDeptId == null || managerDeptId <= 0L) {
            throw new ServiceException("管理责任部门ID不能为空");
        }
        ParsedResource parsed = new ParsedResource();
        parsed.resourceName = resourceName;
        parsed.categoryId = categoryId;
        parsed.managementMode = managementMode;
        parsed.quantity = quantity;
        parsed.acquisitionType = acquisitionType;
        parsed.managerDeptId = managerDeptId;
        parsed.unitCode = ValueFormats.trimToNull(ExchangeSupport.mapText(data, "unitCode", "数量单位"),
                ResourceArchiveConstants.UNIT_MAX_LEN, "数量单位");
        parsed.brand = ValueFormats.trimToNull(ExchangeSupport.mapText(data, "brand", "品牌"),
                ResourceArchiveConstants.BRAND_MAX_LEN, "品牌");
        parsed.model = ValueFormats.trimToNull(ExchangeSupport.mapText(data, "model", "型号"),
                ResourceArchiveConstants.MODEL_MAX_LEN, "型号");
        parsed.specification = ValueFormats.trimToNull(ExchangeSupport.mapText(data, "specification", "规格"),
                ResourceArchiveConstants.SPECIFICATION_MAX_LEN, "规格");
        parsed.serialNo = ValueFormats.trimToNull(ExchangeSupport.mapText(data, "serialNo", "出厂序列号"),
                ResourceArchiveConstants.SERIAL_MAX_LEN, "出厂序列号");
        parsed.description = ValueFormats.trimToNull(ExchangeSupport.mapText(data, "description", "资源说明"),
                ResourceArchiveConstants.DESCRIPTION_MAX_LEN, "资源说明");
        return parsed;
    }

    private void requireActiveCategory(Long companyId, Long categoryId) {
        ResourceCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new ServiceException("资源分类不存在或无权访问");
        }
        Long categoryCompanyId = category.getCompanyId();
        boolean sharedScope = ResourceCategoryConstants.SCOPE_GROUP.equals(category.getScopeType());
        if (categoryCompanyId != null && !categoryCompanyId.equals(companyId) && !sharedScope) {
            throw new ServiceException("资源分类不存在或无权访问");
        }
        if (!ResourceCategoryConstants.STATUS_ACTIVE.equals(category.getStatus())) {
            throw new ServiceException("资源分类未启用");
        }
    }

    private ResourceArchive findExistingBySerial(Long companyId, String serialNo) {
        List<ResourceArchive> existing = archiveMapper.selectList(Wrappers.<ResourceArchive>lambdaQuery()
                .eq(ResourceArchive::getCompanyId, companyId)
                .eq(ResourceArchive::getSerialNo, serialNo)
                .orderByAsc(ResourceArchive::getId));
        if (existing == null || existing.isEmpty()) {
            return null;
        }
        return existing.get(0);
    }

    private void markInvalid(ResourceImportLine line, String message) {
        String error = ExchangeSupport.truncate(message, ERROR_MESSAGE_MAX_LEN);
        line.setStatus(ExchangeConstants.LINE_STATUS_INVALID);
        line.setNormalizedData(null);
        line.setErrorMessage(error);
        Map<String, Object> validation = new LinkedHashMap<>();
        validation.put("valid", false);
        validation.put("message", error);
        line.setValidationResult(ExchangeSupport.toJson(validation));
        line.setDuplicateResourceId(null);
    }

    private void markDuplicate(ResourceImportLine line, Long duplicateResourceId) {
        line.setStatus(ExchangeConstants.LINE_STATUS_DUPLICATE);
        line.setNormalizedData(null);
        line.setErrorMessage(ExchangeConstants.DUPLICATE_MESSAGE);
        Map<String, Object> validation = new LinkedHashMap<>();
        validation.put("valid", false);
        validation.put("message", ExchangeConstants.DUPLICATE_MESSAGE);
        line.setValidationResult(ExchangeSupport.toJson(validation));
        line.setDuplicateResourceId(duplicateResourceId);
    }

    private static Map<String, Object> validResult() {
        Map<String, Object> validation = new LinkedHashMap<>();
        validation.put("valid", true);
        return validation;
    }

    private static String canonicalJson(ParsedResource fields) {
        Map<String, Object> canonical = new LinkedHashMap<>();
        canonical.put("resourceName", fields.resourceName);
        canonical.put("categoryId", fields.categoryId);
        canonical.put("managementMode", fields.managementMode);
        canonical.put("quantity", ValueFormats.decimal(fields.quantity));
        canonical.put("acquisitionType", fields.acquisitionType);
        canonical.put("managerDeptId", fields.managerDeptId);
        ExchangeSupport.putIfPresent(canonical, "unitCode", fields.unitCode);
        ExchangeSupport.putIfPresent(canonical, "brand", fields.brand);
        ExchangeSupport.putIfPresent(canonical, "model", fields.model);
        ExchangeSupport.putIfPresent(canonical, "specification", fields.specification);
        ExchangeSupport.putIfPresent(canonical, "serialNo", fields.serialNo);
        ExchangeSupport.putIfPresent(canonical, "description", fields.description);
        return ExchangeSupport.toJson(canonical);
    }

    private static String linesFingerprint(List<ResourceImportLine> lines) {
        List<String> items = new ArrayList<>();
        if (lines != null) {
            for (ResourceImportLine line : lines) {
                items.add(String.join("|",
                        ExchangeSupport.str(line.getRowNo()),
                        ExchangeSupport.str(line.getIdempotencyKey()),
                        ExchangeSupport.str(line.getOriginalRecordKey()),
                        ExchangeSupport.str(line.getRawData()),
                        ExchangeSupport.str(line.getNormalizedData()),
                        ExchangeSupport.str(line.getValidationResult()),
                        ExchangeSupport.str(line.getErrorMessage())));
            }
        }
        return ExchangeSupport.listFingerprint(items);
    }

    private ResourceImportBatchVO toVO(ResourceImportBatch batch) {
        ResourceImportBatchVO vo = new ResourceImportBatchVO();
        fillVO(vo, batch);
        return vo;
    }

    private static void fillVO(ResourceImportBatchVO vo, ResourceImportBatch batch) {
        vo.setId(ValueFormats.id(batch.getId()));
        vo.setCompanyId(ValueFormats.id(batch.getCompanyId()));
        vo.setBatchNo(batch.getBatchNo());
        vo.setImportType(batch.getImportType());
        vo.setFileName(batch.getFileName());
        vo.setFileRelationId(ValueFormats.id(batch.getFileRelationId()));
        vo.setFileHash(batch.getFileHash());
        vo.setTotalRows(batch.getTotalRows());
        vo.setValidRows(batch.getValidRows());
        vo.setErrorRows(batch.getErrorRows());
        vo.setSuccessRows(batch.getSuccessRows());
        vo.setStatus(batch.getStatus());
        vo.setPrecheckAt(ValueFormats.dateTime(batch.getPrecheckAt()));
        vo.setConfirmedBy(ValueFormats.id(batch.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(batch.getConfirmedAt()));
        vo.setCompletedAt(ValueFormats.dateTime(batch.getCompletedAt()));
        vo.setOperatorId(ValueFormats.id(batch.getOperatorId()));
        vo.setErrorReportFileId(ValueFormats.id(batch.getErrorReportFileId()));
        vo.setReconciliationResult(batch.getReconciliationResult());
        vo.setCreatedAt(ValueFormats.dateTime(batch.getCreatedAt()));
    }

    private ResourceImportLineVO toLineVO(ResourceImportLine line) {
        ResourceImportLineVO vo = new ResourceImportLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setBatchId(ValueFormats.id(line.getBatchId()));
        vo.setRowNo(line.getRowNo());
        vo.setIdempotencyKey(line.getIdempotencyKey());
        vo.setOriginalRecordKey(line.getOriginalRecordKey());
        vo.setRawData(line.getRawData());
        vo.setNormalizedData(line.getNormalizedData());
        vo.setValidationResult(line.getValidationResult());
        vo.setErrorMessage(line.getErrorMessage());
        vo.setDuplicateResourceId(ValueFormats.id(line.getDuplicateResourceId()));
        vo.setCreatedResourceId(ValueFormats.id(line.getCreatedResourceId()));
        vo.setStatus(line.getStatus());
        vo.setImportedAt(ValueFormats.dateTime(line.getImportedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(line.getCreatedAt()));
        return vo;
    }

    /** 预检标准化后的导入行字段。 */
    private static final class ParsedResource {

        private String resourceName;

        private Long categoryId;

        private String managementMode;

        private BigDecimal quantity;

        private String acquisitionType;

        private Long managerDeptId;

        private String unitCode;

        private String brand;

        private String model;

        private String specification;

        private String serialNo;

        private String description;
    }
}
