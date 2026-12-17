package com.bory.gad.meeting.room.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomResource;
import com.bory.gad.meeting.room.dto.MeetingRoomConfigStatusRequest;
import com.bory.gad.meeting.room.dto.MeetingRoomResourceQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomResourceUpsertRequest;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomResourceMapper;
import com.bory.gad.meeting.room.service.IMeetingRoomResourceService;
import com.bory.gad.meeting.room.vo.MeetingRoomResourceVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 会议室关联办公资源编排（gad_meeting_room_resource）。
 *
 * <p>company_id 落表隔离；resource_role 为必填枚举（来自 common_resource_role），数量必须大于 0（缺省 1），
 * 生效区间 valid_from &lt;= valid_to；同会议室同资源唯一；更新时不允许调整所属会议室或资源。
 */
@Service
public class MeetingRoomResourceServiceImpl implements IMeetingRoomResourceService {

    private static final String BIZ = MeetingRoomResourceTxService.BIZ;

    private final MeetingRoomResourceTxService txService;

    private final MeetingRoomResourceMapper resourceMapper;

    private final MeetingRoomMapper roomMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingRoomResourceServiceImpl(MeetingRoomResourceTxService txService,
                                          MeetingRoomResourceMapper resourceMapper,
                                          MeetingRoomMapper roomMapper,
                                          IdempotencyGuard idempotencyGuard,
                                          CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.resourceMapper = resourceMapper;
        this.roomMapper = roomMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<MeetingRoomResourceVO> page(MeetingRoomResourceQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingRoomSupport.requireCompany(query.getCompanyId());
        String resourceRole = MeetingRoomSupport.normalizeOptionalOrNull(query.getResourceRole(),
                MeetingRoomConstants.RESOURCE_ROLES, "资源角色");
        String status = MeetingRoomSupport.normalizeOptionalOrNull(query.getStatus(),
                MeetingRoomConstants.CONFIG_STATUSES, "配置状态");
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingRoomResource> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingRoomResource>lambdaQuery()
                .eq(MeetingRoomResource::getCompanyId, companyId)
                .eq(query.getRoomId() != null, MeetingRoomResource::getRoomId, query.getRoomId())
                .eq(query.getResourceId() != null, MeetingRoomResource::getResourceId, query.getResourceId())
                .eq(resourceRole != null, MeetingRoomResource::getResourceRole, resourceRole)
                .eq(status != null, MeetingRoomResource::getStatus, status)
                .orderByDesc(MeetingRoomResource::getCreatedAt)
                .orderByDesc(MeetingRoomResource::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(MeetingRoomResource::getRemark, query.getKeyword().trim());
        }
        IPage<MeetingRoomResource> source = resourceMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingRoomResourceVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MeetingRoomResourceVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = MeetingRoomSupport.requireCompany(companyId);
        Long resourceConfigId = ValueFormats.requireId(id, "资源配置ID");
        MeetingRoomResource resource = resourceMapper.selectById(resourceConfigId);
        if (resource == null || !resolvedCompanyId.equals(resource.getCompanyId())) {
            throw new ServiceException("会议室资源配置不存在或无权访问");
        }
        return toVO(resource);
    }

    @Override
    public String create(MeetingRoomResourceUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingRoomSupport.requireCompany(request.getCompanyId());
        Long roomId = ValueFormats.requireId(request.getRoomId(), "会议室ID");
        Long resourceId = ValueFormats.requireId(request.getResourceId(), "资源ID");
        ResourceFields fields = normalizeFields(request);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_CREATE,
                MeetingRoomSupport.str(companyId), MeetingRoomSupport.str(roomId),
                MeetingRoomSupport.str(resourceId), fields.resourceRole, MeetingRoomSupport.decimal(fields.quantity),
                MeetingRoomSupport.str(fields.isRequired), MeetingRoomSupport.str(fields.isPermanent),
                MeetingRoomSupport.str(fields.validFrom), MeetingRoomSupport.str(fields.validTo), fields.remark));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingRoom room = requireRoom(companyId, roomId, true);
        Long existing = resourceMapper.selectCount(Wrappers.<MeetingRoomResource>lambdaQuery()
                .eq(MeetingRoomResource::getRoomId, roomId)
                .eq(MeetingRoomResource::getResourceId, resourceId));
        if (existing != null && existing > 0L) {
            throw new ServiceException("会议室办公资源关联已存在");
        }
        MeetingRoomResource resource = new MeetingRoomResource();
        resource.setCompanyId(companyId);
        resource.setRoomId(roomId);
        resource.setResourceId(resourceId);
        resource.setResourceRole(fields.resourceRole);
        resource.setQuantity(fields.quantity);
        resource.setIsRequired(fields.isRequired);
        resource.setIsPermanent(fields.isPermanent);
        resource.setValidFrom(fields.validFrom);
        resource.setValidTo(fields.validTo);
        resource.setStatus(MeetingRoomConstants.STATUS_ACTIVE);
        resource.setRemark(fields.remark);
        return String.valueOf(txService.create(resource, room, operator, key, fingerprint));
    }

    @Override
    public void update(MeetingRoomResourceUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingRoomSupport.requireCompany(request.getCompanyId());
        Long resourceConfigId = ValueFormats.requireId(request.getId(), "资源配置ID");
        if (request.getRoomId() != null) {
            ValueFormats.requireId(request.getRoomId(), "会议室ID");
        }
        if (request.getResourceId() != null) {
            ValueFormats.requireId(request.getResourceId(), "资源ID");
        }
        ResourceFields fields = normalizeFields(request);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_UPDATE,
                MeetingRoomSupport.str(companyId), MeetingRoomSupport.str(resourceConfigId),
                MeetingRoomSupport.str(request.getRoomId()), MeetingRoomSupport.str(request.getResourceId()),
                fields.resourceRole, MeetingRoomSupport.decimal(fields.quantity),
                MeetingRoomSupport.str(fields.isRequired), MeetingRoomSupport.str(fields.isPermanent),
                MeetingRoomSupport.str(fields.validFrom), MeetingRoomSupport.str(fields.validTo), fields.remark));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingRoomResource current = resourceMapper.selectById(resourceConfigId);
        if (current == null || !companyId.equals(current.getCompanyId())) {
            throw new ServiceException("会议室资源配置不存在或无权访问");
        }
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        if (request.getRoomId() != null && !request.getRoomId().equals(current.getRoomId())) {
            throw new ServiceException("会议室资源关联不允许调整所属会议室或资源");
        }
        if (request.getResourceId() != null && !request.getResourceId().equals(current.getResourceId())) {
            throw new ServiceException("会议室资源关联不允许调整所属会议室或资源");
        }
        MeetingRoomResource patch = new MeetingRoomResource();
        patch.setResourceRole(fields.resourceRole);
        patch.setQuantity(fields.quantity);
        patch.setIsRequired(fields.isRequired);
        patch.setIsPermanent(fields.isPermanent);
        patch.setValidFrom(fields.validFrom);
        patch.setValidTo(fields.validTo);
        patch.setRemark(fields.remark);
        txService.update(current, patch, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, MeetingRoomConfigStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingRoomSupport.requireCompany(companyId);
        Long resourceConfigId = ValueFormats.requireId(id, "资源配置ID");
        String target = MeetingRoomSupport.normalizeRequired(
                MeetingRoomSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                MeetingRoomConstants.CONFIG_STATUSES, "目标状态");
        String reason = ValueFormats.trimToNull(
                MeetingRoomSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                MeetingRoomConstants.REMARK_MAX_LEN, "变更原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_STATUS,
                MeetingRoomSupport.str(resolvedCompanyId), MeetingRoomSupport.str(resourceConfigId), target,
                MeetingRoomSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingRoomResource current = resourceMapper.selectById(resourceConfigId);
        if (current == null || !resolvedCompanyId.equals(current.getCompanyId())) {
            throw new ServiceException("会议室资源配置不存在或无权访问");
        }
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        if (!MeetingRoomConstants.CONFIG_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("会议室资源配置当前状态异常");
        }
        if (target.equals(current.getStatus())) {
            throw new ServiceException("会议室资源配置状态不能从 " + current.getStatus() + " 变更为 " + target);
        }
        txService.transition(current, target, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private MeetingRoom requireRoom(Long companyId, Long roomId, boolean write) {
        Long resolvedCompanyId = MeetingRoomSupport.requireCompany(companyId);
        Long resolvedRoomId = ValueFormats.requireId(roomId, "会议室ID");
        MeetingRoom room = roomMapper.selectById(resolvedRoomId);
        if (room == null || !resolvedCompanyId.equals(room.getCompanyId())) {
            throw new ServiceException("会议室不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return room;
    }

    private static ResourceFields normalizeFields(MeetingRoomResourceUpsertRequest request) {
        ResourceFields fields = new ResourceFields();
        fields.resourceRole = MeetingRoomSupport.normalizeRequired(request.getResourceRole(),
                MeetingRoomConstants.RESOURCE_ROLES, "资源角色");
        BigDecimal quantity = request.getQuantity() == null ? BigDecimal.ONE : request.getQuantity();
        fields.quantity = ValueFormats.requirePositive(quantity, "配置数量");
        fields.isRequired = MeetingRoomSupport.flag(request.getIsRequired(), 0, "是否必需资源");
        fields.isPermanent = MeetingRoomSupport.flag(request.getIsPermanent(), 1, "是否永久配置");
        if (request.getValidFrom() != null && request.getValidTo() != null
                && request.getValidFrom().isAfter(request.getValidTo())) {
            throw new ServiceException("配置生效时间不能晚于失效时间");
        }
        fields.validFrom = request.getValidFrom();
        fields.validTo = request.getValidTo();
        fields.remark = ValueFormats.trimToNull(request.getRemark(), MeetingRoomConstants.REMARK_MAX_LEN, "备注");
        return fields;
    }

    private MeetingRoomResourceVO toVO(MeetingRoomResource resource) {
        MeetingRoomResourceVO vo = new MeetingRoomResourceVO();
        vo.setId(ValueFormats.id(resource.getId()));
        vo.setCompanyId(ValueFormats.id(resource.getCompanyId()));
        vo.setRoomId(ValueFormats.id(resource.getRoomId()));
        vo.setResourceId(ValueFormats.id(resource.getResourceId()));
        vo.setResourceRole(resource.getResourceRole());
        vo.setQuantity(ValueFormats.decimal(resource.getQuantity()));
        vo.setIsRequired(resource.getIsRequired());
        vo.setIsPermanent(resource.getIsPermanent());
        vo.setValidFrom(MeetingRoomSupport.dateTime(resource.getValidFrom()));
        vo.setValidTo(MeetingRoomSupport.dateTime(resource.getValidTo()));
        vo.setStatus(resource.getStatus());
        vo.setRemark(resource.getRemark());
        vo.setCreatedAt(MeetingRoomSupport.dateTime(resource.getCreatedAt()));
        return vo;
    }

    private static final class ResourceFields {
        private String resourceRole;
        private BigDecimal quantity;
        private Integer isRequired;
        private Integer isPermanent;
        private java.time.LocalDateTime validFrom;
        private java.time.LocalDateTime validTo;
        private String remark;
    }
}
