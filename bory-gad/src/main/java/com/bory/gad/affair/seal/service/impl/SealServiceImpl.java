package com.bory.gad.affair.seal.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.seal.constants.SealConstants;
import com.bory.gad.affair.seal.domain.Seal;
import com.bory.gad.affair.seal.dto.SealQuery;
import com.bory.gad.affair.seal.dto.SealStatusRequest;
import com.bory.gad.affair.seal.dto.SealUpsertRequest;
import com.bory.gad.affair.seal.mapper.SealHistoryQueryMapper;
import com.bory.gad.affair.seal.mapper.SealMapper;
import com.bory.gad.affair.seal.mapper.SealReferenceQueryMapper;
import com.bory.gad.affair.seal.service.ISealService;
import com.bory.gad.affair.seal.support.SealFileSupport;
import com.bory.gad.affair.seal.support.SealHistorySupport;
import com.bory.gad.affair.seal.vo.SealFileVO;
import com.bory.gad.affair.seal.vo.SealHistoryVO;
import com.bory.gad.affair.seal.vo.SealVO;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 印章档案编排（ADM-09 V2.1）。
 *
 * <p>印章编码由系统按规则 GAD_SEAL 自动生成，不接受手工指定且更新不可变；
 * 保管人仅存员工ID，不存姓名；状态流转 ACTIVE ⇄ DISABLED，ACTIVE/DISABLED→LOST，任意非终态→REVOKED。
 */
@Service
public class SealServiceImpl implements ISealService {

    private static final String BIZ = SealTxService.BIZ;

    private final SealTxService txService;

    private final SealMapper sealMapper;

    private final SealReferenceQueryMapper referenceMapper;

    private final SealHistoryQueryMapper historyQueryMapper;

    private final SealFileSupport fileSupport;

    private final IdempotencyGuard idempotencyGuard;

    public SealServiceImpl(SealTxService txService, SealMapper sealMapper,
                           SealReferenceQueryMapper referenceMapper, SealHistoryQueryMapper historyQueryMapper,
                           SealFileSupport fileSupport, IdempotencyGuard idempotencyGuard) {
        this.txService = txService;
        this.sealMapper = sealMapper;
        this.referenceMapper = referenceMapper;
        this.historyQueryMapper = historyQueryMapper;
        this.fileSupport = fileSupport;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Override
    public IPage<SealVO> page(SealQuery query) {
        SealQuery q = query == null ? new SealQuery() : query;
        long pageNum = q.getPageNum() <= 0L ? 1L : q.getPageNum();
        long pageSize = q.getPageSize() <= 0L ? 10L : Math.min(q.getPageSize(), 200L);
        Page<Seal> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<Seal>lambdaQuery()
                .eq(StringUtils.hasText(q.getSealType()), Seal::getSealType, upperOrNull(q.getSealType()))
                .eq(StringUtils.hasText(q.getSealStatus()), Seal::getSealStatus, upperOrNull(q.getSealStatus()))
                .eq(q.getCustodianEmployeeId() != null, Seal::getCustodianEmployeeId, q.getCustodianEmployeeId())
                .eq(q.getLocationId() != null, Seal::getLocationId, q.getLocationId())
                .orderByDesc(Seal::getCreatedAt)
                .orderByDesc(Seal::getId);
        if (StringUtils.hasText(q.getKeyword())) {
            String kw = q.getKeyword().trim();
            wrapper.and(w -> w.like(Seal::getSealCode, kw).or().like(Seal::getSealName, kw));
        }
        IPage<Seal> source = sealMapper.selectPage(page, wrapper);
        Page<SealVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<Long> imageIds = new ArrayList<>();
        for (Seal seal : source.getRecords()) {
            if (seal.getImageFileRelationId() != null) {
                imageIds.add(seal.getImageFileRelationId());
            }
        }
        Map<Long, SealFileVO> imageMap = fileSupport.toVOMapByIds(imageIds);
        result.setRecords(source.getRecords().stream()
                .map(seal -> toVO(seal, imageMap.get(seal.getImageFileRelationId())))
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public SealVO detail(Long id) {
        Seal seal = requireSeal(id);
        SealFileVO image = seal.getImageFileRelationId() == null ? null
                : fileSupport.toVOMapByIds(Arrays.asList(seal.getImageFileRelationId()))
                        .get(seal.getImageFileRelationId());
        return toVO(seal, image);
    }

    @Override
    public String create(SealUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        rejectManualSealCode(request.getSealCode());
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(SealConstants.ACTION_CREATE, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        Seal seal = new Seal();
        applySealFields(seal, request);
        if (request.getImageFileId() != null) {
            fileSupport.requireUploadFile(request.getImageFileId());
        }
        return String.valueOf(txService.create(seal, request.getImageFileId(), operator, key, fingerprint));
    }

    @Override
    public void update(SealUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        rejectManualSealCode(request.getSealCode());
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少印章档案ID");
        }
        String fingerprint = upsertFingerprint(SealConstants.ACTION_UPDATE, request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        Seal current = requireSeal(request.getId());
        Seal patch = new Seal();
        patch.setId(current.getId());
        applySealFields(patch, request);
        if (request.getImageFileId() != null) {
            fileSupport.requireUploadFile(request.getImageFileId());
        } else if (request.getImageFileRelationId() != null
                && !request.getImageFileRelationId().equals(current.getImageFileRelationId())) {
            throw new ServiceException("印章图片关系已变化，请刷新后重试");
        }
        txService.update(current, patch, request.getImageFileId(), request.getImageFileRelationId(),
                operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long id, SealStatusRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long sealId = ValueFormats.requireId(id, "印章档案ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String target = normalizeTargetStatus(request == null ? null : request.getTargetStatus());
        String reason = ValueFormats.trimToNull(request == null ? null : request.getReason(), 500, "变更原因");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, SealConstants.ACTION_STATUS,
                str(sealId), target, str(reason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        Seal current = requireSeal(sealId);
        String fromStatus = current.getSealStatus();
        if (target.equals(fromStatus)) {
            throw new ServiceException("印章当前已是 " + target + " 状态，无需重复变更");
        }
        if (!allowedTargets(fromStatus).contains(target)) {
            throw new ServiceException("印章状态不能从 " + fromStatus + " 变更为 " + target);
        }
        txService.transition(sealId, fromStatus, target, reason, operator, key, fingerprint);
    }

    @Override
    public List<SealHistoryVO> history(Long id) {
        Seal seal = requireSeal(id);
        return SealHistorySupport.toVOList(historyQueryMapper.selectByBusiness(BIZ, seal.getId()));
    }

    private void rejectManualSealCode(String sealCode) {
        if (StringUtils.hasText(sealCode)) {
            throw new ServiceException("印章编码由系统自动生成，不允许手工指定或修改");
        }
    }

    private static List<String> allowedTargets(String status) {
        if (SealConstants.STATUS_ACTIVE.equals(status)) {
            return Arrays.asList(SealConstants.STATUS_DISABLED, SealConstants.STATUS_LOST,
                    SealConstants.STATUS_REVOKED);
        }
        if (SealConstants.STATUS_DISABLED.equals(status)) {
            return Arrays.asList(SealConstants.STATUS_ACTIVE, SealConstants.STATUS_LOST,
                    SealConstants.STATUS_REVOKED);
        }
        if (SealConstants.STATUS_LOST.equals(status)) {
            return Arrays.asList(SealConstants.STATUS_REVOKED);
        }
        return new ArrayList<>();
    }

    private void applySealFields(Seal target, SealUpsertRequest request) {
        target.setSealName(ValueFormats.requireText(request.getSealName(), "印章名称", 128));
        target.setSealType(normalizeSealType(request.getSealType()));
        Long custodianEmployeeId = ValueFormats.requireId(request.getCustodianEmployeeId(), "保管人员工ID");
        if (referenceMapper.countEmployee(custodianEmployeeId) <= 0) {
            throw new ServiceException("保管人员工不存在");
        }
        target.setCustodianEmployeeId(custodianEmployeeId);
        Long locationId = request.getLocationId();
        if (locationId != null) {
            ValueFormats.requireId(locationId, "保管地点ID");
            if (referenceMapper.countLocation(locationId) <= 0) {
                throw new ServiceException("保管地点不存在或已停用");
            }
        }
        target.setLocationId(locationId);
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    private static String normalizeSealType(String value) {
        String type = ValueFormats.requireText(value, "印章类型", 32).toUpperCase();
        if (!SealConstants.TYPES.contains(type)) {
            throw new ServiceException("不支持的印章类型：" + type);
        }
        return type;
    }

    private static String normalizeTargetStatus(String value) {
        String target = ValueFormats.requireText(value, "目标状态", 20).toUpperCase();
        if (!SealConstants.STATUSES.contains(target)) {
            throw new ServiceException("不支持的印章状态：" + target);
        }
        return target;
    }

    private Seal requireSeal(Long id) {
        Long sealId = ValueFormats.requireId(id, "印章档案ID");
        Seal seal = txService.selectById(sealId);
        if (seal == null) {
            throw new ServiceException("印章档案不存在");
        }
        return seal;
    }

    private String upsertFingerprint(String action, Long id, SealUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(id),
                trim(request.getSealName()), trim(request.getSealType()),
                str(request.getCustodianEmployeeId()), str(request.getLocationId()),
                str(request.getImageFileId()), str(request.getImageFileRelationId()),
                str(request.getRemark())));
    }

    private SealVO toVO(Seal seal, SealFileVO image) {
        SealVO vo = new SealVO();
        vo.setId(ValueFormats.id(seal.getId()));
        vo.setSealCode(seal.getSealCode());
        vo.setSealName(seal.getSealName());
        vo.setSealType(seal.getSealType());
        vo.setCustodianEmployeeId(ValueFormats.id(seal.getCustodianEmployeeId()));
        vo.setLocationId(ValueFormats.id(seal.getLocationId()));
        vo.setSealStatus(seal.getSealStatus());
        vo.setImageFileRelationId(ValueFormats.id(seal.getImageFileRelationId()));
        vo.setSealImage(image);
        vo.setRemark(seal.getRemark());
        vo.setCreatedBy(ValueFormats.id(seal.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(seal.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(seal.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(seal.getUpdatedAt()));
        return vo;
    }

    private static String upperOrNull(String value) {
        return value == null ? null : value.trim().toUpperCase();
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
