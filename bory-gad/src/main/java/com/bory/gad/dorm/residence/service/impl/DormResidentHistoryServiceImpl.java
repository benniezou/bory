package com.bory.gad.dorm.residence.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormResidentHistory;
import com.bory.gad.dorm.residence.dto.DormResidentHistoryQuery;
import com.bory.gad.dorm.residence.mapper.DormResidentHistoryMapper;
import com.bory.gad.dorm.residence.service.IDormResidentHistoryService;
import com.bory.gad.dorm.residence.vo.DormResidentHistoryVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 住宿人员关系历史查询：只追加（由入住/调宿/退宿事务写入），本服务仅提供列表与详情，按公司隔离。
 */
@Service
public class DormResidentHistoryServiceImpl implements IDormResidentHistoryService {

    private final DormResidentHistoryMapper historyMapper;

    public DormResidentHistoryServiceImpl(DormResidentHistoryMapper historyMapper) {
        this.historyMapper = historyMapper;
    }

    @Override
    public IPage<DormResidentHistoryVO> page(DormResidentHistoryQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormResidenceSupport.requireCompany(query.getCompanyId());
        long pageNum = DormResidenceSupport.pageNum(query.getPageNum());
        long pageSize = DormResidenceSupport.pageSize(query.getPageSize());
        Page<DormResidentHistory> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormResidentHistory>lambdaQuery()
                .eq(DormResidentHistory::getCompanyId, companyId)
                .eq(query.getAllocationId() != null, DormResidentHistory::getAllocationId,
                        query.getAllocationId())
                .eq(query.getEmployeeId() != null, DormResidentHistory::getEmployeeId, query.getEmployeeId())
                .eq(query.getBuildingId() != null, DormResidentHistory::getBuildingId, query.getBuildingId())
                .eq(query.getRoomId() != null, DormResidentHistory::getRoomId, query.getRoomId())
                .eq(query.getBedId() != null, DormResidentHistory::getBedId, query.getBedId())
                .eq(StringUtils.hasText(query.getRelationType()), DormResidentHistory::getRelationType,
                        DormResidenceSupport.normalizeOptionalOrNull(query.getRelationType(),
                                DormResidenceConstants.RELATION_TYPES, "关系类型"))
                .orderByDesc(DormResidentHistory::getOperatedAt)
                .orderByDesc(DormResidentHistory::getId);
        IPage<DormResidentHistory> source = historyMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormResidentHistoryVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<DormResidentHistory> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormResidentHistoryVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormResidenceSupport.requireCompany(companyId);
        Long historyId = ValueFormats.requireId(id, "关系历史ID");
        DormResidentHistory history = historyMapper.selectById(historyId);
        if (history == null || !resolvedCompanyId.equals(history.getCompanyId())) {
            throw new ServiceException("住宿人员关系历史不存在或无权访问");
        }
        return toVO(history);
    }

    private DormResidentHistoryVO toVO(DormResidentHistory history) {
        DormResidentHistoryVO vo = new DormResidentHistoryVO();
        vo.setId(ValueFormats.id(history.getId()));
        vo.setCompanyId(ValueFormats.id(history.getCompanyId()));
        vo.setAllocationId(ValueFormats.id(history.getAllocationId()));
        vo.setEmployeeId(ValueFormats.id(history.getEmployeeId()));
        vo.setBuildingId(ValueFormats.id(history.getBuildingId()));
        vo.setRoomId(ValueFormats.id(history.getRoomId()));
        vo.setBedId(ValueFormats.id(history.getBedId()));
        vo.setRelationType(history.getRelationType());
        vo.setEffectiveFrom(ValueFormats.dateTime(history.getEffectiveFrom()));
        vo.setEffectiveTo(ValueFormats.dateTime(history.getEffectiveTo()));
        vo.setChangeReason(history.getChangeReason());
        vo.setOperatorId(ValueFormats.id(history.getOperatorId()));
        vo.setOperatedAt(ValueFormats.dateTime(history.getOperatedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(history.getCreatedAt()));
        return vo;
    }
}
