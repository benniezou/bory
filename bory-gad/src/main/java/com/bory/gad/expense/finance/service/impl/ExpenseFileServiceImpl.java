package com.bory.gad.expense.finance.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.expense.bill.domain.ExpenseBill;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import com.bory.gad.expense.finance.constants.ExpenseFinanceConstants;
import com.bory.gad.expense.finance.domain.ExpenseFile;
import com.bory.gad.expense.finance.dto.ExpenseFileBindRequest;
import com.bory.gad.expense.finance.dto.ExpenseFileQuery;
import com.bory.gad.expense.finance.mapper.ExpenseFileMapper;
import com.bory.gad.expense.finance.service.IExpenseFileService;
import com.bory.gad.expense.finance.vo.ExpenseFileVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 行政费用附件关联编排（gad_expense_file）：
 * 费用单须同公司存在且明确存在；file_relation_id 必填正整数；file_category 取固定枚举；
 * (company_id, expense_id, file_relation_id) 唯一：已 ACTIVE 重复绑定拒绝，已解绑 INACTIVE 可重新绑定回 ACTIVE；
 * 解绑仅 ACTIVE → INACTIVE 且重复解绑拒绝；公司隔离列表/详情；不物理删除，写审计与幂等记录。
 */
@Service
public class ExpenseFileServiceImpl implements IExpenseFileService {

    private static final String BIZ = ExpenseFinanceConstants.BIZ_FILE;

    private final ExpenseFileTxService txService;

    private final ExpenseFileMapper fileMapper;

    private final ExpenseBillMapper billMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ExpenseFileServiceImpl(ExpenseFileTxService txService,
                                  ExpenseFileMapper fileMapper,
                                  ExpenseBillMapper billMapper,
                                  IdempotencyGuard idempotencyGuard,
                                  CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.fileMapper = fileMapper;
        this.billMapper = billMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ExpenseFileVO> page(ExpenseFileQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseFinanceSupport.requireCompany(query.getCompanyId());
        ExpenseFinanceSupport.optionalId(query.getExpenseId(), "费用单ID");
        String category = StringUtils.hasText(query.getFileCategory())
                ? ExpenseFinanceSupport.normalizeOptionalOrNull(query.getFileCategory(),
                        ExpenseFinanceConstants.FILE_CATEGORIES, "附件分类") : null;
        String status = StringUtils.hasText(query.getRelationStatus())
                ? ExpenseFinanceSupport.normalizeOptionalOrNull(query.getRelationStatus(),
                        ExpenseFinanceConstants.FILE_STATUSES, "关联状态") : null;
        long pageNum = ExpenseFinanceSupport.pageNum(query.getPageNum());
        long pageSize = ExpenseFinanceSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ExpenseFile>lambdaQuery()
                .eq(ExpenseFile::getCompanyId, companyId)
                .eq(query.getExpenseId() != null, ExpenseFile::getExpenseId, query.getExpenseId())
                .eq(category != null, ExpenseFile::getFileCategory, category)
                .eq(status != null, ExpenseFile::getRelationStatus, status)
                .orderByDesc(ExpenseFile::getCreatedAt)
                .orderByDesc(ExpenseFile::getId);
        Page<ExpenseFile> page = new Page<>(pageNum, pageSize);
        IPage<ExpenseFile> source = fileMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ExpenseFileVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ExpenseFile> records = source.getRecords() == null
                ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ExpenseFileVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseFinanceSupport.requireCompany(companyId);
        Long fileId = ValueFormats.requireId(id, "附件关联ID");
        return toVO(requireAccessible(resolvedCompanyId, fileId));
    }

    @Override
    public String bind(ExpenseFileBindRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseFinanceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long expenseId = ValueFormats.requireId(request.getExpenseId(), "费用单ID");
        Long fileRelationId = ValueFormats.requireId(request.getFileRelationId(), "公共附件关系ID");
        String fileCategory = ExpenseFinanceSupport.normalizeRequired(request.getFileCategory(),
                ExpenseFinanceConstants.FILE_CATEGORIES, "附件分类");
        String reason = ExpenseFinanceSupport.reasonOrDefault(request.getReason(),
                ExpenseFinanceConstants.DEFAULT_FILE_BIND_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_BIND,
                ExpenseFinanceSupport.str(companyId),
                ExpenseFinanceSupport.str(expenseId),
                ExpenseFinanceSupport.str(fileRelationId),
                fileCategory,
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ExpenseBill bill = billMapper.selectById(expenseId);
        if (bill == null || !companyId.equals(bill.getCompanyId())) {
            throw new ServiceException("费用单不存在或无权访问");
        }
        ExpenseFile existing = fileMapper.selectOne(Wrappers.<ExpenseFile>lambdaQuery()
                .eq(ExpenseFile::getCompanyId, companyId)
                .eq(ExpenseFile::getExpenseId, expenseId)
                .eq(ExpenseFile::getFileRelationId, fileRelationId));
        if (existing != null) {
            if (ExpenseFinanceConstants.FILE_STATUS_ACTIVE.equals(existing.getRelationStatus())) {
                throw new ServiceException("费用附件关联已存在，请勿重复绑定");
            }
            ExpenseFile rebound = txService.rebind(existing, fileCategory, reason, operator, key,
                    fingerprint);
            return String.valueOf(rebound.getId());
        }
        ExpenseFile file = new ExpenseFile();
        file.setCompanyId(companyId);
        file.setExpenseId(expenseId);
        file.setFileRelationId(fileRelationId);
        file.setFileCategory(fileCategory);
        return String.valueOf(txService.bindNew(file, reason, operator, key, fingerprint));
    }

    @Override
    public ExpenseFileVO unbind(Long companyId, Long id, String rawReason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseFinanceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long fileId = ValueFormats.requireId(id, "附件关联ID");
        String reason = ExpenseFinanceSupport.reasonOrDefault(rawReason,
                ExpenseFinanceConstants.DEFAULT_FILE_UNBIND_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_UNBIND,
                ExpenseFinanceSupport.str(resolvedCompanyId),
                ExpenseFinanceSupport.str(fileId),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return toVO(requireAccessible(resolvedCompanyId, replayed));
        }
        ExpenseFile current = requireAccessible(resolvedCompanyId, fileId);
        if (!ExpenseFinanceConstants.FILE_STATUS_ACTIVE.equals(current.getRelationStatus())) {
            throw new ServiceException("附件关联已解绑，不能重复解绑");
        }
        ExpenseFile updated = txService.unbind(current, reason, operator, key, fingerprint);
        return toVO(updated);
    }

    private ExpenseFile requireAccessible(Long companyId, Long fileId) {
        ExpenseFile file = fileMapper.selectById(fileId);
        if (file == null || companyId == null || !companyId.equals(file.getCompanyId())) {
            throw new ServiceException("附件关联不存在");
        }
        return file;
    }

    private ExpenseFileVO toVO(ExpenseFile file) {
        ExpenseFileVO vo = new ExpenseFileVO();
        vo.setId(ExpenseFinanceSupport.id(file.getId()));
        vo.setCompanyId(ExpenseFinanceSupport.id(file.getCompanyId()));
        vo.setExpenseId(ExpenseFinanceSupport.id(file.getExpenseId()));
        vo.setFileRelationId(ExpenseFinanceSupport.id(file.getFileRelationId()));
        vo.setFileCategory(file.getFileCategory());
        vo.setRelationStatus(file.getRelationStatus());
        vo.setCreatedBy(ExpenseFinanceSupport.id(file.getCreatedBy()));
        vo.setCreatedAt(ExpenseFinanceSupport.dateTime(file.getCreatedAt()));
        return vo;
    }
}
