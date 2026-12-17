package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.CanteenBusinessHistory;
import com.bory.gad.canteen.base.dto.CanteenBusinessHistoryQuery;
import com.bory.gad.canteen.base.mapper.CanteenBusinessHistoryMapper;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.canteen.base.vo.CanteenBusinessHistoryVO;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 员工餐厅业务变更历史编排（gad_canteen_business_history）：只追加、不修改、不删除；
 * 写入校验业务类型/变更类型/JSON 快照/操作人，列表与详情按公司隔离。
 */
@Service
public class CanteenBusinessHistoryServiceImpl implements ICanteenBusinessHistoryService {

    private final CanteenBusinessHistoryTxService txService;

    private final CanteenBusinessHistoryMapper historyMapper;

    public CanteenBusinessHistoryServiceImpl(CanteenBusinessHistoryTxService txService,
                                             CanteenBusinessHistoryMapper historyMapper) {
        this.txService = txService;
        this.historyMapper = historyMapper;
    }

    @Override
    public void record(Long companyId, String businessType, Long businessId, String changeType,
                       String beforeSnapshotJson, String afterSnapshotJson, String changeReason,
                       Long operatorId) {
        Long company = CanteenSupport.requireCompany(companyId);
        String type = normalizeBusinessType(businessType);
        Long targetId = ValueFormats.requireId(businessId, "业务ID");
        String change = normalizeChangeType(changeType);
        String after = CanteenSupport.requireJsonText(afterSnapshotJson, "变更后快照");
        String before = CanteenSupport.optionalJsonText(beforeSnapshotJson, "变更前快照");
        String reason = ValueFormats.trimToNull(changeReason,
                CanteenBaseConstants.REASON_MAX_LEN, "变更原因");
        Long operator = ValueFormats.requireId(operatorId, "操作人");
        CanteenBusinessHistory history = new CanteenBusinessHistory();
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
    public IPage<CanteenBusinessHistoryVO> page(CanteenBusinessHistoryQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenSupport.pageNum(query.getPageNum());
        long pageSize = CanteenSupport.pageSize(query.getPageSize());
        Page<CanteenBusinessHistory> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<CanteenBusinessHistory>lambdaQuery()
                .eq(CanteenBusinessHistory::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getBusinessType()), CanteenBusinessHistory::getBusinessType,
                        normalizeBusinessTypeOrNull(query.getBusinessType()))
                .eq(query.getBusinessId() != null, CanteenBusinessHistory::getBusinessId,
                        query.getBusinessId())
                .eq(StringUtils.hasText(query.getChangeType()), CanteenBusinessHistory::getChangeType,
                        normalizeChangeTypeOrNull(query.getChangeType()))
                .eq(query.getOperatorId() != null, CanteenBusinessHistory::getOperatorId,
                        query.getOperatorId())
                .ge(query.getOperatedFrom() != null, CanteenBusinessHistory::getOperatedAt,
                        query.getOperatedFrom())
                .le(query.getOperatedTo() != null, CanteenBusinessHistory::getOperatedAt,
                        query.getOperatedTo())
                .orderByDesc(CanteenBusinessHistory::getOperatedAt)
                .orderByDesc(CanteenBusinessHistory::getId);
        IPage<CanteenBusinessHistory> source = historyMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenBusinessHistoryVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<CanteenBusinessHistory> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenBusinessHistoryVO detail(Long companyId, Long id) {
        Long company = CanteenSupport.requireCompany(companyId);
        Long historyId = ValueFormats.requireId(id, "业务历史ID");
        CanteenBusinessHistory history = historyMapper.selectOne(Wrappers.<CanteenBusinessHistory>lambdaQuery()
                .eq(CanteenBusinessHistory::getId, historyId)
                .eq(CanteenBusinessHistory::getCompanyId, company)
                .last("LIMIT 1"));
        if (history == null) {
            throw new ServiceException("业务历史不存在或无权访问");
        }
        return toVO(history);
    }

    private CanteenBusinessHistoryVO toVO(CanteenBusinessHistory history) {
        CanteenBusinessHistoryVO vo = new CanteenBusinessHistoryVO();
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
        String normalized = CanteenSupport.upperOrNull(value);
        if (normalized == null) {
            throw new ServiceException("业务类型不能为空");
        }
        if (!CanteenBaseConstants.HISTORY_BUSINESS_TYPES.contains(normalized)) {
            throw new ServiceException(
                    "业务类型不正确，仅支持 CANTEEN/MENU/SERVICE_PLAN/ELIGIBILITY/MEAL_RECORD/EXPENSE");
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
        String normalized = CanteenSupport.upperOrNull(value);
        if (normalized == null) {
            throw new ServiceException("变更类型不能为空");
        }
        if (!CanteenBaseConstants.HISTORY_CHANGE_TYPES.contains(normalized)) {
            throw new ServiceException(
                    "变更类型不正确，仅支持 CREATE/UPDATE/STATUS_CHANGE/CONFIRM/PUBLISH/CANCEL/REVERSE");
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
