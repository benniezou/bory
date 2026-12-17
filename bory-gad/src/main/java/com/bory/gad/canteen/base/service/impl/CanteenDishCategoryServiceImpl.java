package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.CanteenDishCategory;
import com.bory.gad.canteen.base.dto.CanteenDishCategoryQuery;
import com.bory.gad.canteen.base.dto.CanteenDishCategoryUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.mapper.CanteenDishCategoryMapper;
import com.bory.gad.canteen.base.service.ICanteenDishCategoryService;
import com.bory.gad.canteen.base.vo.CanteenDishCategoryVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 员工餐厅菜品分类编排：分类编码公司内唯一且不可修改；层级树由服务端生成路径，
 * 禁止选择自身或下级作为上级、存在下级时禁止调整上级；成员启用状态可切换。
 */
@Service
public class CanteenDishCategoryServiceImpl implements ICanteenDishCategoryService {

    private static final String BIZ = CanteenBaseConstants.BIZ_DISH_CATEGORY;

    private final CanteenDishCategoryTxService txService;

    private final CanteenDishCategoryMapper categoryMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenDishCategoryServiceImpl(CanteenDishCategoryTxService txService,
                                          CanteenDishCategoryMapper categoryMapper,
                                          IdempotencyGuard idempotencyGuard,
                                          CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.categoryMapper = categoryMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<CanteenDishCategoryVO> page(CanteenDishCategoryQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenSupport.pageNum(query.getPageNum());
        long pageSize = CanteenSupport.pageSize(query.getPageSize());
        Page<CanteenDishCategory> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<CanteenDishCategory>lambdaQuery()
                .eq(CanteenDishCategory::getCompanyId, companyId)
                .eq(query.getParentId() != null, CanteenDishCategory::getParentId, query.getParentId())
                .eq(StringUtils.hasText(query.getStatus()), CanteenDishCategory::getStatus,
                        CanteenSupport.normalizeOptionalOrNull(query.getStatus(),
                                CanteenBaseConstants.ACTIVE_INACTIVE_STATUSES, "分类状态"))
                .orderByAsc(CanteenDishCategory::getSortOrder)
                .orderByDesc(CanteenDishCategory::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(CanteenDishCategory::getCategoryCode, keyword)
                    .or().like(CanteenDishCategory::getCategoryName, keyword));
        }
        IPage<CanteenDishCategory> source = categoryMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenDishCategoryVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<CanteenDishCategory> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenDishCategoryVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        Long categoryId = ValueFormats.requireId(id, "分类ID");
        return toVO(requireAccessible(resolvedCompanyId, categoryId));
    }

    @Override
    public String create(CanteenDishCategoryUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        if (fields.categoryCode == null) {
            throw new ServiceException("分类编码不能为空");
        }
        String initialStatus = fields.status == null
                ? CanteenBaseConstants.STATUS_ACTIVE : fields.status;
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_CREATE, companyId, null, fields,
                reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireUniqueCode(companyId, fields.categoryCode);
        String categoryPath = buildPath(companyId, fields.parentId, fields.categoryCode);
        CanteenDishCategory category = new CanteenDishCategory();
        category.setCompanyId(companyId);
        category.setCategoryCode(fields.categoryCode);
        category.setCategoryPath(categoryPath);
        applyFields(category, fields);
        category.setStatus(initialStatus);
        String afterJson = CanteenSupport.dishCategorySnapshot(category);
        return String.valueOf(txService.create(category, afterJson, reason, operator, key, fingerprint));
    }

    @Override
    public void update(CanteenDishCategoryUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long categoryId = ValueFormats.requireId(request.getId(), "分类ID");
        Fields fields = normalizeFields(request);
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_UPDATE, companyId, categoryId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenDishCategory current = requireAccessible(companyId, categoryId);
        if (fields.categoryCode != null && !fields.categoryCode.equals(current.getCategoryCode())) {
            throw new ServiceException("分类编码不允许修改");
        }
        if (fields.status != null && !fields.status.equals(current.getStatus())) {
            throw new ServiceException("分类状态请通过状态变更接口维护");
        }
        String categoryPath = current.getCategoryPath();
        if (!sameParent(fields.parentId, current.getParentId())) {
            requireNoChildren(companyId, categoryId);
            validateParentChain(companyId, categoryId, fields.parentId);
            categoryPath = buildPath(companyId, fields.parentId, current.getCategoryCode());
        }
        String beforeJson = CanteenSupport.dishCategorySnapshot(current);
        CanteenDishCategory after = CanteenSupport.copyDishCategory(current);
        applyFields(after, fields);
        after.setCategoryPath(categoryPath);
        String afterJson = CanteenSupport.dishCategorySnapshot(after);
        txService.update(current, after, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, CanteenStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long categoryId = ValueFormats.requireId(id, "分类ID");
        String targetStatus = CanteenSupport.normalizeRequired(
                CanteenSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                CanteenBaseConstants.ACTIVE_INACTIVE_STATUSES, "目标状态");
        String reason = CanteenSupport.reasonOrDefault(
                CanteenSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                CanteenBaseConstants.DEFAULT_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenBaseConstants.ACTION_STATUS,
                CanteenSupport.str(resolvedCompanyId), CanteenSupport.str(categoryId), targetStatus,
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenDishCategory current = requireAccessible(resolvedCompanyId, categoryId);
        if (targetStatus.equals(current.getStatus())) {
            throw new ServiceException("分类状态不能从 " + current.getStatus() + " 变更为 " + targetStatus);
        }
        if (!CanteenBaseConstants.canTransitActiveInactive(current.getStatus(), targetStatus)) {
            throw new ServiceException("分类状态不允许从 " + current.getStatus()
                    + " 变更为 " + targetStatus);
        }
        String beforeJson = CanteenSupport.dishCategorySnapshot(current);
        CanteenDishCategory after = CanteenSupport.copyDishCategory(current);
        after.setStatus(targetStatus);
        String afterJson = CanteenSupport.dishCategorySnapshot(after);
        txService.transition(current, targetStatus, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private CanteenDishCategory requireAccessible(Long companyId, Long categoryId) {
        CanteenDishCategory category = categoryMapper.selectById(categoryId);
        if (category == null || !companyId.equals(category.getCompanyId())) {
            throw new ServiceException("菜品分类不存在或无权访问");
        }
        return category;
    }

    private void requireUniqueCode(Long companyId, String categoryCode) {
        Long count = categoryMapper.selectCount(Wrappers.<CanteenDishCategory>lambdaQuery()
                .eq(CanteenDishCategory::getCompanyId, companyId)
                .eq(CanteenDishCategory::getCategoryCode, categoryCode));
        if (count != null && count > 0L) {
            throw new ServiceException("分类编码已存在");
        }
    }

    private void requireNoChildren(Long companyId, Long categoryId) {
        Long count = categoryMapper.selectCount(Wrappers.<CanteenDishCategory>lambdaQuery()
                .eq(CanteenDishCategory::getCompanyId, companyId)
                .eq(CanteenDishCategory::getParentId, categoryId));
        if (count != null && count > 0L) {
            throw new ServiceException("存在下级分类时不允许调整上级分类");
        }
    }

    private void validateParentChain(Long companyId, Long categoryId, Long parentId) {
        if (parentId == null) {
            return;
        }
        if (parentId.equals(categoryId)) {
            throw new ServiceException("上级分类不能选择自身或其下级");
        }
        Long cursor = parentId;
        int depth = 0;
        while (cursor != null) {
            if (cursor.equals(categoryId)) {
                throw new ServiceException("上级分类不能选择自身或其下级");
            }
            CanteenDishCategory node = categoryMapper.selectById(cursor);
            if (node == null || !companyId.equals(node.getCompanyId())) {
                if (depth == 0) {
                    throw new ServiceException("上级分类不存在或无权访问");
                }
                break;
            }
            cursor = node.getParentId();
            depth++;
            if (depth > CanteenBaseConstants.CATEGORY_DEPTH_MAX) {
                throw new ServiceException("分类层级过深");
            }
        }
    }

    private String buildPath(Long companyId, Long parentId, String categoryCode) {
        String base = "";
        if (parentId != null) {
            CanteenDishCategory parent = requireAccessible(companyId, parentId);
            base = parent.getCategoryPath() == null ? "" : parent.getCategoryPath();
        }
        String path = base + "/" + categoryCode;
        if (path.length() > CanteenBaseConstants.CATEGORY_PATH_MAX_LEN) {
            throw new ServiceException("分类路径超长");
        }
        return path;
    }

    private static boolean sameParent(Long first, Long second) {
        return first == null ? second == null : first.equals(second);
    }

    private static Fields normalizeFields(CanteenDishCategoryUpsertRequest request) {
        Fields fields = new Fields();
        fields.categoryCode = ValueFormats.trimToNull(request.getCategoryCode(),
                CanteenBaseConstants.CODE_MAX_LEN, "分类编码");
        fields.categoryName = ValueFormats.requireText(request.getCategoryName(), "分类名称",
                CanteenBaseConstants.NAME_MAX_LEN);
        CanteenSupport.checkOptionalId(request.getParentId(), "上级分类ID");
        fields.parentId = request.getParentId();
        fields.sortOrder = CanteenSupport.integerNotNegative(request.getSortOrder(), 0, "排序号");
        fields.status = CanteenSupport.normalizeOptionalOrNull(request.getStatus(),
                CanteenBaseConstants.ACTIVE_INACTIVE_STATUSES, "分类状态");
        fields.remark = ValueFormats.trimToNull(request.getRemark(),
                CanteenBaseConstants.REMARK_SHORT_MAX_LEN, "备注");
        return fields;
    }

    private static void applyFields(CanteenDishCategory category, Fields fields) {
        category.setCategoryName(fields.categoryName);
        category.setParentId(fields.parentId);
        category.setSortOrder(fields.sortOrder);
        category.setRemark(fields.remark);
    }

    private static String fingerprint(String action, Long companyId, Long categoryId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, CanteenSupport.str(companyId),
                CanteenSupport.str(categoryId), fields.categoryCode, fields.categoryName,
                CanteenSupport.str(fields.parentId), CanteenSupport.str(fields.sortOrder),
                fields.status, fields.remark, reason));
    }

    private CanteenDishCategoryVO toVO(CanteenDishCategory category) {
        CanteenDishCategoryVO vo = new CanteenDishCategoryVO();
        vo.setId(ValueFormats.id(category.getId()));
        vo.setCompanyId(ValueFormats.id(category.getCompanyId()));
        vo.setCategoryCode(category.getCategoryCode());
        vo.setCategoryName(category.getCategoryName());
        vo.setParentId(ValueFormats.id(category.getParentId()));
        vo.setCategoryPath(category.getCategoryPath());
        vo.setSortOrder(category.getSortOrder());
        vo.setStatus(category.getStatus());
        vo.setRemark(category.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(category.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(category.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String categoryCode;
        private String categoryName;
        private Long parentId;
        private Integer sortOrder;
        private String status;
        private String remark;
    }
}
