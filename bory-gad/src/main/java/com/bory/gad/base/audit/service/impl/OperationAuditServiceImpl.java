package com.bory.gad.base.audit.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.base.audit.domain.GadOperationAudit;
import com.bory.gad.base.audit.dto.AuditQuery;
import com.bory.gad.base.audit.mapper.GadOperationAuditMapper;
import com.bory.gad.base.audit.service.IOperationAuditService;
import com.bory.gad.base.audit.vo.OperationAuditVO;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

/**
 * GAD 公共操作审计服务实现（批次 01 公共基础表）。
 *
 * <p>record 由各业务模块直接调用（与业务写同事务或独立事务均可），不做幂等；
 * 查询按公司隔离，operatedAt 倒序展示。
 */
@Service
public class OperationAuditServiceImpl implements IOperationAuditService {

    private final GadOperationAuditMapper auditMapper;

    public OperationAuditServiceImpl(GadOperationAuditMapper auditMapper) {
        this.auditMapper = auditMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long record(GadOperationAudit log) {
        if (log == null) {
            throw new ServiceException("审计记录不能为空");
        }
        ValueFormats.requireId(log.getCompanyId(), "公司ID");
        log.setBusinessDomain(ValueFormats.requireText(log.getBusinessDomain(), "业务域", 40));
        log.setBusinessType(ValueFormats.requireText(log.getBusinessType(), "业务对象类型", 80));
        ValueFormats.requireId(log.getBusinessId(), "业务对象ID");
        log.setActionCode(ValueFormats.requireText(log.getActionCode(), "操作类型编码", 60));
        ValueFormats.requireId(log.getOperatorId(), "操作人ID");
        log.setChangeReason(ValueFormats.trimToNull(log.getChangeReason(), 1000, "操作原因"));
        log.setOperatorName(ValueFormats.trimToNull(log.getOperatorName(), 100, "操作人名称"));
        log.setSourceRequestId(ValueFormats.trimToNull(log.getSourceRequestId(), 100, "请求追踪ID"));
        log.setSourceIp(ValueFormats.trimToNull(log.getSourceIp(), 64, "操作来源IP"));
        if (log.getOperatedAt() == null) {
            log.setOperatedAt(LocalDateTime.now());
        }
        auditMapper.insert(log);
        return log.getId();
    }

    @Override
    public IPage<OperationAuditVO> page(AuditQuery query) {
        AuditQuery q = query == null ? new AuditQuery() : query;
        if (q.getCompanyId() == null) {
            throw new ServiceException("缺少公司ID");
        }
        long pageNum = q.getPageNum() <= 0L ? 1L : q.getPageNum();
        long pageSize = q.getPageSize() <= 0L ? 10L : Math.min(q.getPageSize(), 200L);
        Page<GadOperationAudit> page = new Page<>(pageNum, pageSize);
        IPage<GadOperationAudit> source = auditMapper.selectPage(page,
                Wrappers.<GadOperationAudit>lambdaQuery()
                        .eq(GadOperationAudit::getCompanyId, q.getCompanyId())
                        .eq(StringUtils.hasText(q.getBusinessDomain()),
                                GadOperationAudit::getBusinessDomain, trim(q.getBusinessDomain()))
                        .eq(StringUtils.hasText(q.getBusinessType()),
                                GadOperationAudit::getBusinessType, trim(q.getBusinessType()))
                        .eq(q.getBusinessId() != null, GadOperationAudit::getBusinessId, q.getBusinessId())
                        .eq(StringUtils.hasText(q.getActionCode()),
                                GadOperationAudit::getActionCode, trim(q.getActionCode()))
                        .eq(q.getOperatorId() != null, GadOperationAudit::getOperatorId, q.getOperatorId())
                        .like(StringUtils.hasText(q.getOperatorName()),
                                GadOperationAudit::getOperatorName, trim(q.getOperatorName()))
                        .ge(q.getStartTime() != null, GadOperationAudit::getOperatedAt, q.getStartTime())
                        .le(q.getEndTime() != null, GadOperationAudit::getOperatedAt, q.getEndTime())
                        .orderByDesc(GadOperationAudit::getOperatedAt)
                        .orderByDesc(GadOperationAudit::getId));
        Page<OperationAuditVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public OperationAuditVO detail(Long companyId, Long id) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        if (id == null) {
            throw new ServiceException("缺少操作审计记录ID");
        }
        GadOperationAudit log = auditMapper.selectOne(Wrappers.<GadOperationAudit>lambdaQuery()
                .eq(GadOperationAudit::getId, id)
                .eq(GadOperationAudit::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (log == null) {
            throw new ServiceException("操作审计记录不存在或无权访问");
        }
        return toVO(log);
    }

    private OperationAuditVO toVO(GadOperationAudit log) {
        OperationAuditVO vo = new OperationAuditVO();
        vo.setId(ValueFormats.id(log.getId()));
        vo.setCompanyId(ValueFormats.id(log.getCompanyId()));
        vo.setBusinessDomain(log.getBusinessDomain());
        vo.setBusinessType(log.getBusinessType());
        vo.setBusinessId(ValueFormats.id(log.getBusinessId()));
        vo.setActionCode(log.getActionCode());
        vo.setBeforeSnapshot(log.getBeforeSnapshot());
        vo.setAfterSnapshot(log.getAfterSnapshot());
        vo.setChangeReason(log.getChangeReason());
        vo.setOperatorId(ValueFormats.id(log.getOperatorId()));
        vo.setOperatorName(log.getOperatorName());
        vo.setSourceRequestId(log.getSourceRequestId());
        vo.setSourceIp(log.getSourceIp());
        vo.setOperatedAt(ValueFormats.dateTime(log.getOperatedAt()));
        return vo;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
