package com.bory.outsource.service.impl;

import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.outsource.domain.OsOrderDetail;
import com.bory.outsource.domain.OsQcRecord;
import com.bory.outsource.domain.OsReceipt;
import com.bory.outsource.domain.OsReceiptDetail;
import com.bory.outsource.domain.dto.OsQcJudgeDTO;
import com.bory.outsource.domain.vo.OsQcRecordDetailVO;
import com.bory.outsource.mapper.OsOrderDetailMapper;
import com.bory.outsource.mapper.OsQcRecordMapper;
import com.bory.outsource.mapper.OsReceiptDetailMapper;
import com.bory.outsource.mapper.OsReceiptMapper;
import com.bory.outsource.service.IOutsourceQcService;
import com.bory.outsource.service.SubcontractPassProcessor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 委外质检服务实现。
 * <p>判定入口只负责记录行锁与重复判定守卫，数量守恒、库存转换、倒冲、模次与费用
 * 全部委托统一放行处理器，保证需检与免检两条路径行为一致。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class OutsourceQcServiceImpl implements IOutsourceQcService
{
    private static final String QC_RESULT_PENDING = "PENDING";

    @Autowired
    private OsQcRecordMapper qcRecordMapper;

    @Autowired
    private OsReceiptMapper receiptMapper;

    @Autowired
    private OsReceiptDetailMapper receiptDetailMapper;

    @Autowired
    private OsOrderDetailMapper orderDetailMapper;

    @Autowired
    private SubcontractPassProcessor subcontractPassProcessor;

    @Override
    public IPage<OsQcRecord> selectQcPage(Page<OsQcRecord> page, OsQcRecord query)
    {
        OsQcRecord q = query == null ? new OsQcRecord() : query;
        LambdaQueryWrapper<OsQcRecord> wrapper = new LambdaQueryWrapper<OsQcRecord>()
                .eq(q.getOrderId() != null, OsQcRecord::getOrderId, q.getOrderId())
                .eq(StringUtils.hasText(q.getQcResult()), OsQcRecord::getQcResult, q.getQcResult());
        if (StringUtils.hasText(q.getQcNo()))
        {
            wrapper.like(OsQcRecord::getQcNo, q.getQcNo().trim());
        }
        Map<String, Object> params = q.getParams();
        Object receiptNo = params.get("receiptNo");
        if (receiptNo != null && StringUtils.hasText(String.valueOf(receiptNo)))
        {
            wrapper.likeRight(OsQcRecord::getQcNo, String.valueOf(receiptNo).trim() + "-QC");
        }
        wrapper.orderByDesc(OsQcRecord::getGmtCreate).orderByDesc(OsQcRecord::getId);
        return qcRecordMapper.selectPage(page, wrapper);
    }

    @Override
    public OsQcRecordDetailVO selectQcDetail(Long id)
    {
        OsQcRecord record = requireRecord(id);
        OsQcRecordDetailVO vo = new OsQcRecordDetailVO();
        vo.setRecord(record);
        vo.setReceipt(receiptMapper.selectById(record.getReceiptId()));
        vo.setReceiptDetail(receiptDetailMapper.selectById(record.getReceiptDetailId()));
        vo.setOrderDetail(orderDetailMapper.selectById(record.getOrderDetailId()));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void judge(Long id, OsQcJudgeDTO dto, String operator)
    {
        if (dto == null)
        {
            throw new ServiceException("OS_QC_JUDGE_REQUIRED: 质检判定参数不能为空");
        }
        OsQcRecord record = lockRecord(id);
        if (!QC_RESULT_PENDING.equals(record.getQcResult()) || record.getInspectTime() != null)
        {
            throw new ServiceException("OS_QC_ALREADY_JUDGED: 该质检记录已判定，不允许重复提交");
        }
        subcontractPassProcessor.release(record, dto, operator);
    }

    private OsQcRecord requireRecord(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("OS_QC_ID_REQUIRED: 质检记录ID不能为空");
        }
        OsQcRecord record = qcRecordMapper.selectById(id);
        if (record == null)
        {
            throw new ServiceException("OS_QC_NOT_FOUND: 质检记录不存在");
        }
        return record;
    }

    private OsQcRecord lockRecord(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("OS_QC_ID_REQUIRED: 质检记录ID不能为空");
        }
        OsQcRecord record = qcRecordMapper.selectByIdForUpdate(id);
        if (record == null)
        {
            throw new ServiceException("OS_QC_NOT_FOUND: 质检记录不存在");
        }
        return record;
    }
}
