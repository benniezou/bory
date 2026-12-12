package com.bory.fms.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.StringUtils;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmArReceipt;
import com.bory.fms.domain.dto.ArReceiptDetail;
import com.bory.fms.domain.dto.ArReceiptSaveRequest;
import com.bory.fms.mapper.FmArReceiptMapper;
import com.bory.fms.service.IFmArReceiptService;
import com.bory.fms.service.IFmArWriteoffService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.ArVoucherSupport;
import com.bory.fms.support.FmsAuditSupport;
import com.bory.system.number.service.BusinessNumberService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 应收收款单：过账 DR 1002 / CR 1122；红冲要求零核销 */
@Service
public class FmArReceiptServiceImpl implements IFmArReceiptService
{
    private final FmArReceiptMapper receiptMapper;
    private final IFmArWriteoffService writeoffService;
    private final ArVoucherSupport arVoucherSupport;
    private final BusinessNumberService businessNumberService;

    public FmArReceiptServiceImpl(FmArReceiptMapper receiptMapper, IFmArWriteoffService writeoffService,
            ArVoucherSupport arVoucherSupport, BusinessNumberService businessNumberService)
    {
        this.receiptMapper = receiptMapper;
        this.writeoffService = writeoffService;
        this.arVoucherSupport = arVoucherSupport;
        this.businessNumberService = businessNumberService;
    }

    @Override
    public IPage<FmArReceipt> selectPage(Page<FmArReceipt> page, FmArReceipt query,
            LocalDate beginDate, LocalDate endDate)
    {
        LambdaQueryWrapper<FmArReceipt> wrapper = new LambdaQueryWrapper<FmArReceipt>()
                .eq(FmArReceipt::getIsDeleted, 0)
                .like(StringUtils.isNotEmpty(query.getReceiptNo()), FmArReceipt::getReceiptNo,
                        query.getReceiptNo())
                .like(StringUtils.isNotEmpty(query.getCustomerName()), FmArReceipt::getCustomerName,
                        query.getCustomerName())
                .eq(StringUtils.isNotEmpty(query.getStatus()), FmArReceipt::getStatus, query.getStatus())
                .ge(beginDate != null, FmArReceipt::getReceiptDate, beginDate)
                .le(endDate != null, FmArReceipt::getReceiptDate, endDate)
                .orderByDesc(FmArReceipt::getReceiptDate)
                .orderByDesc(FmArReceipt::getReceiptNo);
        return receiptMapper.selectPage(page, wrapper);
    }

    @Override
    public ArReceiptDetail selectDetail(Long id)
    {
        FmArReceipt receipt = requireReceipt(id);
        ArReceiptDetail detail = new ArReceiptDetail();
        detail.setReceipt(receipt);
        detail.setWriteoffs(writeoffService.selectByReceiptId(id));
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(ArReceiptSaveRequest request)
    {
        validateHeader(request);
        BigDecimal amount = AmountUtils.scale(request.getAmount());
        if (!AmountUtils.isPositive(amount))
        {
            throw new ServiceException("收款金额必须大于 0");
        }
        if (request.getId() == null)
        {
            return createReceipt(request, amount);
        }
        updateReceipt(request, amount);
        return request.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id)
    {
        FmArReceipt receipt = requireReceipt(id);
        if (!FmsConstants.VOUCHER_DRAFT.equals(receipt.getStatus()))
        {
            throw new ServiceException("只有草稿收款单可以删除；已审核请先弃审（暂不支持），已过账请使用红字冲销");
        }
        int updated = receiptMapper.update(null, Wrappers.<FmArReceipt>lambdaUpdate()
                .eq(FmArReceipt::getId, id)
                .eq(FmArReceipt::getStatus, FmsConstants.VOUCHER_DRAFT)
                .set(FmArReceipt::getIsDeleted, 2)
                .set(FmArReceipt::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmArReceipt::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("收款单状态已被他人变更，删除失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void review(Long id)
    {
        requireReceipt(id);
        int updated = receiptMapper.update(null, Wrappers.<FmArReceipt>lambdaUpdate()
                .eq(FmArReceipt::getId, id)
                .eq(FmArReceipt::getStatus, FmsConstants.VOUCHER_DRAFT)
                .set(FmArReceipt::getStatus, FmsConstants.VOUCHER_REVIEWED)
                .set(FmArReceipt::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmArReceipt::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("只有草稿收款单可以审核，收款单状态可能已被他人变更");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void post(Long id)
    {
        FmArReceipt receipt = receiptMapper.selectForUpdate(id);
        if (receipt == null)
        {
            throw new ServiceException("收款单不存在或已被删除");
        }
        if (!FmsConstants.VOUCHER_REVIEWED.equals(receipt.getStatus()))
        {
            throw new ServiceException("只有已审核收款单可以过账，收款单状态可能已被他人变更");
        }
        Map<String, BigDecimal> variables = new HashMap<>();
        variables.put("amount", AmountUtils.scale(receipt.getAmount()));
        String summary = "应收收款 " + receipt.getReceiptNo() + " " + receipt.getCustomerName();
        Long voucherId = arVoucherSupport.postBusinessVoucher(FmsConstants.SOURCE_TYPE_AR_RECEIPT,
                receipt.getId(), receipt.getReceiptNo(), receipt.getReceiptDate(), summary, variables);
        int updated = receiptMapper.update(null, Wrappers.<FmArReceipt>lambdaUpdate()
                .eq(FmArReceipt::getId, id)
                .eq(FmArReceipt::getStatus, FmsConstants.VOUCHER_REVIEWED)
                .set(FmArReceipt::getStatus, FmsConstants.VOUCHER_POSTED)
                .set(FmArReceipt::getVoucherId, voucherId)
                .set(FmArReceipt::getPostedAt, LocalDateTime.now())
                .set(FmArReceipt::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmArReceipt::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("收款单状态已被他人变更，过账失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long reverse(Long id, String reason)
    {
        FmArReceipt receipt = receiptMapper.selectForUpdate(id);
        if (receipt == null)
        {
            throw new ServiceException("收款单不存在或已被删除");
        }
        if (!FmsConstants.VOUCHER_POSTED.equals(receipt.getStatus()))
        {
            throw new ServiceException("只有已过账收款单可以红冲");
        }
        if (!AmountUtils.isZero(receipt.getAppliedAmount()))
        {
            throw new ServiceException("收款单已发生核销，需先反核销全部核销记录才能红冲");
        }
        Long reversalVoucherId = arVoucherSupport.reverseVoucher(receipt.getVoucherId(), reason);
        int updated = receiptMapper.update(null, Wrappers.<FmArReceipt>lambdaUpdate()
                .eq(FmArReceipt::getId, id)
                .eq(FmArReceipt::getStatus, FmsConstants.VOUCHER_POSTED)
                .set(FmArReceipt::getStatus, FmsConstants.VOUCHER_REVERSED)
                .set(FmArReceipt::getReversalVoucherId, reversalVoucherId)
                .set(FmArReceipt::getReversedAt, LocalDateTime.now())
                .set(FmArReceipt::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmArReceipt::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("收款单状态已被他人变更，红冲失败");
        }
        return reversalVoucherId;
    }

    private Long createReceipt(ArReceiptSaveRequest request, BigDecimal amount)
    {
        String requestId = request.getRequestId() == null ? null : request.getRequestId().trim();
        if (StringUtils.isNotEmpty(requestId))
        {
            FmArReceipt existing = findByRequestId(requestId);
            if (existing != null)
            {
                return existing.getId();
            }
        }
        Map<String, Object> numberContext = new HashMap<>();
        numberContext.put("businessDate", request.getReceiptDate());
        String receiptNo = businessNumberService.generate(FmsConstants.NUMBER_AR_RECEIPT, numberContext);

        FmArReceipt receipt = new FmArReceipt();
        receipt.setReceiptNo(receiptNo);
        receipt.setRequestId(requestId);
        applyHeader(receipt, request, amount);
        receipt.setStatus(FmsConstants.VOUCHER_DRAFT);
        receipt.setIsDeleted(0);
        FmsAuditSupport.stampCreate(receipt);
        try
        {
            receiptMapper.insert(receipt);
        }
        catch (DataIntegrityViolationException e)
        {
            FmArReceipt existing = StringUtils.isNotEmpty(requestId) ? findByRequestId(requestId) : null;
            if (existing != null)
            {
                return existing.getId();
            }
            throw e;
        }
        return receipt.getId();
    }

    private FmArReceipt findByRequestId(String requestId)
    {
        return receiptMapper.selectOne(new LambdaQueryWrapper<FmArReceipt>()
                .eq(FmArReceipt::getRequestId, requestId)
                .eq(FmArReceipt::getIsDeleted, 0)
                .last("LIMIT 1"));
    }

    private void updateReceipt(ArReceiptSaveRequest request, BigDecimal amount)
    {
        FmArReceipt existing = requireReceipt(request.getId());
        if (!FmsConstants.VOUCHER_DRAFT.equals(existing.getStatus()))
        {
            throw new ServiceException("只有草稿收款单可以编辑；已审核收款单暂不支持修改");
        }
        OptimisticLockUtils.requireVersion(request.getVersion(), "应收收款单");
        FmArReceipt update = new FmArReceipt();
        update.setId(existing.getId());
        applyHeader(update, request, amount);
        update.setVersion(request.getVersion());
        FmsAuditSupport.stampUpdate(update);
        OptimisticLockUtils.checkUpdated(receiptMapper.updateById(update), "应收收款单");
    }

    private void applyHeader(FmArReceipt receipt, ArReceiptSaveRequest request, BigDecimal amount)
    {
        receipt.setReceiptDate(request.getReceiptDate());
        receipt.setCustomerId(request.getCustomerId());
        receipt.setCustomerCode(StringUtils.isEmpty(request.getCustomerCode())
                ? null : request.getCustomerCode().trim());
        receipt.setCustomerName(request.getCustomerName().trim());
        receipt.setReceiptMethod(StringUtils.isEmpty(request.getReceiptMethod())
                ? null : request.getReceiptMethod().trim());
        receipt.setCurrencyCode(FmsConstants.CURRENCY_CNY);
        receipt.setExchangeRate(BigDecimal.ONE);
        receipt.setAmount(amount);
        receipt.setAppliedAmount(BigDecimal.ZERO.setScale(FmsConstants.AMOUNT_SCALE));
        receipt.setUnappliedAmount(amount);
        receipt.setRemark(request.getRemark());
    }

    private FmArReceipt requireReceipt(Long id)
    {
        FmArReceipt receipt = id == null ? null : receiptMapper.selectById(id);
        if (receipt == null || (receipt.getIsDeleted() != null && receipt.getIsDeleted() != 0))
        {
            throw new ServiceException("收款单不存在或已被删除");
        }
        return receipt;
    }

    private void validateHeader(ArReceiptSaveRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("请求不能为空");
        }
        if (request.getReceiptDate() == null)
        {
            throw new ServiceException("收款日期不能为空");
        }
        if (StringUtils.isEmpty(request.getCustomerName()))
        {
            throw new ServiceException("客户名称不能为空");
        }
        if (request.getAmount() == null)
        {
            throw new ServiceException("收款金额不能为空");
        }
        if (StringUtils.isNotEmpty(request.getCurrencyCode())
                && !FmsConstants.CURRENCY_CNY.equalsIgnoreCase(request.getCurrencyCode().trim()))
        {
            throw new ServiceException("第一期仅支持本位币 CNY，暂不支持外币收款");
        }
    }
}
