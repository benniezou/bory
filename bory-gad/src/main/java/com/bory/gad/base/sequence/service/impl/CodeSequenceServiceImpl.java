package com.bory.gad.base.sequence.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.base.sequence.constants.CodeSequenceConstants;
import com.bory.gad.base.sequence.domain.GadCodeSequence;
import com.bory.gad.base.sequence.dto.CodeSequenceCreateRequest;
import com.bory.gad.base.sequence.dto.CodeSequenceNextRequest;
import com.bory.gad.base.sequence.dto.CodeSequenceQuery;
import com.bory.gad.base.sequence.dto.CodeSequenceUpdateRequest;
import com.bory.gad.base.sequence.mapper.GadCodeSequenceMapper;
import com.bory.gad.base.sequence.service.ICodeSequenceService;
import com.bory.gad.base.sequence.vo.CodeSequenceNextVO;
import com.bory.gad.base.sequence.vo.CodeSequenceVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * GAD 公共编码流水编排（批次 01 公共基础表 / 批次 10 后端落地）。
 *
 * <p>流水范围 GLOBAL（集团级，company_id 必须为空）或 COMPANY（公司级，company_id 必填且校验可写）；
 * 编码生成走事务行锁并只增不减，返回 {@code codePrefix + currentValue}，不补零、不回收。
 */
@Service
public class CodeSequenceServiceImpl implements ICodeSequenceService {

    private static final String LABEL = "编码流水";

    private final CodeSequenceTxService txService;

    private final GadCodeSequenceMapper sequenceMapper;

    private final CompanyScopeResolver companyScopeResolver;

    public CodeSequenceServiceImpl(CodeSequenceTxService txService, GadCodeSequenceMapper sequenceMapper,
                                   CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.sequenceMapper = sequenceMapper;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<CodeSequenceVO> page(CodeSequenceQuery query) {
        CodeSequenceQuery q = query == null ? new CodeSequenceQuery() : query;
        String scope = normalizeOptionalScope(q.getSequenceScope());
        long pageNum = q.getPageNum() <= 0L ? 1L : q.getPageNum();
        long pageSize = q.getPageSize() <= 0L ? 10L : Math.min(q.getPageSize(), 200L);
        Page<GadCodeSequence> page = new Page<>(pageNum, pageSize);
        IPage<GadCodeSequence> source = sequenceMapper.selectPage(page,
                Wrappers.<GadCodeSequence>lambdaQuery()
                        .like(StringUtils.hasText(q.getSequenceKey()), GadCodeSequence::getSequenceKey,
                                trim(q.getSequenceKey()))
                        .eq(scope != null, GadCodeSequence::getSequenceScope, scope)
                        .eq(q.getCompanyId() != null, GadCodeSequence::getCompanyId, q.getCompanyId())
                        .orderByDesc(GadCodeSequence::getUpdatedAt)
                        .orderByDesc(GadCodeSequence::getId));
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CodeSequenceVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<GadCodeSequence> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CodeSequenceVO detail(Long id) {
        if (id == null) {
            throw new ServiceException("缺少编码流水ID");
        }
        GadCodeSequence row = sequenceMapper.selectById(id);
        if (row == null) {
            throw new ServiceException("编码流水不存在");
        }
        return toVO(row);
    }

    // ------------------------------------------------------------ 维护

    @Override
    public CodeSequenceVO create(CodeSequenceCreateRequest request) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String sequenceKey = ValueFormats.requireText(request.getSequenceKey(), "流水类型编码",
                CodeSequenceConstants.SEQUENCE_KEY_MAX_LEN);
        String scope = normalizeCreateScope(request.getSequenceScope());
        Long companyId = resolveCompanyScope(scope, request.getCompanyId(), operator);
        String codePrefix = ValueFormats.requireText(request.getCodePrefix(), "编码前缀",
                CodeSequenceConstants.CODE_PREFIX_MAX_LEN);
        int stepValue = request.getStepValue() == null
                ? CodeSequenceConstants.DEFAULT_STEP_VALUE : request.getStepValue();
        if (stepValue < 1) {
            throw new ServiceException("递增步长必须大于 0");
        }
        long currentValue = request.getCurrentValue() == null
                ? CodeSequenceConstants.DEFAULT_CURRENT_VALUE : request.getCurrentValue();
        if (currentValue < 0L) {
            throw new ServiceException("当前流水值不能为负数");
        }
        LocalDateTime now = LocalDateTime.now();
        GadCodeSequence row = new GadCodeSequence();
        row.setSequenceKey(sequenceKey);
        row.setSequenceScope(scope);
        row.setCompanyId(companyId);
        row.setCodePrefix(codePrefix);
        row.setCurrentValue(currentValue);
        row.setStepValue(stepValue);
        row.setVersionNo(CodeSequenceConstants.DEFAULT_VERSION_NO);
        row.setCreatedBy(operator.getOperatorId());
        row.setCreatedAt(now);
        row.setUpdatedBy(operator.getOperatorId());
        row.setUpdatedAt(now);
        try {
            Long id = txService.create(row);
            if (id != null) {
                row.setId(id);
            }
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("编码流水已存在：sequenceKey=" + sequenceKey
                    + "，sequenceScope=" + scope);
        }
        return toVO(row);
    }

    @Override
    public CodeSequenceVO update(Long id, CodeSequenceUpdateRequest request) {
        if (id == null) {
            throw new ServiceException("缺少编码流水ID");
        }
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        GadCodeSequence current = sequenceMapper.selectById(id);
        if (current == null) {
            throw new ServiceException("编码流水不存在");
        }
        OptimisticLockUtils.requireVersion(request.getVersionNo(), LABEL);
        if (!Objects.equals(current.getVersionNo(), request.getVersionNo())) {
            throw new ServiceException("编码流水已被修改，请刷新后重试");
        }
        String codePrefix = ValueFormats.requireText(request.getCodePrefix(), "编码前缀",
                CodeSequenceConstants.CODE_PREFIX_MAX_LEN);
        if (request.getStepValue() == null || request.getStepValue() < 1) {
            throw new ServiceException("递增步长必须大于 0");
        }
        int newVersion = (current.getVersionNo() == null ? 0 : current.getVersionNo()) + 1;
        LocalDateTime now = LocalDateTime.now();
        GadCodeSequence patch = new GadCodeSequence();
        patch.setCodePrefix(codePrefix);
        patch.setStepValue(request.getStepValue());
        patch.setVersionNo(newVersion);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        try {
            txService.update(current, patch);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("编码流水已存在");
        }
        GadCodeSequence merged = new GadCodeSequence();
        merged.setId(current.getId());
        merged.setSequenceKey(current.getSequenceKey());
        merged.setSequenceScope(current.getSequenceScope());
        merged.setCompanyId(current.getCompanyId());
        merged.setCodePrefix(codePrefix);
        merged.setCurrentValue(current.getCurrentValue());
        merged.setStepValue(request.getStepValue());
        merged.setVersionNo(newVersion);
        merged.setCreatedBy(current.getCreatedBy());
        merged.setCreatedAt(current.getCreatedAt());
        merged.setUpdatedBy(operator.getOperatorId());
        merged.setUpdatedAt(now);
        return toVO(merged);
    }

    @Override
    public CodeSequenceNextVO next(CodeSequenceNextRequest request) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String sequenceKey = ValueFormats.requireText(request.getSequenceKey(), "流水类型编码",
                CodeSequenceConstants.SEQUENCE_KEY_MAX_LEN);
        String scope = normalizeCreateScope(request.getSequenceScope());
        GadCodeSequence updated = txService.advance(sequenceKey, scope, operator);
        if (updated == null) {
            throw new ServiceException("编码流水不存在：sequenceKey=" + sequenceKey
                    + "，sequenceScope=" + scope);
        }
        String prefix = updated.getCodePrefix() == null ? "" : updated.getCodePrefix();
        long value = updated.getCurrentValue() == null ? 0L : updated.getCurrentValue();
        CodeSequenceNextVO vo = new CodeSequenceNextVO();
        vo.setSequenceKey(updated.getSequenceKey());
        vo.setSequenceScope(updated.getSequenceScope());
        vo.setCompanyId(ValueFormats.id(updated.getCompanyId()));
        vo.setCodePrefix(updated.getCodePrefix());
        vo.setCurrentValue(updated.getCurrentValue());
        vo.setStepValue(updated.getStepValue());
        vo.setVersionNo(updated.getVersionNo());
        vo.setCode(prefix + value);
        vo.setUpdatedAt(ValueFormats.dateTime(updated.getUpdatedAt()));
        return vo;
    }

    // ------------------------------------------------------------ 内部

    private Long resolveCompanyScope(String scope, Long companyId, OperatorContext operator) {
        if (CodeSequenceConstants.SCOPE_GLOBAL.equals(scope)) {
            if (companyId != null) {
                throw new ServiceException("集团级流水不能指定公司ID");
            }
            return null;
        }
        Long required = ValueFormats.requireId(companyId, "公司ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), required);
        return required;
    }

    private static String normalizeCreateScope(String raw) {
        if (!StringUtils.hasText(raw)) {
            return CodeSequenceConstants.SCOPE_GLOBAL;
        }
        return requireKnownScope(raw);
    }

    private static String normalizeOptionalScope(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        return requireKnownScope(raw);
    }

    private static String requireKnownScope(String raw) {
        String scope = raw.trim().toUpperCase(Locale.ROOT);
        if (!CodeSequenceConstants.SCOPES.contains(scope)) {
            throw new ServiceException("流水范围不正确，仅支持 GLOBAL/COMPANY：" + scope);
        }
        return scope;
    }

    private CodeSequenceVO toVO(GadCodeSequence row) {
        CodeSequenceVO vo = new CodeSequenceVO();
        vo.setId(ValueFormats.id(row.getId()));
        vo.setSequenceKey(row.getSequenceKey());
        vo.setSequenceScope(row.getSequenceScope());
        vo.setCompanyId(ValueFormats.id(row.getCompanyId()));
        vo.setCodePrefix(row.getCodePrefix());
        vo.setCurrentValue(row.getCurrentValue());
        vo.setStepValue(row.getStepValue());
        vo.setVersionNo(row.getVersionNo());
        vo.setCreatedBy(ValueFormats.id(row.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(row.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(row.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(row.getUpdatedAt()));
        return vo;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
