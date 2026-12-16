package com.bory.gad.visitor.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.visitor.dto.ExtensionQuery;
import com.bory.gad.visitor.dto.ExtensionRequest;
import com.bory.gad.visitor.vo.ExtensionVO;

/** 访客延期离厂（GAD-05 05.10）。 */
public interface VisitorExtensionService {

    IPage<ExtensionVO> page(ExtensionQuery query);

    Long create(ExtensionRequest request, String idempotencyKey);

    void approve(Long companyId, Long id, Integer version, String decision, String comment);
}
