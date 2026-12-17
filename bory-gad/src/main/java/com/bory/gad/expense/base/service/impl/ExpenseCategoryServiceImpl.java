package com.bory.gad.expense.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.expense.base.constants.ExpenseBaseConstants;
import com.bory.gad.expense.base.domain.ExpenseCategory;
import com.bory.gad.expense.base.dto.ExpenseCategoryQuery;
import com.bory.gad.expense.base.dto.ExpenseCategoryStatusRequest;
import com.bory.gad.expense.base.dto.ExpenseCategoryUpsertRequest;
import com.bory.gad.expense.base.mapper.ExpenseCategoryMapper;
import com.bory.gad.expense.base.service.IExpenseCategoryService;
import com.bory.gad.expense.base.vo.ExpenseCategoryVO;
import com.bory.gad.expense.bill.mapper.ExpenseBillLineMapper;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 行政费用分类编排（gad_expense_category）：category_code 公司内唯一且不可变；上级存在且同公司、禁成环，
 * category_path 服务端生成；expense_nature 限 OPERATING/CAPITAL/OTHER；tax_rate 0~1；停用分类被引用时禁改；
 * 状态仅 ACTIVE ↔ INACTIVE，不物理删除。
 */
@Service
public class ExpenseCategoryServiceImpl implements IExpenseCategoryService {

    private static final String BIZ = ExpenseBaseConstants.BIZ_CATEGORY;

    private final ExpenseCategoryTxService txService;

    private final ExpenseCategoryMapper categoryMapper;

    private final com.bory.gad.expense.base.mapper.ExpensePolicyMapper policyMapper;

    private final ExpenseBillMapper billMapper;

    private final ExpenseBillLineMapper billLineMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ExpenseCategoryServiceImpl(ExpenseCategoryTxService txService,
                                      ExpenseCategoryMapper categoryMapper,
                                      com.bory.gad.expense.base.mapper.ExpensePolicyMapper policyMapper,
                                      ExpenseBillMapper billMapper,
                                      ExpenseBillLineMapper billLineMapper,
                                      IdempotencyGuard idempotencyGuard,
                                      CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.categoryMapper = categoryMapper;
        this.policyMapper = policyMapper;
        this.billMapper = billMapper;
        this.billLineMapper = billLineMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ExpenseCategoryVO> page(ExpenseCategoryQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseBaseSupport.requireCompany(query.getCompanyId());
        ExpenseBaseSupport.checkOptionalId(query.getParentId(), "上级分类ID");
        long pageNum = ExpenseBaseSupport.pageNum(query.getPageNum());
        long pageSize = ExpenseBaseSupport.pageSize(query.getPageSize());
        String nature = StringUtils.hasText(query.getExpenseNature())
                ? ExpenseBaseSupport.normalizeOptionalOrNull(query.getExpenseNature(),
                        ExpenseBaseConstants.EXPENSE_NATURES, "费用性质") : null;
        String status = StringUtils.hasText(query.getStatus())
                ? ExpenseBaseSupport.normalizeOptionalOrNull(query.getStatus(),
                        ExpenseBaseConstants.CATEGORY_STATUSES, "分类状态") : null;
        var wrapper = Wrappers.<ExpenseCategory>lambdaQuery()
                .eq(ExpenseCategory::getCompanyId, companyId)
                .eq(query.getParentId() != null, ExpenseCategory::getParentId, query.getParentId())
                .eq(nature != null, ExpenseCategory::getExpenseNature, nature)
                .eq(status != null, ExpenseCategory::getStatus, status);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ExpenseCategory::getCategoryCode, keyword)
                    .or().like(ExpenseCategory::getCategoryName, keyword));
        }
        wrapper.orderByAsc(ExpenseCategory::getSortOrder).orderByDesc(ExpenseCategory::getId);
        Page<ExpenseCategory> page = new Page<>(pageNum, pageSize);
        IPage<ExpenseCategory> source = categoryMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ExpenseCategoryVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ExpenseCategory> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ExpenseCategoryVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseBaseSupport.requireCompany(companyId);
        Long categoryId = ValueFormats.requireId(id, "费用分类ID");
        return toVO(requireAccessible(resolvedCompanyId, categoryId));
    }

    @Override
    public String create(ExpenseCategoryUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBaseSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        String reason = ExpenseBaseSupport.reasonOrDefault(request.getReason(),
                ExpenseBaseConstants.DEFAULT_CATEGORY_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ExpenseBaseConstants.ACTION_CREATE, companyId, null, fields,
                reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireUniqueCode(companyId, fields.categoryCode, null);
        validateParentChain(companyId, null, fields.parentId);
        String path = buildPath(companyId, fields.parentId, fields.categoryCode);
        ExpenseCategory category = new ExpenseCategory();
        category.setCompanyId(companyId);
        category.setCategoryCode(fields.categoryCode);
        category.setCategoryName(fields.categoryName);
        category.setParentId(fields.parentId);
        category.setCategoryPath(path);
        category.setExpenseNature(fields.expenseNature);
        category.setDefaultTaxRate(fields.defaultTaxRate);
        category.setRequiresInvoice(fields.requiresInvoice);
        category.setRequiresBudget(fields.requiresBudget);
        category.setStatus(fields.status == null
                ? ExpenseBaseConstants.CATEGORY_STATUS_ACTIVE : fields.status);
        category.setSortOrder(fields.sortOrder);
        category.setRemark(fields.remark);
        return String.valueOf(txService.create(category, reason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ExpenseCategoryUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBaseSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long categoryId = ValueFormats.requireId(id, "费用分类ID");
        Fields fields = normalizeFields(request);
        String reason = ExpenseBaseSupport.reasonOrDefault(request.getReason(),
                ExpenseBaseConstants.DEFAULT_CATEGORY_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ExpenseBaseConstants.ACTION_UPDATE, companyId, categoryId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseCategory current = requireAccessible(companyId, categoryId);
        if (!fields.categoryCode.equals(current.getCategoryCode())) {
            throw new ServiceException("费用分类编码不允许修改");
        }
        if (fields.status != null && !fields.status.equals(current.getStatus())) {
            throw new ServiceException("费用分类状态请通过状态变更接口维护");
        }
        if (ExpenseBaseConstants.CATEGORY_STATUS_INACTIVE.equals(current.getStatus())
                && isReferenced(companyId, current.getId())) {
            throw new ServiceException("停用费用分类已被引用，不允许修改");
        }
        requireUniqueCode(companyId, fields.categoryCode, current.getId());
        String path = current.getCategoryPath();
        if (!sameParent(fields.parentId, current.getParentId())) {
            requireNoChildren(companyId, current.getId());
            validateParentChain(companyId, current.getId(), fields.parentId);
            path = buildPath(companyId, fields.parentId, current.getCategoryCode());
        }
        ExpenseCategory patch = copy(current);
        patch.setCategoryName(fields.categoryName);
        patch.setParentId(fields.parentId);
        patch.setCategoryPath(path);
        patch.setExpenseNature(fields.expenseNature);
        patch.setDefaultTaxRate(fields.defaultTaxRate);
        patch.setRequiresInvoice(fields.requiresInvoice);
        patch.setRequiresBudget(fields.requiresBudget);
        patch.setSortOrder(fields.sortOrder);
        patch.setRemark(fields.remark);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, ExpenseCategoryStatusRequest request,
                             String rawKey) {
        ExpenseCategoryStatusRequest req = request == null
                ? new ExpenseCategoryStatusRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBaseSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long categoryId = ValueFormats.requireId(id, "费用分类ID");
        String targetStatus = ExpenseBaseSupport.normalizeRequired(req.getStatus(),
                ExpenseBaseConstants.CATEGORY_STATUSES, "费用分类状态");
        String reason = ExpenseBaseSupport.reasonOrDefault(req.getReason(),
                ExpenseBaseConstants.DEFAULT_CATEGORY_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(BIZ,
                ExpenseBaseConstants.ACTION_STATUS_CHANGE,
                ExpenseBaseSupport.str(resolvedCompanyId), ExpenseBaseSupport.str(categoryId),
                targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseCategory current = requireAccessible(resolvedCompanyId, categoryId);
        if (targetStatus.equals(current.getStatus())) {
            throw new ServiceException("费用分类当前已处于 " + targetStatus + " 状态，无需重复操作");
        }
        if (!ExpenseBaseConstants.canCategoryTransit(current.getStatus(), targetStatus)) {
            throw new ServiceException("费用分类状态不允许从 " + current.getStatus()
                    + " 变更为 " + targetStatus);
        }
        txService.changeStatus(current, targetStatus, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private ExpenseCategory requireAccessible(Long companyId, Long categoryId) {
        ExpenseCategory category = categoryMapper.selectById(categoryId);
        if (category == null || !companyId.equals(category.getCompanyId())) {
            throw new ServiceException("费用分类不存在或无权访问");
        }
        return category;
    }

    private void requireUniqueCode(Long companyId, String categoryCode, Long excludeId) {
        var wrapper = Wrappers.<ExpenseCategory>lambdaQuery()
                .eq(ExpenseCategory::getCompanyId, companyId)
                .eq(ExpenseCategory::getCategoryCode, categoryCode);
        if (excludeId != null) {
            wrapper.ne(ExpenseCategory::getId, excludeId);
        }
        Long count = categoryMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("费用分类编码已存在");
        }
    }

    private boolean isReferenced(Long companyId, Long categoryId) {
        Long policyCount = policyMapper.selectCount(Wrappers.<com.bory.gad.expense.base.domain.ExpensePolicy>lambdaQuery()
                .eq(com.bory.gad.expense.base.domain.ExpensePolicy::getCompanyId, companyId)
                .eq(com.bory.gad.expense.base.domain.ExpensePolicy::getCategoryId, categoryId));
        if (policyCount != null && policyCount > 0L) {
            return true;
        }
        Long billCount = billMapper.selectCount(Wrappers.<com.bory.gad.expense.bill.domain.ExpenseBill>lambdaQuery()
                .eq(com.bory.gad.expense.bill.domain.ExpenseBill::getCompanyId, companyId)
                .eq(com.bory.gad.expense.bill.domain.ExpenseBill::getExpenseCategoryId, categoryId));
        if (billCount != null && billCount > 0L) {
            return true;
        }
        Long lineCount = billLineMapper.selectCount(Wrappers.<com.bory.gad.expense.bill.domain.ExpenseBillLine>lambdaQuery()
                .eq(com.bory.gad.expense.bill.domain.ExpenseBillLine::getExpenseCategoryId, categoryId));
        return lineCount != null && lineCount > 0L;
    }

    private void requireNoChildren(Long companyId, Long categoryId) {
        Long count = categoryMapper.selectCount(Wrappers.<ExpenseCategory>lambdaQuery()
                .eq(ExpenseCategory::getCompanyId, companyId)
                .eq(ExpenseCategory::getParentId, categoryId));
        if (count != null && count > 0L) {
            throw new ServiceException("存在下级分类时不允许调整上级分类");
        }
    }

    private void validateParentChain(Long companyId, Long categoryId, Long parentId) {
        if (parentId == null) {
            return;
        }
        if (categoryId != null && parentId.equals(categoryId)) {
            throw new ServiceException("上级分类不能选择自身或其下级");
        }
        Long cursor = parentId;
        int depth = 0;
        while (cursor != null) {
            if (categoryId != null && cursor.equals(categoryId)) {
                throw new ServiceException("上级分类不能选择自身或其下级");
            }
            ExpenseCategory node = categoryMapper.selectById(cursor);
            if (node == null || !companyId.equals(node.getCompanyId())) {
                throw new ServiceException("上级分类不存在或无权访问");
            }
            cursor = node.getParentId();
            depth++;
            if (depth > ExpenseBaseConstants.MAX_CATEGORY_DEPTH) {
                throw new ServiceException("费用分类层级过深");
            }
        }
    }

    private String buildPath(Long companyId, Long parentId, String categoryCode) {
        String base = "";
        if (parentId != null) {
            ExpenseCategory parent = categoryMapper.selectById(parentId);
            if (parent == null || !companyId.equals(parent.getCompanyId())) {
                throw new ServiceException("上级分类不存在或无权访问");
            }
            base = parent.getCategoryPath() == null ? "" : parent.getCategoryPath();
        }
        String path = base + "/" + categoryCode;
        if (path.length() > ExpenseBaseConstants.CATEGORY_PATH_MAX_LEN) {
            throw new ServiceException("费用分类路径超长");
        }
        return path;
    }

    private static boolean sameParent(Long first, Long second) {
        return first == null ? second == null : first.equals(second);
    }

    private static Fields normalizeFields(ExpenseCategoryUpsertRequest request) {
        Fields fields = new Fields();
        fields.categoryCode = ExpenseBaseSupport.requireText(request.getCategoryCode(),
                "费用分类编码", ExpenseBaseConstants.CATEGORY_CODE_MAX_LEN);
        fields.categoryName = ExpenseBaseSupport.requireText(request.getCategoryName(),
                "费用分类名称", ExpenseBaseConstants.CATEGORY_NAME_MAX_LEN);
        fields.parentId = ExpenseBaseSupport.optionalId(request.getParentId(), "上级分类ID");
        fields.expenseNature = request.getExpenseNature() == null
                ? ExpenseBaseConstants.NATURE_OPERATING
                : ExpenseBaseSupport.normalizeRequired(request.getExpenseNature(),
                        ExpenseBaseConstants.EXPENSE_NATURES, "费用性质");
        fields.defaultTaxRate = ExpenseBaseSupport.optionalTaxRate(request.getDefaultTaxRate(),
                "默认税率");
        fields.requiresInvoice = ExpenseBaseSupport.flag(request.getRequiresInvoice(), "是否要求发票");
        fields.requiresBudget = ExpenseBaseSupport.flag(request.getRequiresBudget(), "是否要求预算控制");
        fields.status = ExpenseBaseSupport.normalizeOptionalOrNull(request.getStatus(),
                ExpenseBaseConstants.CATEGORY_STATUSES, "费用分类状态");
        fields.sortOrder = ExpenseBaseSupport.integerNotNegative(request.getSortOrder(), 0,
                "排序号");
        fields.remark = ExpenseBaseSupport.textOrNull(request.getRemark(),
                ExpenseBaseConstants.REMARK_MAX_LEN, "备注");
        return fields;
    }

    private static String fingerprint(String action, Long companyId, Long categoryId, Fields fields,
                                      String reason) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(ExpenseBaseSupport.str(companyId));
        parts.add(ExpenseBaseSupport.str(categoryId));
        parts.add(fields.categoryCode);
        parts.add(fields.categoryName);
        parts.add(ExpenseBaseSupport.str(fields.parentId));
        parts.add(fields.expenseNature);
        parts.add(ExpenseBaseSupport.decimal(fields.defaultTaxRate));
        parts.add(ExpenseBaseSupport.str(fields.requiresInvoice));
        parts.add(ExpenseBaseSupport.str(fields.requiresBudget));
        parts.add(ExpenseBaseSupport.str(fields.status));
        parts.add(ExpenseBaseSupport.str(fields.sortOrder));
        parts.add(fields.remark);
        parts.add(reason);
        return RequestFingerprint.of(parts);
    }

    private static ExpenseCategory copy(ExpenseCategory source) {
        ExpenseCategory copy = new ExpenseCategory();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setCategoryCode(source.getCategoryCode());
        copy.setCategoryName(source.getCategoryName());
        copy.setParentId(source.getParentId());
        copy.setCategoryPath(source.getCategoryPath());
        copy.setExpenseNature(source.getExpenseNature());
        copy.setDefaultTaxRate(source.getDefaultTaxRate());
        copy.setRequiresInvoice(source.getRequiresInvoice());
        copy.setRequiresBudget(source.getRequiresBudget());
        copy.setStatus(source.getStatus());
        copy.setSortOrder(source.getSortOrder());
        copy.setRemark(source.getRemark());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedBy(source.getUpdatedBy());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    private ExpenseCategoryVO toVO(ExpenseCategory category) {
        ExpenseCategoryVO vo = new ExpenseCategoryVO();
        vo.setId(ValueFormats.id(category.getId()));
        vo.setCompanyId(ValueFormats.id(category.getCompanyId()));
        vo.setCategoryCode(category.getCategoryCode());
        vo.setCategoryName(category.getCategoryName());
        vo.setParentId(ValueFormats.id(category.getParentId()));
        vo.setCategoryPath(category.getCategoryPath());
        vo.setExpenseNature(category.getExpenseNature());
        vo.setDefaultTaxRate(ExpenseBaseSupport.decimal(category.getDefaultTaxRate()));
        vo.setRequiresInvoice(category.getRequiresInvoice());
        vo.setRequiresBudget(category.getRequiresBudget());
        vo.setStatus(category.getStatus());
        vo.setSortOrder(category.getSortOrder());
        vo.setRemark(category.getRemark());
        vo.setCreatedBy(ValueFormats.id(category.getCreatedBy()));
        vo.setCreatedAt(ExpenseBaseSupport.dateTime(category.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(category.getUpdatedBy()));
        vo.setUpdatedAt(ExpenseBaseSupport.dateTime(category.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String categoryCode;
        private String categoryName;
        private Long parentId;
        private String expenseNature;
        private BigDecimal defaultTaxRate;
        private Integer requiresInvoice;
        private Integer requiresBudget;
        private String status;
        private Integer sortOrder;
        private String remark;
    }
}
