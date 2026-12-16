package com.bory.gad.visitor.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.visitor.dto.VisitorImportBatchRequest;
import com.bory.gad.visitor.dto.VisitorImportQuery;
import com.bory.gad.visitor.vo.VisitorImportBatchVO;

/** 访客历史台账导入（05.12）：上传预检 → 人工确认落档 / 取消。 */
public interface VisitorImportService {

    IPage<VisitorImportBatchVO> page(VisitorImportQuery query);

    VisitorImportBatchVO detail(Long companyId, Long id);

    /** 上传并逐行预检，返回批次ID（同键同指纹重放返回原批次ID）。 */
    Long create(VisitorImportBatchRequest request, String idempotencyKey);

    /** 确认导入：VALID 行生成访客档案，批次置 COMPLETED。 */
    void confirm(Long companyId, Long id, Integer version);

    /** 取消批次：仅 UPLOADED / PRECHECKED 可取消。 */
    void cancel(Long companyId, Long id, Integer version);
}
