package com.bory.gad.affair.history.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.history.constants.AffairHistoryConstants;
import com.bory.gad.affair.history.domain.AffairHistory;
import com.bory.gad.affair.history.dto.AffairHistoryQuery;
import com.bory.gad.affair.history.mapper.AffairHistoryMapper;
import com.bory.gad.affair.history.service.IAffairHistoryService;
import com.bory.gad.affair.history.vo.AffairHistoryVO;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.stream.Collectors;

/**
 * 行政事务业务历史编排（gad_admin_affair_history）。
 *
 * <p>只追加、不修改、不删除；列表与详情按公司隔离。
 */
@Service
public class AffairHistoryServiceImpl implements IAffairHistoryService {

    private static final int SNAPSHOT_MAX_LENGTH = 60000;

    private final AffairHistoryTxService txService;

    private final AffairHistoryMapper historyMapper;

    public AffairHistoryServiceImpl(AffairHistoryTxService txService, AffairHistoryMapper historyMapper) {
        this.txService = txService;
        this.historyMapper = historyMapper;
    }

    @Override
    public Long record(Long companyId, String businessType, Long businessId, String changeType,
                       String beforeSnapshotJson, String afterSnapshotJson, String changeReason,
                       Long operatorId) {
        Long company = requireCompany(companyId);
        String type = normalizeBusinessType(businessType);
        Long bizId = ValueFormats.requireId(businessId, "业务ID");
        String change = normalizeChangeType(changeType);
        if (afterSnapshotJson == null || afterSnapshotJson.trim().isEmpty()) {
            throw new ServiceException("变更后快照不能为空");
        }
        String after = afterSnapshotJson.trim();
        if (after.length() > SNAPSHOT_MAX_LENGTH) {
            throw new ServiceException("变更后快照超长，最多 " + SNAPSHOT_MAX_LENGTH + " 字符");
        }
        String before = null;
        if (beforeSnapshotJson != null && !beforeSnapshotJson.trim().isEmpty()) {
            before = beforeSnapshotJson.trim();
            if (before.length() > SNAPSHOT_MAX_LENGTH) {
                throw new ServiceException("变更前快照超长，最多 " + SNAPSHOT_MAX_LENGTH + " 字符");
            }
        }
        String reason = ValueFormats.trimToNull(changeReason, 1000, "变更原因");
        Long operator = ValueFormats.requireId(operatorId, "操作人");
        AffairHistory history = new AffairHistory();
        history.setCompanyId(company);
        history.setBusinessType(type);
        history.setBusinessId(bizId);
        history.setChangeType(change);
        history.setBeforeSnapshot(before);
        history.setAfterSnapshot(after);
        history.setChangeReason(reason);
        history.setOperatorId(operator);
        return txService.createHistory(history);
    }

    @Override
    public IPage<AffairHistoryVO> page(AffairHistoryQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<AffairHistory> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<AffairHistory>lambdaQuery()
                .eq(AffairHistory::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getBusinessType()), AffairHistory::getBusinessType,
                        normalizeBusinessTypeOrNull(query.getBusinessType()))
                .eq(query.getBusinessId() != null, AffairHistory::getBusinessId, query.getBusinessId())
                .eq(StringUtils.hasText(query.getChangeType()), AffairHistory::getChangeType,
                        normalizeChangeTypeOrNull(query.getChangeType()))
                .eq(query.getOperatorId() != null, AffairHistory::getOperatorId, query.getOperatorId())
                .ge(query.getOperatedFrom() != null, AffairHistory::getOperatedAt, query.getOperatedFrom())
                .le(query.getOperatedTo() != null, AffairHistory::getOperatedAt, query.getOperatedTo())
                .orderByDesc(AffairHistory::getOperatedAt)
                .orderByDesc(AffairHistory::getId);
        IPage<AffairHistory> source = historyMapper.selectPage(page, wrapper);
        Page<AffairHistoryVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public AffairHistoryVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        Long historyId = ValueFormats.requireId(id, "业务历史ID");
        AffairHistory history = historyMapper.selectOne(Wrappers.<AffairHistory>lambdaQuery()
                .eq(AffairHistory::getId, historyId)
                .eq(AffairHistory::getCompanyId, company)
                .last("LIMIT 1"));
        if (history == null) {
            throw new ServiceException("业务历史不存在或无权访问");
        }
        return toVO(history);
    }

    private AffairHistoryVO toVO(AffairHistory history) {
        AffairHistoryVO vo = new AffairHistoryVO();
        vo.setId(ValueFormats.id(history.getId()));
        vo.setCompanyId(ValueFormats.id(history.getCompanyId()));
        vo.setBusinessType(history.getBusinessType());
        vo.setBusinessId(ValueFormats.id(history.getBusinessId()));
        vo.setChangeType(history.getChangeType());
        vo.setBeforeSnapshot(history.getBeforeSnapshot());
        vo.setAfterSnapshot(history.getAfterSnapshot());
        vo.setChangeReason(history.getChangeReason());
        vo.setOperatorId(ValueFormats.id(history.getOperatorId()));
        vo.setOperatedAt(ValueFormats.dateTime(history.getOperatedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(history.getCreatedAt()));
        return vo;
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String normalizeBusinessType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("业务类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!AffairHistoryConstants.BUSINESS_TYPES.contains(normalized)) {
            throw new ServiceException("业务类型不正确，仅支持 SERVICE/MAIL/SEAL/INSPECTION/LOST_FOUND/CLAIM/OTHER");
        }
        return normalized;
    }

    private static String normalizeBusinessTypeOrNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return normalizeBusinessType(value);
    }

    private static String normalizeChangeType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("变更类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!AffairHistoryConstants.CHANGE_TYPES.contains(normalized)) {
            throw new ServiceException("变更类型不正确，仅支持 CREATE/UPDATE/SUBMIT/REVIEW/TRANSFER/CONFIRM/CANCEL/CLOSE");
        }
        return normalized;
    }

    private static String normalizeChangeTypeOrNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return normalizeChangeType(value);
    }
}
