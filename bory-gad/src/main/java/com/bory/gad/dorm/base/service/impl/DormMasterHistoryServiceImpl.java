package com.bory.gad.dorm.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormMasterHistory;
import com.bory.gad.dorm.base.dto.DormMasterHistoryQuery;
import com.bory.gad.dorm.base.mapper.DormMasterHistoryMapper;
import com.bory.gad.dorm.base.service.IDormMasterHistoryService;
import com.bory.gad.dorm.base.vo.DormMasterHistoryVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 宿舍档案变更历史编排（gad_dormitory_master_history）：只追加、不修改、不删除；
 * 写入校验对象类型/变更类型/JSON 快照/操作人，列表与详情按公司隔离。
 */
@Service
public class DormMasterHistoryServiceImpl implements IDormMasterHistoryService {

    private final DormMasterHistoryTxService txService;

    private final DormMasterHistoryMapper historyMapper;

    public DormMasterHistoryServiceImpl(DormMasterHistoryTxService txService,
                                        DormMasterHistoryMapper historyMapper) {
        this.txService = txService;
        this.historyMapper = historyMapper;
    }

    @Override
    public void record(Long companyId, String objectType, Long objectId, String changeType,
                       String beforeSnapshotJson, String afterSnapshotJson, String changeReason,
                       Long operatorId) {
        Long company = DormSupport.requireCompany(companyId);
        String type = normalizeObjectType(objectType);
        Long targetId = ValueFormats.requireId(objectId, "对象ID");
        String change = normalizeChangeType(changeType);
        String after = DormSupport.requireJsonText(afterSnapshotJson, "变更后快照");
        String before = DormSupport.optionalJsonText(beforeSnapshotJson, "变更前快照");
        String reason = ValueFormats.trimToNull(changeReason,
                DormBaseConstants.CHANGE_REASON_MAX_LEN, "变更原因");
        Long operator = ValueFormats.requireId(operatorId, "操作人");
        DormMasterHistory history = new DormMasterHistory();
        history.setCompanyId(company);
        history.setObjectType(type);
        history.setObjectId(targetId);
        history.setChangeType(change);
        history.setBeforeSnapshot(before);
        history.setAfterSnapshot(after);
        history.setChangeReason(reason);
        history.setOperatorId(operator);
        txService.createHistory(history);
    }

    @Override
    public IPage<DormMasterHistoryVO> page(DormMasterHistoryQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormSupport.requireCompany(query.getCompanyId());
        long pageNum = DormSupport.pageNum(query.getPageNum());
        long pageSize = DormSupport.pageSize(query.getPageSize());
        Page<DormMasterHistory> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormMasterHistory>lambdaQuery()
                .eq(DormMasterHistory::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getObjectType()), DormMasterHistory::getObjectType,
                        normalizeObjectTypeOrNull(query.getObjectType()))
                .eq(query.getObjectId() != null, DormMasterHistory::getObjectId, query.getObjectId())
                .eq(StringUtils.hasText(query.getChangeType()), DormMasterHistory::getChangeType,
                        normalizeChangeTypeOrNull(query.getChangeType()))
                .eq(query.getOperatorId() != null, DormMasterHistory::getOperatorId, query.getOperatorId())
                .ge(query.getOperatedFrom() != null, DormMasterHistory::getOperatedAt,
                        query.getOperatedFrom())
                .le(query.getOperatedTo() != null, DormMasterHistory::getOperatedAt, query.getOperatedTo())
                .orderByDesc(DormMasterHistory::getOperatedAt)
                .orderByDesc(DormMasterHistory::getId);
        IPage<DormMasterHistory> source = historyMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormMasterHistoryVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<DormMasterHistory> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormMasterHistoryVO detail(Long companyId, Long id) {
        Long company = DormSupport.requireCompany(companyId);
        Long historyId = ValueFormats.requireId(id, "档案变更历史ID");
        DormMasterHistory history = historyMapper.selectOne(Wrappers.<DormMasterHistory>lambdaQuery()
                .eq(DormMasterHistory::getId, historyId)
                .eq(DormMasterHistory::getCompanyId, company)
                .last("LIMIT 1"));
        if (history == null) {
            throw new ServiceException("档案变更历史不存在或无权访问");
        }
        return toVO(history);
    }

    private DormMasterHistoryVO toVO(DormMasterHistory history) {
        DormMasterHistoryVO vo = new DormMasterHistoryVO();
        vo.setId(ValueFormats.id(history.getId()));
        vo.setCompanyId(ValueFormats.id(history.getCompanyId()));
        vo.setObjectType(history.getObjectType());
        vo.setObjectId(ValueFormats.id(history.getObjectId()));
        vo.setChangeType(history.getChangeType());
        vo.setBeforeSnapshot(history.getBeforeSnapshot());
        vo.setAfterSnapshot(history.getAfterSnapshot());
        vo.setChangeReason(history.getChangeReason());
        vo.setOperatorId(ValueFormats.id(history.getOperatorId()));
        vo.setOperatedAt(ValueFormats.dateTime(history.getOperatedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(history.getCreatedAt()));
        return vo;
    }

    private static String normalizeObjectType(String value) {
        String normalized = DormSupport.upperOrNull(value);
        if (normalized == null) {
            throw new ServiceException("对象类型不能为空");
        }
        if (!DormBaseConstants.OBJECT_TYPES.contains(normalized)) {
            throw new ServiceException("对象类型不正确，仅支持 BUILDING/FLOOR/ROOM/BED/FACILITY");
        }
        return normalized;
    }

    private static String normalizeObjectTypeOrNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return normalizeObjectType(value);
    }

    private static String normalizeChangeType(String value) {
        String normalized = DormSupport.upperOrNull(value);
        if (normalized == null) {
            throw new ServiceException("变更类型不能为空");
        }
        if (!DormBaseConstants.MASTER_CHANGE_TYPES.contains(normalized)) {
            throw new ServiceException("变更类型不正确，仅支持 CREATE/UPDATE/STATUS_CHANGE/MOVE/CLOSE");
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
