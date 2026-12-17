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
import com.bory.gad.meeting.room.domain.MeetingRoomCategory;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryUpsertRequest;
import com.bory.gad.meeting.room.dto.MeetingRoomConfigStatusRequest;
import com.bory.gad.meeting.room.mapper.MeetingRoomCategoryMapper;
import com.bory.gad.meeting.room.service.IMeetingRoomCategoryService;
import com.bory.gad.meeting.room.vo.MeetingRoomCategoryVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 会议室分类编排（gad_meeting_room_category）。
 *
 * <p>company_id 为空表示集团级分类，所有公司可见且可挂接；公司级分类按 company_id 隔离。
 * 分类编码在同一归属范围（同公司或集团级）下唯一，父子分类需同公司或集团级，层级最多五级并禁止成环。
 */
@Service
public class MeetingRoomCategoryServiceImpl implements IMeetingRoomCategoryService {

    private static final String BIZ = MeetingRoomCategoryTxService.BIZ;

    private final MeetingRoomCategoryTxService txService;

    private final MeetingRoomCategoryMapper categoryMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingRoomCategoryServiceImpl(MeetingRoomCategoryTxService txService,
                                         MeetingRoomCategoryMapper categoryMapper,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.categoryMapper = categoryMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<MeetingRoomCategoryVO> page(MeetingRoomCategoryQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingRoomSupport.requireCompany(query.getCompanyId());
        String scopeType = MeetingRoomSupport.normalizeOptionalOrNull(query.getScopeType(),
                MeetingRoomConstants.SCOPE_TYPES, "分类归属范围");
        String status = MeetingRoomSupport.normalizeOptionalOrNull(query.getStatus(),
                MeetingRoomConstants.CONFIG_STATUSES, "分类状态");
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingRoomCategory> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingRoomCategory>lambdaQuery()
                .and(w -> w.eq(MeetingRoomCategory::getCompanyId, companyId)
                        .or().isNull(MeetingRoomCategory::getCompanyId))
                .eq(status != null, MeetingRoomCategory::getStatus, status)
                .eq(query.getParentId() != null, MeetingRoomCategory::getParentId, query.getParentId())
                .orderByAsc(MeetingRoomCategory::getSortOrder)
                .orderByAsc(MeetingRoomCategory::getId);
        if (MeetingRoomConstants.SCOPE_GROUP.equals(scopeType)) {
            wrapper.isNull(MeetingRoomCategory::getCompanyId);
        } else if (MeetingRoomConstants.SCOPE_COMPANY.equals(scopeType)) {
            wrapper.eq(MeetingRoomCategory::getCompanyId, companyId);
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(MeetingRoomCategory::getCategoryCode, kw)
                    .or().like(MeetingRoomCategory::getCategoryName, kw));
        }
        IPage<MeetingRoomCategory> source = categoryMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingRoomCategoryVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public List<MeetingRoomCategoryVO> tree(Long companyId, String status) {
        Long resolvedCompanyId = MeetingRoomSupport.requireCompany(companyId);
        String normalizedStatus = MeetingRoomSupport.normalizeOptionalOrNull(status,
                MeetingRoomConstants.CONFIG_STATUSES, "分类状态");
        List<MeetingRoomCategory> rows = categoryMapper.selectList(
                Wrappers.<MeetingRoomCategory>lambdaQuery()
                        .and(w -> w.eq(MeetingRoomCategory::getCompanyId, resolvedCompanyId)
                                .or().isNull(MeetingRoomCategory::getCompanyId))
                        .eq(normalizedStatus != null, MeetingRoomCategory::getStatus, normalizedStatus)
                        .orderByAsc(MeetingRoomCategory::getSortOrder)
                        .orderByAsc(MeetingRoomCategory::getId));
        if (rows == null || rows.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, MeetingRoomCategoryVO> byId = new LinkedHashMap<>();
        for (MeetingRoomCategory row : rows) {
            MeetingRoomCategoryVO vo = toVO(row);
            vo.setChildren(new ArrayList<>());
            byId.put(row.getId(), vo);
        }
        List<MeetingRoomCategoryVO> roots = new ArrayList<>();
        for (MeetingRoomCategory row : rows) {
            MeetingRoomCategoryVO vo = byId.get(row.getId());
            if (row.getParentId() != null && byId.containsKey(row.getParentId())) {
                byId.get(row.getParentId()).getChildren().add(vo);
            } else {
                roots.add(vo);
            }
        }
        return roots;
    }

    @Override
    public MeetingRoomCategoryVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = MeetingRoomSupport.requireCompany(companyId);
        Long categoryId = ValueFormats.requireId(id, "分类ID");
        MeetingRoomCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new ServiceException("会议室分类不存在或无权访问");
        }
        if (category.getCompanyId() != null && !category.getCompanyId().equals(resolvedCompanyId)) {
            throw new ServiceException("会议室分类不存在或无权访问");
        }
        return toVO(category);
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(MeetingRoomCategoryUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String scopeType = MeetingRoomSupport.normalizeScopeType(request.getScopeType(), request.getCompanyId());
        Long companyId = resolveWriteCompany(scopeType, request.getCompanyId(), operator);
        String code = ValueFormats.requireText(request.getCategoryCode(), "分类编码",
                MeetingRoomConstants.CODE_MAX_LEN);
        String name = ValueFormats.requireText(request.getCategoryName(), "分类名称",
                MeetingRoomConstants.NAME_MAX_LEN);
        String description = ValueFormats.trimToNull(request.getDescription(),
                MeetingRoomConstants.CATEGORY_DESC_MAX_LEN, "分类说明");
        int sortOrder = request.getSortOrder() == null ? 0 : request.getSortOrder();
        Long parentId = normalizeParentId(request.getParentId());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_CREATE,
                scopeType, MeetingRoomSupport.str(companyId), MeetingRoomSupport.str(parentId),
                code, name, MeetingRoomSupport.str(description), MeetingRoomSupport.str(sortOrder)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireCodeUnique(code, companyId, null);
        ParentInfo parentInfo = resolveParent(parentId, null, companyId);
        MeetingRoomCategory category = new MeetingRoomCategory();
        category.setCompanyId(companyId);
        category.setCategoryCode(code);
        category.setCategoryName(name);
        category.setParentId(parentId);
        category.setCategoryLevel(parentInfo.level);
        category.setDescription(description);
        category.setStatus(MeetingRoomConstants.STATUS_ACTIVE);
        category.setSortOrder(sortOrder);
        return String.valueOf(txService.create(category, operator, key, fingerprint));
    }

    @Override
    public void update(MeetingRoomCategoryUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long id = ValueFormats.requireId(request.getId(), "分类ID");
        String scopeType = MeetingRoomSupport.normalizeScopeType(request.getScopeType(), request.getCompanyId());
        Long requestedCompanyId = MeetingRoomConstants.SCOPE_GROUP.equals(scopeType) ? null
                : ValueFormats.requireId(request.getCompanyId(), "公司ID");
        String code = ValueFormats.requireText(request.getCategoryCode(), "分类编码",
                MeetingRoomConstants.CODE_MAX_LEN);
        String name = ValueFormats.requireText(request.getCategoryName(), "分类名称",
                MeetingRoomConstants.NAME_MAX_LEN);
        String description = ValueFormats.trimToNull(request.getDescription(),
                MeetingRoomConstants.CATEGORY_DESC_MAX_LEN, "分类说明");
        int sortOrder = request.getSortOrder() == null ? 0 : request.getSortOrder();
        Long parentId = normalizeParentId(request.getParentId());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_UPDATE,
                MeetingRoomSupport.str(id), scopeType, MeetingRoomSupport.str(requestedCompanyId),
                MeetingRoomSupport.str(parentId), code, name, MeetingRoomSupport.str(description),
                MeetingRoomSupport.str(sortOrder)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingRoomCategory current = categoryMapper.selectById(id);
        if (current == null) {
            throw new ServiceException("会议室分类不存在或无权访问");
        }
        if (current.getCompanyId() == null) {
            if (!MeetingRoomConstants.SCOPE_GROUP.equals(scopeType)) {
                throw new ServiceException("分类归属范围不允许修改");
            }
        } else {
            if (!current.getCompanyId().equals(requestedCompanyId)) {
                throw new ServiceException("会议室分类不存在或无权访问");
            }
            companyScopeResolver.assertWritable(operator.getOperatorId(), current.getCompanyId());
        }
        Long companyId = current.getCompanyId();
        requireCodeUnique(code, companyId, id);
        ParentInfo parentInfo = resolveParent(parentId, id, companyId);
        boolean parentChanged = !Objects.equals(current.getParentId(), parentId);
        if (parentChanged && hasChildren(id)) {
            throw new ServiceException("存在子分类不允许调整上级分类");
        }
        MeetingRoomCategory patch = new MeetingRoomCategory();
        patch.setParentId(parentId);
        patch.setCategoryCode(code);
        patch.setCategoryName(name);
        patch.setCategoryLevel(parentInfo.level);
        patch.setDescription(description);
        patch.setSortOrder(sortOrder);
        txService.update(current, patch, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, MeetingRoomConfigStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long categoryId = ValueFormats.requireId(id, "分类ID");
        String target = MeetingRoomSupport.normalizeRequired(
                MeetingRoomSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                MeetingRoomConstants.CONFIG_STATUSES, "目标状态");
        String reason = ValueFormats.trimToNull(
                MeetingRoomSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                MeetingRoomConstants.REMARK_MAX_LEN, "变更原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_STATUS,
                MeetingRoomSupport.str(companyId), MeetingRoomSupport.str(categoryId), target,
                MeetingRoomSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingRoomCategory current = categoryMapper.selectById(categoryId);
        if (current == null) {
            throw new ServiceException("会议室分类不存在或无权访问");
        }
        if (current.getCompanyId() != null) {
            Long resolvedCompanyId = MeetingRoomSupport.requireCompany(companyId);
            if (!current.getCompanyId().equals(resolvedCompanyId)) {
                throw new ServiceException("会议室分类不存在或无权访问");
            }
            companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        } else if (companyId != null && companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        if (!MeetingRoomConstants.CONFIG_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("会议室分类当前状态异常");
        }
        if (target.equals(current.getStatus())) {
            throw new ServiceException("会议室分类状态不能从 " + current.getStatus() + " 变更为 " + target);
        }
        txService.transition(current, target, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private Long resolveWriteCompany(String scopeType, Long requestCompanyId, OperatorContext operator) {
        if (MeetingRoomConstants.SCOPE_GROUP.equals(scopeType)) {
            return null;
        }
        Long companyId = ValueFormats.requireId(requestCompanyId, "公司ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        return companyId;
    }

    private void requireCodeUnique(String code, Long companyId, Long excludeId) {
        var wrapper = Wrappers.<MeetingRoomCategory>lambdaQuery()
                .eq(MeetingRoomCategory::getCategoryCode, code);
        if (companyId == null) {
            wrapper.isNull(MeetingRoomCategory::getCompanyId);
        } else {
            wrapper.eq(MeetingRoomCategory::getCompanyId, companyId);
        }
        if (excludeId != null) {
            wrapper.ne(MeetingRoomCategory::getId, excludeId);
        }
        Long count = categoryMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("分类编码已存在");
        }
    }

    private ParentInfo resolveParent(Long parentId, Long excludeId, Long companyId) {
        if (parentId == null) {
            return new ParentInfo(1);
        }
        if (parentId.equals(excludeId)) {
            throw new ServiceException("父分类不能是当前分类自身");
        }
        MeetingRoomCategory parent = categoryMapper.selectById(parentId);
        if (parent == null) {
            throw new ServiceException("父分类不存在");
        }
        if (parent.getCompanyId() != null && !parent.getCompanyId().equals(companyId)) {
            throw new ServiceException("父分类必须与当前分类属于同一公司或为集团级分类");
        }
        int parentLevel = parent.getCategoryLevel() == null ? 1 : parent.getCategoryLevel();
        int level = parentLevel + 1;
        if (level > MeetingRoomConstants.MAX_CATEGORY_LEVEL) {
            throw new ServiceException("分类层级不能超过 " + MeetingRoomConstants.MAX_CATEGORY_LEVEL + " 级");
        }
        if (excludeId != null) {
            checkCycle(parent, excludeId);
        }
        return new ParentInfo(level);
    }

    private void checkCycle(MeetingRoomCategory parent, Long selfId) {
        Long cursor = parent.getParentId();
        int guard = 0;
        while (cursor != null && guard++ < MeetingRoomConstants.MAX_CATEGORY_LEVEL + 1) {
            if (selfId.equals(cursor)) {
                throw new ServiceException("父分类不能选择当前分类的下级分类");
            }
            MeetingRoomCategory ancestor = categoryMapper.selectById(cursor);
            if (ancestor == null) {
                break;
            }
            cursor = ancestor.getParentId();
        }
    }

    private boolean hasChildren(Long categoryId) {
        Long count = categoryMapper.selectCount(Wrappers.<MeetingRoomCategory>lambdaQuery()
                .eq(MeetingRoomCategory::getParentId, categoryId));
        return count != null && count > 0L;
    }

    private static Long normalizeParentId(Long parentId) {
        return parentId == null || parentId <= 0L ? null : parentId;
    }

    private MeetingRoomCategoryVO toVO(MeetingRoomCategory category) {
        MeetingRoomCategoryVO vo = new MeetingRoomCategoryVO();
        vo.setId(ValueFormats.id(category.getId()));
        vo.setCompanyId(ValueFormats.id(category.getCompanyId()));
        vo.setScopeType(category.getCompanyId() == null
                ? MeetingRoomConstants.SCOPE_GROUP : MeetingRoomConstants.SCOPE_COMPANY);
        vo.setCategoryCode(category.getCategoryCode());
        vo.setCategoryName(category.getCategoryName());
        vo.setParentId(ValueFormats.id(category.getParentId()));
        vo.setCategoryLevel(category.getCategoryLevel());
        vo.setDescription(category.getDescription());
        vo.setStatus(category.getStatus());
        vo.setSortOrder(category.getSortOrder());
        vo.setCreatedAt(ValueFormats.dateTime(category.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(category.getUpdatedAt()));
        return vo;
    }

    private static final class ParentInfo {
        private final int level;

        private ParentInfo(int level) {
            this.level = level;
        }
    }
}
