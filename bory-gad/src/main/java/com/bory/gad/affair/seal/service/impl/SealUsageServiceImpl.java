package com.bory.gad.affair.seal.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.seal.constants.SealApplicationConstants;
import com.bory.gad.affair.seal.domain.Seal;
import com.bory.gad.affair.seal.domain.SealApplication;
import com.bory.gad.affair.seal.domain.SealUsageRecord;
import com.bory.gad.affair.seal.dto.SealUsageQuery;
import com.bory.gad.affair.seal.dto.SealUsageRequest;
import com.bory.gad.affair.seal.mapper.SealApplicationMapper;
import com.bory.gad.affair.seal.mapper.SealHistoryQueryMapper;
import com.bory.gad.affair.seal.mapper.SealMapper;
import com.bory.gad.affair.seal.mapper.SealReferenceQueryMapper;
import com.bory.gad.affair.seal.mapper.SealUsageRecordMapper;
import com.bory.gad.affair.seal.service.ISealUsageService;
import com.bory.gad.affair.seal.support.SealConvertSupport;
import com.bory.gad.affair.seal.support.SealFileSupport;
import com.bory.gad.affair.seal.support.SealHistorySupport;
import com.bory.gad.affair.seal.vo.SealFileVO;
import com.bory.gad.affair.seal.vo.SealHistoryVO;
import com.bory.gad.affair.seal.vo.SealUsageRecordVO;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** 实际用印记录编排（独立于用印申请状态，不写审批记录）。 */
@Service
public class SealUsageServiceImpl implements ISealUsageService {

    private static final String BIZ = SealApplicationConstants.BIZ_USAGE;

    private final SealUsageTxService txService;

    private final SealUsageRecordMapper usageMapper;

    private final SealApplicationMapper applicationMapper;

    private final SealMapper sealMapper;

    private final SealReferenceQueryMapper referenceMapper;

    private final SealHistoryQueryMapper historyQueryMapper;

    private final SealFileSupport fileSupport;

    private final IdempotencyGuard idempotencyGuard;

    public SealUsageServiceImpl(SealUsageTxService txService, SealUsageRecordMapper usageMapper,
                                SealApplicationMapper applicationMapper, SealMapper sealMapper,
                                SealReferenceQueryMapper referenceMapper, SealHistoryQueryMapper historyQueryMapper,
                                SealFileSupport fileSupport, IdempotencyGuard idempotencyGuard) {
        this.txService = txService;
        this.usageMapper = usageMapper;
        this.applicationMapper = applicationMapper;
        this.sealMapper = sealMapper;
        this.referenceMapper = referenceMapper;
        this.historyQueryMapper = historyQueryMapper;
        this.fileSupport = fileSupport;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Override
    public IPage<SealUsageRecordVO> page(SealUsageQuery query) {
        SealUsageQuery q = query == null ? new SealUsageQuery() : query;
        long pageNum = q.getPageNum() <= 0L ? 1L : q.getPageNum();
        long pageSize = q.getPageSize() <= 0L ? 10L : Math.min(q.getPageSize(), 200L);
        Page<SealUsageRecord> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<SealUsageRecord>lambdaQuery()
                .eq(q.getApplicationId() != null, SealUsageRecord::getApplicationId, q.getApplicationId())
                .eq(q.getSealId() != null, SealUsageRecord::getSealId, q.getSealId())
                .eq(StringUtils.hasText(q.getUsageStatus()), SealUsageRecord::getUsageStatus,
                        q.getUsageStatus() == null ? null : q.getUsageStatus().trim().toUpperCase())
                .eq(StringUtils.hasText(q.getUsageResult()), SealUsageRecord::getUsageResult,
                        q.getUsageResult() == null ? null : q.getUsageResult().trim().toUpperCase())
                .eq(q.getOperatorEmployeeId() != null, SealUsageRecord::getOperatorEmployeeId,
                        q.getOperatorEmployeeId())
                .ge(q.getUsageTimeFrom() != null, SealUsageRecord::getUsageTime, q.getUsageTimeFrom())
                .le(q.getUsageTimeTo() != null, SealUsageRecord::getUsageTime, q.getUsageTimeTo())
                .orderByDesc(SealUsageRecord::getCreatedAt)
                .orderByDesc(SealUsageRecord::getId);
        if (StringUtils.hasText(q.getKeyword())) {
            String kw = q.getKeyword().trim();
            wrapper.like(SealUsageRecord::getUsageNo, kw);
        }
        IPage<SealUsageRecord> source = usageMapper.selectPage(page, wrapper);
        List<SealUsageRecord> records = source.getRecords();
        Map<Long, SealApplication> appMap = loadApplicationMap(records.stream()
                .map(SealUsageRecord::getApplicationId).collect(Collectors.toList()));
        Set<Long> sealIds = new LinkedHashSet<>();
        for (SealUsageRecord u : records) {
            if (u.getSealId() != null) {
                sealIds.add(u.getSealId());
            }
        }
        Map<Long, Seal> sealMap = loadSealMap(sealIds);
        Set<Long> relationIds = records.stream().map(SealUsageRecord::getUsageFileRelationId)
                .filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, SealFileVO> fileMap = fileSupport.toVOMapByIds(relationIds);
        Page<SealUsageRecordVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(records.stream()
                .map(u -> SealConvertSupport.toUsageVO(u, appMap.get(u.getApplicationId()),
                        sealMap.get(u.getSealId()), fileMap.get(u.getUsageFileRelationId())))
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public SealUsageRecordVO detail(Long id) {
        SealUsageRecord usage = requireUsage(id);
        SealApplication app = usage.getApplicationId() == null ? null
                : applicationMapper.selectById(usage.getApplicationId());
        Seal seal = usage.getSealId() == null ? null : sealMapper.selectById(usage.getSealId());
        Map<Long, SealFileVO> fileMap = fileSupport.toVOMapByIds(
                usage.getUsageFileRelationId() == null ? Collections.emptyList()
                        : Arrays.asList(usage.getUsageFileRelationId()));
        return SealConvertSupport.toUsageVO(usage, app, seal, fileMap.get(usage.getUsageFileRelationId()));
    }

    @Override
    public String create(SealUsageRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        Long applicationId = ValueFormats.requireId(request.getApplicationId(), "用印申请ID");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, SealApplicationConstants.ACTION_CREATE,
                str(applicationId), str(request.getUsageTime()), str(request.getOperatorEmployeeId()),
                str(request.getWitnessEmployeeId()), str(request.getActualDocumentCount()),
                trim(request.getUsageResult()), trim(request.getRemark()), str(request.getUsageFileId())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        SealApplication app = applicationMapper.selectById(applicationId);
        if (app == null) {
            throw new ServiceException("用印申请不存在");
        }
        if (SealApplicationConstants.APP_CANCELLED.equals(app.getApplicationStatus())) {
            throw new ServiceException("已取消的用印申请不可新增实际用印记录");
        }
        SealUsageRecord usage = buildPatch(request);
        usage.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "用印备注"));
        usage.setUsageFileId(request.getUsageFileId());
        usage.setRemoveUsageFile(false);
        return String.valueOf(txService.create(app.getId(), app.getSealId(), usage, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, SealUsageRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        Long usageId = ValueFormats.requireId(id, "实际用印记录ID");
        String fingerprint = modifyFingerprint(SealApplicationConstants.ACTION_UPDATE, usageId, request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        SealUsageRecord current = requireUsage(usageId);
        if (!SealApplicationConstants.USAGE_PENDING.equals(current.getUsageStatus())
                && !SealApplicationConstants.USAGE_IN_PROGRESS.equals(current.getUsageStatus())) {
            throw new ServiceException("仅待用印或进行中的实际用印记录可修改，当前状态："
                    + current.getUsageStatus());
        }
        SealUsageRecord patch = buildPatch(request);
        patch.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "用印备注"));
        patch.setUsageFileId(request.getUsageFileId());
        patch.setRemoveUsageFile(Boolean.TRUE.equals(request.getRemoveUsageFile()));
        String reason = ValueFormats.trimToNull(request.getReason(), 500, "修改原因");
        txService.transition(current, current.getUsageStatus(), SealApplicationConstants.ACTION_UPDATE,
                patch, reason, operator, key, fingerprint);
    }

    @Override
    public void start(Long id, SealUsageRequest request, String rawKey) {
        SealUsageRequest req = request == null ? new SealUsageRequest() : request;
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        Long usageId = ValueFormats.requireId(id, "实际用印记录ID");
        String fingerprint = modifyFingerprint(SealApplicationConstants.ACTION_START_USE, usageId, req);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        SealUsageRecord current = requireUsage(usageId);
        if (!SealApplicationConstants.USAGE_PENDING.equals(current.getUsageStatus())) {
            throw new ServiceException("仅 PENDING 状态的实际用印记录可开始用印，当前状态："
                    + current.getUsageStatus());
        }
        SealUsageRecord patch = buildPatch(req);
        patch.setRemark(ValueFormats.trimToNull(req.getRemark(), 1000, "用印备注"));
        patch.setUsageFileId(req.getUsageFileId());
        patch.setRemoveUsageFile(Boolean.TRUE.equals(req.getRemoveUsageFile()));
        String reason = ValueFormats.trimToNull(req.getReason(), 500, "开始用印说明");
        txService.transition(current, SealApplicationConstants.USAGE_IN_PROGRESS,
                SealApplicationConstants.ACTION_START_USE, patch,
                StringUtils.hasText(reason) ? reason : "开始用印", operator, key, fingerprint);
    }

    @Override
    public void complete(Long id, SealUsageRequest request, String rawKey) {
        SealUsageRequest req = request == null ? new SealUsageRequest() : request;
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        Long usageId = ValueFormats.requireId(id, "实际用印记录ID");
        String fingerprint = modifyFingerprint(SealApplicationConstants.ACTION_COMPLETE_USE, usageId, req);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        SealUsageRecord current = requireUsage(usageId);
        if (!SealApplicationConstants.USAGE_IN_PROGRESS.equals(current.getUsageStatus())) {
            throw new ServiceException("仅 IN_PROGRESS 状态的实际用印记录可完成用印，当前状态："
                    + current.getUsageStatus());
        }
        SealUsageRecord patch = buildPatch(req);
        patch.setRemark(ValueFormats.trimToNull(req.getRemark(), 1000, "用印备注"));
        patch.setUsageFileId(req.getUsageFileId());
        patch.setRemoveUsageFile(Boolean.TRUE.equals(req.getRemoveUsageFile()));
        String reason = ValueFormats.trimToNull(req.getReason(), 500, "完成用印说明");
        txService.transition(current, SealApplicationConstants.USAGE_COMPLETED,
                SealApplicationConstants.ACTION_COMPLETE_USE, patch,
                StringUtils.hasText(reason) ? reason : "完成用印", operator, key, fingerprint);
    }

    @Override
    public void cancel(Long id, SealUsageRequest request, String rawKey) {
        SealUsageRequest req = request == null ? new SealUsageRequest() : request;
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        Long usageId = ValueFormats.requireId(id, "实际用印记录ID");
        String reason = ValueFormats.trimToNull(req.getReason(), 500, "取消原因");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, SealApplicationConstants.ACTION_CANCEL,
                str(usageId), trim(reason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        SealUsageRecord current = requireUsage(usageId);
        if (!SealApplicationConstants.USAGE_PENDING.equals(current.getUsageStatus())
                && !SealApplicationConstants.USAGE_IN_PROGRESS.equals(current.getUsageStatus())) {
            throw new ServiceException("当前状态不可取消实际用印记录：" + current.getUsageStatus());
        }
        txService.transition(current, SealApplicationConstants.USAGE_CANCELLED,
                SealApplicationConstants.ACTION_CANCEL, new SealUsageRecord(), reason, operator, key, fingerprint);
    }

    @Override
    public List<SealHistoryVO> history(Long id) {
        SealUsageRecord usage = requireUsage(id);
        return SealHistorySupport.toVOList(historyQueryMapper.selectByBusiness(BIZ, usage.getId()));
    }

    // ------------------------------------------------------------ 内部

    private SealUsageRecord buildPatch(SealUsageRequest req) {
        if (req.getOperatorEmployeeId() != null) {
            validateEmployee(req.getOperatorEmployeeId(), "用印经办人");
        }
        if (req.getWitnessEmployeeId() != null) {
            validateEmployee(req.getWitnessEmployeeId(), "见证人");
        }
        if (req.getActualDocumentCount() != null && req.getActualDocumentCount() < 1) {
            throw new ServiceException("实际用印份数必须大于 0");
        }
        String result = null;
        if (StringUtils.hasText(req.getUsageResult())) {
            result = req.getUsageResult().trim().toUpperCase();
            if (!SealApplicationConstants.USAGE_RESULTS.contains(result)) {
                throw new ServiceException("用印结果不合法：" + result);
            }
        }
        if (req.getUsageFileId() != null) {
            fileSupport.requireUploadFile(req.getUsageFileId());
        }
        SealUsageRecord patch = new SealUsageRecord();
        patch.setUsageTime(req.getUsageTime());
        patch.setOperatorEmployeeId(req.getOperatorEmployeeId());
        patch.setWitnessEmployeeId(req.getWitnessEmployeeId());
        patch.setActualDocumentCount(req.getActualDocumentCount());
        patch.setUsageResult(result);
        return patch;
    }

    private void validateEmployee(Long employeeId, String label) {
        Long id = ValueFormats.requireId(employeeId, label + "员工ID");
        if (referenceMapper.countEmployee(id) <= 0) {
            throw new ServiceException(label + "不存在");
        }
    }

    private SealUsageRecord requireUsage(Long id) {
        Long usageId = ValueFormats.requireId(id, "实际用印记录ID");
        SealUsageRecord usage = usageMapper.selectOne(Wrappers.<SealUsageRecord>lambdaQuery()
                .eq(SealUsageRecord::getId, usageId)
                .last("LIMIT 1"));
        if (usage == null) {
            throw new ServiceException("实际用印记录不存在");
        }
        return usage;
    }

    private Map<Long, SealApplication> loadApplicationMap(Collection<Long> appIds) {
        List<Long> ids = appIds == null ? Collections.emptyList()
                : appIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        List<SealApplication> apps = applicationMapper.selectBatchIds(ids);
        Map<Long, SealApplication> map = new HashMap<>();
        for (SealApplication app : apps) {
            map.put(app.getId(), app);
        }
        return map;
    }

    private Map<Long, Seal> loadSealMap(Collection<Long> sealIds) {
        List<Long> ids = sealIds == null ? Collections.emptyList()
                : sealIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Seal> seals = sealMapper.selectBatchIds(ids);
        Map<Long, Seal> map = new HashMap<>();
        for (Seal seal : seals) {
            map.put(seal.getId(), seal);
        }
        return map;
    }

    private static String modifyFingerprint(String action, Long usageId, SealUsageRequest req) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(usageId),
                trim(req.getReason()), trim(req.getRemark()), str(req.getUsageTime()),
                str(req.getOperatorEmployeeId()), str(req.getWitnessEmployeeId()),
                str(req.getActualDocumentCount()), trim(req.getUsageResult()),
                str(req.getUsageFileId()), String.valueOf(Boolean.TRUE.equals(req.getRemoveUsageFile()))));
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
