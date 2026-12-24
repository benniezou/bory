package com.bory.fms.ar.service.impl;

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
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.ar.domain.ArReceipt;
import com.bory.fms.ar.domain.dto.ArReceiptDetail;
import com.bory.fms.ar.domain.dto.ArReceiptSaveRequest;
import com.bory.fms.ar.mapper.ArReceiptMapper;
import com.bory.fms.ar.service.IArReceiptService;
import com.bory.fms.ar.service.IArWriteoffService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.ar.support.ArVoucherSupport;
import com.bory.fms.support.AuditSupport;
import com.bory.system.number.service.BusinessNumberService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 应收收款单：过账 DR 1002 / CR 1122；红冲要求零核销 */
@Service
public class ArReceiptServiceImpl implements IArReceiptService
{
    private final ArReceiptMapper receiptMapper;
    private final IArWriteoffService writeoffService;
    private final ArVoucherSupport arVoucherSupport;
    private final BusinessNumberService businessNumberService;

    public ArReceiptServiceImpl(ArReceiptMapper receiptMapper, IArWriteoffService writeoffService,
            ArVoucherSupport arVoucherSupport, BusinessNumberService businessNumberService)
    {
        this.receiptMapper = receiptMapper;
        this.writeoffService = writeoffService;
        this.arVoucherSupport = arVoucherSupport;
        this.businessNumberService = businessNumberService;
    }

    @Override
    public IPage<ArReceipt> selectPage(Page<ArReceipt> page, ArReceipt query,
            LocalDate beginDate, LocalDate endDate)
    {
        LambdaQueryWrapper<ArReceipt> wrapper = new LambdaQueryWrapper<ArReceipt>()
                .eq(ArReceipt::getIsDeleted, 0)
                .like(StringUtils.isNotEmpty(query.getReceiptNo()), ArReceipt::getReceiptNo,
                        query.getReceiptNo())
                .like(StringUtils.isNotEmpty(query.getCustomerName()), ArReceipt::getCustomerName,
                        query.getCustomerName())
                .eq(StringUtils.isNotEmpty(query.getStatus()), ArReceipt::getStatus, query.getStatus())
                .ge(beginDate != null, ArReceipt::getReceiptDate, beginDate)
                .le(endDate != null, ArReceipt::getReceiptDate, endDate)
                .orderByDesc(ArReceipt::getReceiptDate)
                .orderByDesc(ArReceipt::getReceiptNo);
        return receiptMapper.selectPage(page, wrapper);
    }

    @Override
    public ArReceiptDetail selectDetail(Long id)
    {
        ArReceipt receipt = requireReceipt(id);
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
        ArReceipt receipt = requireReceipt(id);
        if (!FinanceConstants.VOUCHER_DRAFT.equals(receipt.getStatus()))
        {
            throw new ServiceException("只有草稿收款单可以删除；已审核请先弃审（暂不支持），已过账请使用红字冲销");
        }
        int updated = receiptMapper.update(null, Wrappers.<ArReceipt>lambdaUpdate()
                .eq(ArReceipt::getId, id)
                .eq(ArReceipt::getStatus, FinanceConstants.VOUCHER_DRAFT)
                .set(ArReceipt::getIsDeleted, 2)
                .set(ArReceipt::getUpdateBy, AuditSupport.currentOperator())
                .set(ArReceipt::getUpdateByName, AuditSupport.currentOperatorName()));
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
        int updated = receiptMapper.update(null, Wrappers.<ArReceipt>lambdaUpdate()
                .eq(ArReceipt::getId, id)
                .eq(ArReceipt::getStatus, FinanceConstants.VOUCHER_DRAFT)
                .set(ArReceipt::getStatus, FinanceConstants.VOUCHER_REVIEWED)
                .set(ArReceipt::getUpdateBy, AuditSupport.currentOperator())
                .set(ArReceipt::getUpdateByName, AuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("只有草稿收款单可以审核，收款单状态可能已被他人变更");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void post(Long id)
    {
        ArReceipt receipt = receiptMapper.selectForUpdate(id);
        if (receipt == null)
        {
            throw new ServiceException("收款单不存在或已被删除");
        }
        if (!FinanceConstants.VOUCHER_REVIEWED.equals(receipt.getStatus()))
        {
            throw new ServiceException("只有已审核收款单可以过账，收款单状态可能已被他人变更");
        }
        Map<String, BigDecimal> variables = new HashMap<>();
        variables.put("amount", AmountUtils.scale(receipt.getAmount()));
        String summary = "应收收款 " + receipt.getReceiptNo() + " " + receipt.getCustomerName();
        Long voucherId = arVoucherSupport.postBusinessVoucher(FinanceConstants.SOURCE_TYPE_AR_RECEIPT,
                receipt.getId(), receipt.getReceiptNo(), receipt.getReceiptDate(), summary, variables,
                receipt.getAmount());
        int updated = receiptMapper.update(null, Wrappers.<ArReceipt>lambdaUpdate()
                .eq(ArReceipt::getId, id)
                .eq(ArReceipt::getStatus, FinanceConstants.VOUCHER_REVIEWED)
                .set(ArReceipt::getStatus, FinanceConstants.VOUCHER_POSTED)
                .set(ArReceipt::getVoucherId, voucherId)
                .set(ArReceipt::getPostedAt, LocalDateTime.now())
                .set(ArReceipt::getUpdateBy, AuditSupport.currentOperator())
                .set(ArReceipt::getUpdateByName, AuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("收款单状态已被他人变更，过账失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long reverse(Long id, String reason)
    {
        ArReceipt receipt = receiptMapper.selectForUpdate(id);
        if (receipt == null)
        {
            throw new ServiceException("收款单不存在或已被删除");
        }
        if (!FinanceConstants.VOUCHER_POSTED.equals(receipt.getStatus()))
        {
            throw new ServiceException("只有已过账收款单可以红冲");
        }
        if (!AmountUtils.isZero(receipt.getAppliedAmount()))
        {
            throw new ServiceException("收款单已发生核销，需先反核销全部核销记录才能红冲");
        }
        Long reversalVoucherId = arVoucherSupport.reverseVoucher(receipt.getVoucherId(), reason);
        int updated = receiptMapper.update(null, Wrappers.<ArReceipt>lambdaUpdate()
                .eq(ArReceipt::getId, id)
                .eq(ArReceipt::getStatus, FinanceConstants.VOUCHER_POSTED)
                .set(ArReceipt::getStatus, FinanceConstants.VOUCHER_REVERSED)
                .set(ArReceipt::getReversalVoucherId, reversalVoucherId)
                .set(ArReceipt::getReversedAt, LocalDateTime.now())
                .set(ArReceipt::getUpdateBy, AuditSupport.currentOperator())
                .set(ArReceipt::getUpdateByName, AuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("收款单状态已被他人变更，红冲失败");
        }
        return reversalVoucherId;
    }

    private Long createReceipt(ArReceiptSaveRequest request, BigDecimal amount)
    {
        Map<String, Object> numberContext = new HashMap<>();
        numberContext.put("businessDate", request.getReceiptDate());
        String receiptNo = businessNumberService.generate(FinanceConstants.NUMBER_AR_RECEIPT, numberContext);

        ArReceipt receipt = new ArReceipt();
        receipt.setReceiptNo(receiptNo);
        applyHeader(receipt, request, amount);
        receipt.setStatus(FinanceConstants.VOUCHER_DRAFT);
        receipt.setIsDeleted(0);
        AuditSupport.stampCreate(receipt);
        receiptMapper.insert(receipt);
        return receipt.getId();
    }

    private void updateReceipt(ArReceiptSaveRequest request, BigDecimal amount)
    {
        ArReceipt existing = requireReceipt(request.getId());
        if (!FinanceConstants.VOUCHER_DRAFT.equals(existing.getStatus()))
        {
            throw new ServiceException("只有草稿收款单可以编辑；已审核收款单暂不支持修改");
        }
        OptimisticLockUtils.requireVersion(request.getVersion(), "应收收款单");
        ArReceipt update = new ArReceipt();
        update.setId(existing.getId());
        applyHeader(update, request, amount);
        update.setVersion(request.getVersion());
        AuditSupport.stampUpdate(update);
        OptimisticLockUtils.checkUpdated(receiptMapper.updateById(update), "应收收款单");
    }

    private void applyHeader(ArReceipt receipt, ArReceiptSaveRequest request, BigDecimal amount)
    {
        receipt.setReceiptDate(request.getReceiptDate());
        receipt.setCustomerId(request.getCustomerId());
        receipt.setCustomerCode(StringUtils.isEmpty(request.getCustomerCode())
                ? null : request.getCustomerCode().trim());
        receipt.setCustomerName(request.getCustomerName().trim());
        receipt.setReceiptMethod(StringUtils.isEmpty(request.getReceiptMethod())
                ? null : request.getReceiptMethod().trim());
        receipt.setCurrencyCode(FinanceConstants.CURRENCY_CNY);
        receipt.setExchangeRate(BigDecimal.ONE);
        receipt.setAmount(amount);
        receipt.setAppliedAmount(BigDecimal.ZERO.setScale(FinanceConstants.AMOUNT_SCALE));
        receipt.setUnappliedAmount(amount);
        receipt.setRemark(request.getRemark());
    }

    private ArReceipt requireReceipt(Long id)
    {
        ArReceipt receipt = id == null ? null : receiptMapper.selectById(id);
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
                && !FinanceConstants.CURRENCY_CNY.equalsIgnoreCase(request.getCurrencyCode().trim()))
        {
            throw new ServiceException("第一期仅支持本位币 CNY，暂不支持外币收款");
        }
    }
}
