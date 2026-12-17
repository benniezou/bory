package com.bory.gad.base.idempotency.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.base.idempotency.constants.IdempotencyRecordConstants;
import com.bory.gad.base.idempotency.domain.GadIdempotencyRecord;
import com.bory.gad.base.idempotency.dto.IdempotencyAcquireRequest;
import com.bory.gad.base.idempotency.dto.IdempotencyCompleteRequest;
import com.bory.gad.base.idempotency.dto.IdempotencyFailRequest;
import com.bory.gad.base.idempotency.dto.IdempotencyRecordQuery;
import com.bory.gad.base.idempotency.mapper.GadIdempotencyRecordMapper;
import com.bory.gad.base.idempotency.service.IIdempotencyRecordService;
import com.bory.gad.base.idempotency.service.impl.IdempotencyRecordTxService.AcquireResult;
import com.bory.gad.base.idempotency.vo.IdempotencyAcquireVO;
import com.bory.gad.base.idempotency.vo.IdempotencyRecordVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * GAD 公共业务幂等控制编排（批次 01 公共基础表 / 批次 10 后端落地）。
 *
 * <p>入参统一校验：公司必填且校验可写；幂等键 <=128；业务域/对象类型/动作编码必填并限长；
 * 请求摘要必须为 64 位十六进制并统一转小写比较；过期时间不得早于当前时间；
 * 完成时响应快照必须是合法 JSON；不提供物理删除与业务字段修改端点。
 */
@Service
public class IdempotencyRecordServiceImpl implements IIdempotencyRecordService {

    private static final Pattern DIGEST_PATTERN = Pattern.compile("^[0-9a-fA-F]{64}$");

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final IdempotencyRecordTxService txService;

    private final GadIdempotencyRecordMapper recordMapper;

    private final CompanyScopeResolver companyScopeResolver;

    public IdempotencyRecordServiceImpl(IdempotencyRecordTxService txService,
                                        GadIdempotencyRecordMapper recordMapper,
                                        CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.recordMapper = recordMapper;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<IdempotencyRecordVO> page(IdempotencyRecordQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        String processStatus = normalizeStatus(query.getProcessStatus());
        long pageNum = query.getPageNum() <= 0L
                ? IdempotencyRecordConstants.DEFAULT_PAGE_NUM : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L
                ? IdempotencyRecordConstants.DEFAULT_PAGE_SIZE
                : Math.min(query.getPageSize(), IdempotencyRecordConstants.MAX_PAGE_SIZE);
        Page<GadIdempotencyRecord> page = new Page<>(pageNum, pageSize);
        IPage<GadIdempotencyRecord> source = recordMapper.selectPage(page,
                Wrappers.<GadIdempotencyRecord>lambdaQuery()
                        .eq(GadIdempotencyRecord::getCompanyId, companyId)
                        .like(StringUtils.hasText(query.getIdempotencyKey()),
                                GadIdempotencyRecord::getIdempotencyKey,
                                trim(query.getIdempotencyKey()))
                        .eq(StringUtils.hasText(query.getBusinessDomain()),
                                GadIdempotencyRecord::getBusinessDomain,
                                trim(query.getBusinessDomain()))
                        .eq(StringUtils.hasText(query.getBusinessType()),
                                GadIdempotencyRecord::getBusinessType,
                                trim(query.getBusinessType()))
                        .eq(query.getBusinessId() != null, GadIdempotencyRecord::getBusinessId,
                                query.getBusinessId())
                        .eq(StringUtils.hasText(query.getActionCode()),
                                GadIdempotencyRecord::getActionCode, trim(query.getActionCode()))
                        .eq(processStatus != null, GadIdempotencyRecord::getProcessStatus,
                                processStatus)
                        .ge(query.getStartTime() != null, GadIdempotencyRecord::getCreatedAt,
                                query.getStartTime())
                        .le(query.getEndTime() != null, GadIdempotencyRecord::getCreatedAt,
                                query.getEndTime())
                        .orderByDesc(GadIdempotencyRecord::getCreatedAt)
                        .orderByDesc(GadIdempotencyRecord::getId));
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<IdempotencyRecordVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<GadIdempotencyRecord> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public IdempotencyRecordVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        if (id == null) {
            throw new ServiceException("缺少幂等记录ID");
        }
        GadIdempotencyRecord record = recordMapper.selectOne(
                Wrappers.<GadIdempotencyRecord>lambdaQuery()
                        .eq(GadIdempotencyRecord::getId, id)
                        .eq(GadIdempotencyRecord::getCompanyId, company)
                        .last("LIMIT 1"));
        if (record == null) {
            throw new ServiceException("幂等记录不存在或无权访问");
        }
        return toVO(record);
    }

    // ------------------------------------------------------------ 状态推进

    @Override
    public IdempotencyAcquireVO acquire(IdempotencyAcquireRequest request) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = requireKey(request.getIdempotencyKey());
        String businessDomain = ValueFormats.requireText(request.getBusinessDomain(), "业务域",
                IdempotencyRecordConstants.BUSINESS_DOMAIN_MAX_LEN);
        String businessType = ValueFormats.requireText(request.getBusinessType(), "业务对象类型",
                IdempotencyRecordConstants.BUSINESS_TYPE_MAX_LEN);
        String actionCode = ValueFormats.requireText(request.getActionCode(), "业务动作编码",
                IdempotencyRecordConstants.ACTION_CODE_MAX_LEN);
        String digest = requireDigest(request.getRequestDigest());
        LocalDateTime expiresAt = requireNotExpired(request.getExpiresAt());
        AcquireResult result;
        try {
            result = txService.acquire(companyId, key, businessDomain, businessType, actionCode,
                    digest, expiresAt);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("相同幂等键记录已存在或正在处理，请稍后重试");
        }
        if (result == null) {
            throw new ServiceException("幂等记录不存在");
        }
        IdempotencyAcquireVO vo = new IdempotencyAcquireVO();
        vo.setAcquired(result.isAcquired());
        vo.setReplayed(result.isReplayed());
        vo.setRecord(toVO(result.getRecord()));
        return vo;
    }

    @Override
    public IdempotencyRecordVO complete(IdempotencyCompleteRequest request) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = requireKey(request.getIdempotencyKey());
        String digest = requireDigest(request.getRequestDigest());
        Long businessId = request.getBusinessId() == null ? null
                : ValueFormats.requireId(request.getBusinessId(), "业务ID");
        String responseSnapshot = normalizeResponseSnapshot(request.getResponseSnapshot());
        LocalDateTime expiresAt = requireNotExpired(request.getExpiresAt());
        GadIdempotencyRecord updated = txService.complete(companyId, key, digest, businessId,
                responseSnapshot, expiresAt);
        if (updated == null) {
            throw new ServiceException("幂等记录不存在");
        }
        return toVO(updated);
    }

    @Override
    public IdempotencyRecordVO fail(IdempotencyFailRequest request) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = requireKey(request.getIdempotencyKey());
        String digest = requireDigest(request.getRequestDigest());
        String errorCode = ValueFormats.trimToNull(request.getErrorCode(),
                IdempotencyRecordConstants.ERROR_CODE_MAX_LEN, "错误编码");
        String errorMessage = ValueFormats.requireText(request.getErrorMessage(), "错误信息",
                IdempotencyRecordConstants.ERROR_MESSAGE_MAX_LEN);
        GadIdempotencyRecord updated = txService.fail(companyId, key, digest, errorCode,
                errorMessage);
        if (updated == null) {
            throw new ServiceException("幂等记录不存在");
        }
        return toVO(updated);
    }

    // ------------------------------------------------------------ 内部

    private static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String requireKey(String value) {
        return ValueFormats.requireText(value, "幂等键",
                IdempotencyRecordConstants.IDEMPOTENCY_KEY_MAX_LEN);
    }

    private static String requireDigest(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("请求摘要不能为空");
        }
        String trimmed = value.trim();
        if (!DIGEST_PATTERN.matcher(trimmed).matches()) {
            throw new ServiceException("请求摘要必须为 64 位十六进制 SHA-256 值");
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    private static LocalDateTime requireNotExpired(LocalDateTime expiresAt) {
        if (expiresAt != null && expiresAt.isBefore(LocalDateTime.now())) {
            throw new ServiceException("过期时间不能早于当前时间");
        }
        return expiresAt;
    }

    private static String normalizeStatus(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        String status = raw.trim().toUpperCase(Locale.ROOT);
        if (!IdempotencyRecordConstants.STATUSES.contains(status)) {
            throw new ServiceException("处理状态不正确，仅支持 PROCESSING/SUCCESS/FAILED：" + status);
        }
        return status;
    }

    private static String normalizeResponseSnapshot(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        try {
            JsonNode node = MAPPER.readTree(trimmed);
            if (node == null || node.isNull() || node.isMissingNode()) {
                throw new ServiceException("响应快照必须是合法的 JSON");
            }
            return trimmed;
        } catch (JacksonException ex) {
            throw new ServiceException("响应快照必须是合法的 JSON");
        }
    }

    private IdempotencyRecordVO toVO(GadIdempotencyRecord record) {
        IdempotencyRecordVO vo = new IdempotencyRecordVO();
        vo.setId(ValueFormats.id(record.getId()));
        vo.setCompanyId(ValueFormats.id(record.getCompanyId()));
        vo.setIdempotencyKey(record.getIdempotencyKey());
        vo.setBusinessDomain(record.getBusinessDomain());
        vo.setBusinessType(record.getBusinessType());
        vo.setActionCode(record.getActionCode());
        vo.setRequestDigest(record.getRequestDigest());
        vo.setProcessStatus(record.getProcessStatus());
        vo.setBusinessId(ValueFormats.id(record.getBusinessId()));
        vo.setResponseSnapshot(record.getResponseSnapshot());
        vo.setErrorCode(record.getErrorCode());
        vo.setErrorMessage(record.getErrorMessage());
        vo.setCreatedAt(ValueFormats.dateTime(record.getCreatedAt()));
        vo.setCompletedAt(ValueFormats.dateTime(record.getCompletedAt()));
        vo.setExpiresAt(ValueFormats.dateTime(record.getExpiresAt()));
        return vo;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
