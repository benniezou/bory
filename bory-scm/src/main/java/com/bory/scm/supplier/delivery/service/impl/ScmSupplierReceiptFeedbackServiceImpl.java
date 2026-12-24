package com.bory.scm.supplier.delivery.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.scm.supplier.delivery.constants.ScmSupplierDeliveryConstants;
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsn;
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsnLine;
import com.bory.scm.supplier.delivery.domain.ScmSupplierReceiptFeedback;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.ReceiptFeedbackRequest;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierAsnLineMapper;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierAsnMapper;
import com.bory.scm.supplier.delivery.mapper.ScmSupplierReceiptFeedbackMapper;
import com.bory.scm.supplier.delivery.service.IScmSupplierReceiptFeedbackService;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.ReceiptFeedbackVO;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport;

@Service
public class ScmSupplierReceiptFeedbackServiceImpl implements IScmSupplierReceiptFeedbackService
{
    private final ScmSupplierReceiptFeedbackMapper feedbackMapper;
    private final ScmSupplierAsnMapper asnMapper;
    private final ScmSupplierAsnLineMapper lineMapper;
    private final ScmNumberService numberService;

    public ScmSupplierReceiptFeedbackServiceImpl(
            ScmSupplierReceiptFeedbackMapper feedbackMapper, ScmSupplierAsnMapper asnMapper,
            ScmSupplierAsnLineMapper lineMapper, ScmNumberService numberService)
    {
        this.feedbackMapper = feedbackMapper;
        this.asnMapper = asnMapper;
        this.lineMapper = lineMapper;
        this.numberService = numberService;
    }

    @Override
    public List<ReceiptFeedbackVO> listByAsn(Long asnId)
    {
        List<ScmSupplierReceiptFeedback> list = feedbackMapper.selectByAsnId(asnId);
        return list == null ? List.of()
                : list.stream().map(ReceiptFeedbackVO::from).toList();
    }

    @Override
    @Transactional
    public ReceiptFeedbackVO recordFeedback(ReceiptFeedbackRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("收货反馈请求不能为空");
        }
        if (request.asnId() == null || request.asnLineId() == null)
        {
            throw new ServiceException("ASN和ASN明细不能为空");
        }
        String sourceSystem = ScmSupplierConstants.upperOrNull(request.sourceSystem());
        if (sourceSystem == null)
        {
            throw new ServiceException("来源系统不能为空");
        }
        if (StringUtils.isBlank(request.sourceEventId())
                || StringUtils.isBlank(request.wmsReceiptId())
                || StringUtils.isBlank(request.wmsReceiptLineId()))
        {
            throw new ServiceException("来源事件ID和WMS收货标识不能为空");
        }
        String sourceEventId = request.sourceEventId().trim();
        ScmSupplierReceiptFeedback existing = feedbackMapper.selectBySourceEvent(sourceSystem,
                sourceEventId);
        if (existing != null)
        {
            return ReceiptFeedbackVO.from(existing);
        }
        if (request.receivedAt() == null)
        {
            throw new ServiceException("实际收货时间不能为空");
        }
        if (request.receivedQuantity() == null
                || request.receivedQuantity().compareTo(BigDecimal.ZERO) < 0)
        {
            throw new ServiceException("本次收货数量不能小于0");
        }
        if (request.acceptedQuantity() != null
                && request.acceptedQuantity().compareTo(BigDecimal.ZERO) < 0)
        {
            throw new ServiceException("合格接收数量不能小于0");
        }
        if (request.rejectedQuantity() != null
                && request.rejectedQuantity().compareTo(BigDecimal.ZERO) < 0)
        {
            throw new ServiceException("不合格数量不能小于0");
        }
        BigDecimal accepted = request.acceptedQuantity() == null ? BigDecimal.ZERO
                : request.acceptedQuantity();
        BigDecimal rejected = request.rejectedQuantity() == null ? BigDecimal.ZERO
                : request.rejectedQuantity();
        if (accepted.add(rejected).compareTo(request.receivedQuantity()) > 0)
        {
            throw new ServiceException("合格数量与不合格数量之和不能超过本次收货数量");
        }
        String status = ScmSupplierDeliveryConstants.requireOneOf(request.receiptStatus(),
                ScmSupplierDeliveryConstants.RECEIPT_STATUSES, "收货处理状态");
        ScmSupplierAsn asn = asnMapper.selectById(request.asnId());
        if (asn == null)
        {
            throw new ServiceException("ASN不存在", HttpStatus.NOT_FOUND);
        }
        ScmSupplierAsnLine line = lineMapper.selectById(request.asnLineId());
        if (line == null || !request.asnId().equals(line.getAsnId()))
        {
            throw new ServiceException("ASN明细与ASN不匹配");
        }
        LocalDateTime now = LocalDateTime.now();
        Long id = IdWorker.getId();
        ScmSupplierReceiptFeedback feedback = new ScmSupplierReceiptFeedback();
        feedback.setId(id);
        feedback.setFeedbackCode(numberService.next(
                ScmSupplierDeliveryConstants.NUMBER_RULE_RECEIPT_FEEDBACK, id));
        feedback.setAsnId(asn.getId());
        feedback.setAsnLineId(line.getId());
        feedback.setSupplierOrderId(asn.getSupplierOrderId());
        feedback.setOrderLineId(line.getOrderLineId());
        feedback.setSourceSystem(sourceSystem);
        feedback.setSourceEventId(sourceEventId);
        feedback.setWmsReceiptId(request.wmsReceiptId().trim());
        feedback.setWmsReceiptLineId(request.wmsReceiptLineId().trim());
        feedback.setSourceVersion(ScmSupplierConstants.trimToNull(request.sourceVersion()));
        feedback.setReceivedQuantity(request.receivedQuantity());
        feedback.setAcceptedQuantity(request.acceptedQuantity());
        feedback.setRejectedQuantity(request.rejectedQuantity());
        feedback.setReceiptStatus(status);
        feedback.setReceivedAt(request.receivedAt());
        feedback.setProcessedAt(now);
        feedback.setFeedbackSnapshot(ScmSnapshotSupport.build(request).json());
        feedback.setCreatedAt(now);
        try
        {
            feedbackMapper.insert(feedback);
        }
        catch (DuplicateKeyException ex)
        {
            ScmSupplierReceiptFeedback replay = feedbackMapper.selectBySourceEvent(sourceSystem,
                    sourceEventId);
            if (replay != null)
            {
                return ReceiptFeedbackVO.from(replay);
            }
            throw new ServiceException("收货反馈事件重复", HttpStatus.CONFLICT);
        }
        return ReceiptFeedbackVO.from(feedback);
    }
}
