package com.bory.gad.affair.history.service;

import com.bory.gad.affair.history.dto.AffairFileBindRequest;
import com.bory.gad.affair.history.dto.AffairFileUnbindRequest;
import com.bory.gad.affair.history.vo.AffairFileVO;

import java.util.List;

/** 行政事务档案附件关联服务（gad_admin_affair_file）。 */
public interface IAffairFileService {

    List<AffairFileVO> list(Long companyId, String businessType, Long businessId);

    String bind(AffairFileBindRequest request, String rawKey);

    void unbind(AffairFileUnbindRequest request, String rawKey);
}
