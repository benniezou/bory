package com.bory.gad.vehicle.history.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.vehicle.history.constants.VehicleHistoryConstants;
import com.bory.gad.vehicle.history.domain.VehicleBusinessHistory;
import com.bory.gad.vehicle.history.dto.VehicleHistoryQuery;
import com.bory.gad.vehicle.history.mapper.VehicleBusinessHistoryMapper;
import com.bory.gad.vehicle.history.service.IVehicleHistoryService;
import com.bory.gad.vehicle.history.vo.VehicleBusinessHistoryVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

/**
 * 车辆业务历史及审计快照编排（gad_vehicle_business_history）。
 *
 * <p>只追加、不修改、不删除；列表与详情按公司隔离。
 */
@Service
public class VehicleHistoryServiceImpl implements IVehicleHistoryService {

    private static final int SNAPSHOT_MAX_LENGTH = 60000;

    private final VehicleBusinessHistoryMapper historyMapper;

    public VehicleHistoryServiceImpl(VehicleBusinessHistoryMapper historyMapper) {
        this.historyMapper = historyMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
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
        VehicleBusinessHistory history = new VehicleBusinessHistory();
        history.setCompanyId(company);
        history.setBusinessType(type);
        history.setBusinessId(bizId);
        history.setChangeType(change);
        history.setBeforeSnapshot(before);
        history.setAfterSnapshot(after);
        history.setChangeReason(reason);
        history.setOperatorId(operator);
        history.setOperatedAt(LocalDateTime.now());
        historyMapper.insert(history);
        return history.getId();
    }

    @Override
    public IPage<VehicleBusinessHistoryVO> page(VehicleHistoryQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleBusinessHistory> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleBusinessHistory>lambdaQuery()
                .eq(VehicleBusinessHistory::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getBusinessType()), VehicleBusinessHistory::getBusinessType,
                        normalizeBusinessTypeOrNull(query.getBusinessType()))
                .eq(query.getBusinessId() != null, VehicleBusinessHistory::getBusinessId, query.getBusinessId())
                .eq(StringUtils.hasText(query.getChangeType()), VehicleBusinessHistory::getChangeType,
                        normalizeChangeTypeOrNull(query.getChangeType()))
                .eq(query.getOperatorId() != null, VehicleBusinessHistory::getOperatorId, query.getOperatorId())
                .ge(query.getFromTime() != null, VehicleBusinessHistory::getOperatedAt, query.getFromTime())
                .le(query.getToTime() != null, VehicleBusinessHistory::getOperatedAt, query.getToTime())
                .orderByDesc(VehicleBusinessHistory::getOperatedAt)
                .orderByDesc(VehicleBusinessHistory::getId);
        IPage<VehicleBusinessHistory> source = historyMapper.selectPage(page, wrapper);
        Page<VehicleBusinessHistoryVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleBusinessHistoryVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        Long historyId = ValueFormats.requireId(id, "业务历史ID");
        VehicleBusinessHistory history = historyMapper.selectOne(Wrappers.<VehicleBusinessHistory>lambdaQuery()
                .eq(VehicleBusinessHistory::getId, historyId)
                .eq(VehicleBusinessHistory::getCompanyId, company)
                .last("LIMIT 1"));
        if (history == null) {
            throw new ServiceException("业务历史不存在或无权访问");
        }
        return toVO(history);
    }

    private VehicleBusinessHistoryVO toVO(VehicleBusinessHistory history) {
        VehicleBusinessHistoryVO vo = new VehicleBusinessHistoryVO();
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
        if (!VehicleHistoryConstants.BUSINESS_TYPES.contains(normalized)) {
            throw new ServiceException("业务类型不正确，仅支持 VEHICLE/APPLICATION/DISPATCH/TRIP/MAINTENANCE/EXPENSE/ACCIDENT/OTHER");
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
        if (!VehicleHistoryConstants.CHANGE_TYPES.contains(normalized)) {
            throw new ServiceException("变更类型不正确，仅支持 CREATE/UPDATE/REVIEW/CONFIRM/DEPART/RETURN/STATUS_CHANGE/CANCEL/REVERSE");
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
