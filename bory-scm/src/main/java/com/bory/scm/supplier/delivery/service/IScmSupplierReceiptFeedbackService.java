package com.bory.scm.supplier.delivery.service;

import java.util.List;

import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.ReceiptFeedbackRequest;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.ReceiptFeedbackVO;

public interface IScmSupplierReceiptFeedbackService
{
    List<ReceiptFeedbackVO> listByAsn(Long asnId);

    ReceiptFeedbackVO recordFeedback(ReceiptFeedbackRequest request);
}
