package com.bory.gad.dorm.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormFloor;
import com.bory.gad.dorm.base.dto.DormFloorQuery;
import com.bory.gad.dorm.base.dto.DormFloorStatusRequest;
import com.bory.gad.dorm.base.dto.DormFloorUpsertRequest;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormFloorMapper;
import com.bory.gad.dorm.base.service.IDormFloorService;
import com.bory.gad.dorm.base.vo.DormFloorVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 宿舍楼层档案编排：楼层表无 company_id，读写均通过所属楼栋做公司隔离；
 * 楼栋内编码与楼层序号唯一，楼栋 CLOSED 后禁止新增/修改/变更楼层，变更写档案变更历史。
 */
@Service
public class DormFloorServiceImpl implements IDormFloorService {

    private static final String BIZ = DormBaseConstants.BIZ_FLOOR;

    private final DormFloorTxService txService;

    private final DormFloorMapper floorMapper;

    private final DormBuildingMapper buildingMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormFloorServiceImpl(DormFloorTxService txService, DormFloorMapper floorMapper,
                                DormBuildingMapper buildingMapper, IdempotencyGuard idempotencyGuard,
                                CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.floorMapper = floorMapper;
        this.buildingMapper = buildingMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormFloorVO> page(DormFloorQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormSupport.requireCompany(query.getCompanyId());
        long pageNum = DormSupport.pageNum(query.getPageNum());
        long pageSize = DormSupport.pageSize(query.getPageSize());
        Long buildingId = query.getBuildingId();
        if (buildingId != null) {
            requireBuildingForWrite(companyId, buildingId);
        }
        var wrapper = Wrappers.<DormFloor>lambdaQuery()
                .eq(StringUtils.hasText(query.getStatus()), DormFloor::getStatus,
                        DormSupport.normalizeOptionalOrNull(query.getStatus(),
                                DormBaseConstants.ACTIVE_INACTIVE_STATUSES, "楼层状态"))
                .orderByDesc(DormFloor::getCreatedAt)
                .orderByDesc(DormFloor::getId);
        if (buildingId != null) {
            wrapper.eq(DormFloor::getBuildingId, buildingId);
        } else {
            List<DormBuilding> buildings = buildingMapper.selectList(Wrappers.<DormBuilding>lambdaQuery()
                    .eq(DormBuilding::getCompanyId, companyId));
            List<Long> buildingIds = new ArrayList<>();
            if (buildings != null) {
                buildings.stream().map(DormBuilding::getId).filter(Objects::nonNull)
                        .forEach(buildingIds::add);
            }
            if (buildingIds.isEmpty()) {
                return new Page<>(pageNum, pageSize, 0);
            }
            wrapper.in(DormFloor::getBuildingId, buildingIds);
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(DormFloor::getFloorCode, keyword)
                    .or().like(DormFloor::getFloorName, keyword));
        }
        Page<DormFloor> page = new Page<>(pageNum, pageSize);
        IPage<DormFloor> source = floorMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormFloorVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormFloor> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormFloorVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormSupport.requireCompany(companyId);
        Long floorId = ValueFormats.requireId(id, "楼层ID");
        return toVO(requireOwned(resolvedCompanyId, floorId).floor);
    }

    @Override
    public String create(DormFloorUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long buildingId = ValueFormats.requireId(request.getBuildingId(), "楼栋ID");
        Fields fields = normalizeFields(request);
        String reason = DormSupport.reasonOrDefault(request.getChangeReason(),
                DormBaseConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormBaseConstants.ACTION_CREATE, companyId, buildingId, null,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        DormBuilding building = requireBuildingForWrite(companyId, buildingId);
        if (DormBaseConstants.BUILDING_STATUS_CLOSED.equals(building.getStatus())) {
            throw new ServiceException("已关闭楼栋不允许新增楼层");
        }
        requireUnique(buildingId, fields.floorCode, fields.floorNumber, null);
        DormFloor floor = new DormFloor();
        floor.setBuildingId(buildingId);
        floor.setFloorCode(fields.floorCode);
        floor.setFloorName(fields.floorName);
        floor.setFloorNumber(fields.floorNumber);
        floor.setRoomCount(fields.roomCount);
        floor.setRemark(fields.remark);
        floor.setStatus(DormBaseConstants.STATUS_ACTIVE);
        String afterJson = DormSupport.floorSnapshot(floor);
        return String.valueOf(txService.create(building, floor, afterJson, reason, operator, key, fingerprint));
    }

    @Override
    public void update(DormFloorUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long floorId = ValueFormats.requireId(request.getId(), "楼层ID");
        DormSupport.checkOptionalId(request.getBuildingId(), "楼栋ID");
        Fields fields = normalizeFields(request);
        String reason = DormSupport.reasonOrDefault(request.getChangeReason(),
                DormBaseConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormBaseConstants.ACTION_UPDATE, companyId, request.getBuildingId(),
                floorId, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        FloorContext ctx = requireOwned(companyId, floorId);
        if (DormBaseConstants.BUILDING_STATUS_CLOSED.equals(ctx.building.getStatus())) {
            throw new ServiceException("已关闭楼栋不允许修改楼层");
        }
        if (request.getBuildingId() != null && !request.getBuildingId().equals(ctx.floor.getBuildingId())) {
            throw new ServiceException("楼层所属楼栋不允许修改");
        }
        requireUnique(ctx.floor.getBuildingId(), fields.floorCode, fields.floorNumber, floorId);
        String beforeJson = DormSupport.floorSnapshot(ctx.floor);
        DormFloor after = DormSupport.copyFloor(ctx.floor);
        after.setFloorCode(fields.floorCode);
        after.setFloorName(fields.floorName);
        after.setFloorNumber(fields.floorNumber);
        after.setRoomCount(fields.roomCount);
        after.setRemark(fields.remark);
        String afterJson = DormSupport.floorSnapshot(after);
        txService.update(ctx.building, ctx.floor, after, beforeJson, afterJson, reason, operator, key,
                fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, DormFloorStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long floorId = ValueFormats.requireId(id, "楼层ID");
        String targetStatus = DormSupport.normalizeRequired(
                DormSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                DormBaseConstants.ACTIVE_INACTIVE_STATUSES, "目标状态");
        String reason = DormSupport.reasonOrDefault(
                DormSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                DormBaseConstants.DEFAULT_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormBaseConstants.ACTION_STATUS,
                DormSupport.str(resolvedCompanyId), DormSupport.str(floorId), targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        FloorContext ctx = requireOwned(resolvedCompanyId, floorId);
        if (DormBaseConstants.BUILDING_STATUS_CLOSED.equals(ctx.building.getStatus())) {
            throw new ServiceException("已关闭楼栋不允许变更楼层状态");
        }
        if (targetStatus.equals(ctx.floor.getStatus())) {
            throw new ServiceException("楼层状态不能从 " + ctx.floor.getStatus() + " 变更为 " + targetStatus);
        }
        if (!DormBaseConstants.canTransitActiveInactive(ctx.floor.getStatus(), targetStatus)) {
            throw new ServiceException("楼层状态不允许从 " + ctx.floor.getStatus()
                    + " 变更为 " + targetStatus);
        }
        String beforeJson = DormSupport.floorSnapshot(ctx.floor);
        DormFloor after = DormSupport.copyFloor(ctx.floor);
        after.setStatus(targetStatus);
        String afterJson = DormSupport.floorSnapshot(after);
        txService.transition(ctx.building, ctx.floor, targetStatus, beforeJson, afterJson, reason, operator,
                key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private FloorContext requireOwned(Long companyId, Long floorId) {
        DormFloor floor = floorMapper.selectById(floorId);
        if (floor == null) {
            throw new ServiceException("楼层不存在或无权访问");
        }
        DormBuilding building = buildingMapper.selectById(floor.getBuildingId());
        if (building == null || !companyId.equals(building.getCompanyId())) {
            throw new ServiceException("楼层不存在或无权访问");
        }
        return new FloorContext(floor, building);
    }

    private DormBuilding requireBuildingForWrite(Long companyId, Long buildingId) {
        DormBuilding building = buildingMapper.selectById(buildingId);
        if (building == null || !companyId.equals(building.getCompanyId())) {
            throw new ServiceException("楼栋不存在或无权访问");
        }
        return building;
    }

    private void requireUnique(Long buildingId, String floorCode, Integer floorNumber, Long excludeId) {
        Long codeCount = floorMapper.selectCount(Wrappers.<DormFloor>lambdaQuery()
                .eq(DormFloor::getBuildingId, buildingId)
                .eq(DormFloor::getFloorCode, floorCode)
                .ne(excludeId != null, DormFloor::getId, excludeId));
        if (codeCount != null && codeCount > 0L) {
            throw new ServiceException("楼层编码已存在");
        }
        Long numberCount = floorMapper.selectCount(Wrappers.<DormFloor>lambdaQuery()
                .eq(DormFloor::getBuildingId, buildingId)
                .eq(DormFloor::getFloorNumber, floorNumber)
                .ne(excludeId != null, DormFloor::getId, excludeId));
        if (numberCount != null && numberCount > 0L) {
            throw new ServiceException("楼层序号已存在");
        }
    }

    private static Fields normalizeFields(DormFloorUpsertRequest request) {
        Fields fields = new Fields();
        fields.floorCode = ValueFormats.requireText(request.getFloorCode(), "楼层编码",
                DormBaseConstants.FLOOR_CODE_MAX_LEN);
        fields.floorName = ValueFormats.requireText(request.getFloorName(), "楼层名称",
                DormBaseConstants.FLOOR_NAME_MAX_LEN);
        if (request.getFloorNumber() == null) {
            throw new ServiceException("楼层序号不能为空");
        }
        if (request.getFloorNumber() < 0) {
            throw new ServiceException("楼层序号不能为负数");
        }
        fields.floorNumber = request.getFloorNumber();
        fields.roomCount = DormSupport.integerNotNegative(request.getRoomCount(), 0, "房间数");
        fields.remark = ValueFormats.trimToNull(request.getRemark(),
                DormBaseConstants.FLOOR_REMARK_MAX_LEN, "备注");
        return fields;
    }

    private static String fingerprint(String action, Long companyId, Long requestBuildingId, Long floorId,
                                      Fields fields, String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, DormSupport.str(companyId),
                DormSupport.str(requestBuildingId), DormSupport.str(floorId), fields.floorCode,
                fields.floorName, DormSupport.str(fields.floorNumber), DormSupport.str(fields.roomCount),
                fields.remark, reason));
    }

    private DormFloorVO toVO(DormFloor floor) {
        DormFloorVO vo = new DormFloorVO();
        vo.setId(ValueFormats.id(floor.getId()));
        vo.setBuildingId(ValueFormats.id(floor.getBuildingId()));
        vo.setFloorCode(floor.getFloorCode());
        vo.setFloorName(floor.getFloorName());
        vo.setFloorNumber(floor.getFloorNumber());
        vo.setRoomCount(floor.getRoomCount());
        vo.setStatus(floor.getStatus());
        vo.setRemark(floor.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(floor.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(floor.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String floorCode;
        private String floorName;
        private Integer floorNumber;
        private Integer roomCount;
        private String remark;
    }

    private static final class FloorContext {
        private final DormFloor floor;
        private final DormBuilding building;

        private FloorContext(DormFloor floor, DormBuilding building) {
            this.floor = floor;
            this.building = building;
        }
    }
}
