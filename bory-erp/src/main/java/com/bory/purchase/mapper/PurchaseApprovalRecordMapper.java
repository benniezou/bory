package com.bory.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.purchase.domain.PurchaseApprovalRecord;

/**
 * 采购单据审批留痕 Mapper
 * <p>
 * 流水只追加、不回改；查询按 (doc_type, doc_id) 走索引倒序取全量。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public interface PurchaseApprovalRecordMapper extends BaseMapper<PurchaseApprovalRecord>
{
}
