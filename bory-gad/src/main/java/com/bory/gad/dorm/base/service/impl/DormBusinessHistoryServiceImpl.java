package com.bory.gad.dorm.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBusinessHistory;
import com.bory.gad.dorm.base.dto.DormBusinessHistoryQuery;
import com.bory.gad.dorm.base.mapper.DormBusinessHistoryMapper;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.base.vo.DormBusinessHistoryVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 宿舍业务历史编排（gad_dormitory_business_history）：只追加、不修改、不删除；
 * 写入校验业务类型/变更类型/JSON 快照/操作人，列表与详情按公司隔离。
 */
@Service
public class DormBusinessHistoryServiceImpl implements IDormBusinessHistoryService {

    private final DormBusinessHistoryTxService txService;

    private final DormBusinessHistoryMapper historyMapper;

    public DormBusinessHistoryServiceImpl(DormBusinessHistoryTxService txService,
                                          DormBusinessHistoryMapper historyMapper) {
        this.txService = txService;
        this.historyMapper = historyMapper;
    }

    @Override
    public void record(Long companyId, String businessType, Long businessId, String changeType,
                       String beforeSnapshotJson, String afterSnapshotJson, String changeReason,
                       Long operatorId) {
        Long company = DormSupport.requireCompany(companyId);
        String type = normalizeBusinessType(businessType);
        Long targetId = ValueFormats.requireId(businessId, "业务ID");
        String change = normalizeChangeType(changeType);
        String after = DormSupport.requireJsonText(afterSnapshotJson, "变更后快照");
        String before = DormSupport.optionalJsonText(beforeSnapshotJson, "变更前快照");
        String reason = ValueFormats.trimToNull(changeReason,
                DormBaseConstants.CHANGE_REASON_MAX_LEN, "变更原因");
        Long operator = ValueFormats.requireId(operatorId, "操作人");
        DormBusinessHistory history = new DormBusinessHistory();
        history.setCompanyId(company);
        history.setBusinessType(type);
        history.setBusinessId(targetId);
        history.setChangeType(change);
        history.setBeforeSnapshot(before);
        history.setAfterSnapshot(after);
        history.setChangeReason(reason);
        history.setOperatorId(operator);
        txService.createHistory(history);
    }

    @Override
    public IPage<DormBusinessHistoryVO> page(DormBusinessHistoryQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormSupport.requireCompany(query.getCompanyId());
        long pageNum = DormSupport.pageNum(query.getPageNum());
        long pageSize = DormSupport.pageSize(query.getPageSize());
        Page<DormBusinessHistory> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormBusinessHistory>lambdaQuery()
                .eq(DormBusinessHistory::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getBusinessType()), DormBusinessHistory::getBusinessType,
                        normalizeBusinessTypeOrNull(query.getBusinessType()))
                .eq(query.getBusinessId() != null, DormBusinessHistory::getBusinessId, query.getBusinessId())
                .eq(StringUtils.hasText(query.getChangeType()), DormBusinessHistory::getChangeType,
                        normalizeChangeTypeOrNull(query.getChangeType()))
                .eq(query.getOperatorId() != null, DormBusinessHistory::getOperatorId,
                        query.getOperatorId())
                .ge(query.getOperatedFrom() != null, DormBusinessHistory::getOperatedAt,
                        query.getOperatedFrom())
                .le(query.getOperatedTo() != null, DormBusinessHistory::getOperatedAt, query.getOperatedTo())
                .orderByDesc(DormBusinessHistory::getOperatedAt)
                .orderByDesc(DormBusinessHistory::getId);
        IPage<DormBusinessHistory> source = historyMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormBusinessHistoryVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<DormBusinessHistory> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormBusinessHistoryVO detail(Long companyId, Long id) {
        Long company = DormSupport.requireCompany(companyId);
        Long historyId = ValueFormats.requireId(id, "业务历史ID");
        DormBusinessHistory history = historyMapper.selectOne(Wrappers.<DormBusinessHistory>lambdaQuery()
                .eq(DormBusinessHistory::getId, historyId)
                .eq(DormBusinessHistory::getCompanyId, company)
                .last("LIMIT 1"));
        if (history == null) {
            throw new ServiceException("业务历史不存在或无权访问");
        }
        return toVO(history);
    }

    private DormBusinessHistoryVO toVO(DormBusinessHistory history) {
        DormBusinessHistoryVO vo = new DormBusinessHistoryVO();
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

    private static String normalizeBusinessType(String value) {
        String normalized = DormSupport.upperOrNull(value);
        if (normalized == null) {
            throw new ServiceException("业务类型不能为空");
        }
        if (!DormBaseConstants.BUSINESS_TYPES.contains(normalized)) {
            throw new ServiceException(
                    "业务类型不正确，仅支持 APPLICATION/ALLOCATION/TRANSFER/CHECKOUT/BILL/MAINTENANCE/INSPECTION");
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
        String normalized = DormSupport.upperOrNull(value);
        if (normalized == null) {
            throw new ServiceException("变更类型不能为空");
        }
        if (!DormBaseConstants.BUSINESS_CHANGE_TYPES.contains(normalized)) {
            throw new ServiceException(
                    "变更类型不正确，仅支持 CREATE/UPDATE/STATUS_CHANGE/CONFIRM/CANCEL/COMPLETE");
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
