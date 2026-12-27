package com.bory.sop.service.impl;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.support.BusinessNumberGenerator;
import com.bory.sop.domain.SopTrainingRecord;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.mapper.SopTrainingRecordMapper;
import com.bory.sop.mapper.SopVersionMapper;
import com.bory.sop.service.ISopTrainingService;
import com.bory.sop.support.SopConstants;

/**
 * 培训记录服务实现（§3.1.13）：追加式留痕。
 * <p>recorded_by/recorded_time 服务端注入（自报无效）；轮次 uk(employee,version,round) 自动递增；
 * 内容哈希回填版本 contentHash，保证培训证据可关联到当时内容快照。</p>
 */
@Service
public class SopTrainingServiceImpl implements ISopTrainingService
{
    private static final BigDecimal SCORE_MAX = new BigDecimal("100");

    @Autowired
    private SopTrainingRecordMapper trainingMapper;

    @Autowired
    private SopVersionMapper versionMapper;

    @Autowired
    private BusinessNumberGenerator numberGenerator;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long record(SopTrainingRecord record, Long operatorId)
    {
        if (record.getEmployeeId() == null)
        {
            throw new ServiceException("被培训员工必填");
        }
        SopVersion version = versionMapper.selectById(record.getSopVersionId());
        if (version == null)
        {
            throw new ServiceException("SOP 版本不存在: " + record.getSopVersionId());
        }
        Date now = new Date();
        if (record.getTrainingTime() == null)
        {
            throw new ServiceException("培训时间必填");
        }
        if (record.getTrainingTime().after(now))
        {
            throw new ServiceException("培训时间不能晚于当前时间（登记为既往事实）");
        }
        if (record.getValidUntil() != null && !record.getValidUntil().after(record.getTrainingTime()))
        {
            throw new ServiceException("有效期截止必须晚于培训时间");
        }
        if (record.getAssessmentScore() != null
                && (record.getAssessmentScore().compareTo(BigDecimal.ZERO) < 0
                || record.getAssessmentScore().compareTo(SCORE_MAX) > 0))
        {
            throw new ServiceException("考核分数取值范围 0-100");
        }
        String result = record.getTrainingResult() == null
                ? null : record.getTrainingResult().toUpperCase();
        if (!"PASS".equals(result) && !"FAIL".equals(result))
        {
            throw new ServiceException("培训结论必须为 PASS/FAIL");
        }
        record.setTrainingResult(result);
        // 证据三件套：同空同有（CHECK 兜底，应用先拒给出可读消息）
        long evidenceFilled = (record.getEvidenceType() == null || record.getEvidenceType().isBlank() ? 0 : 1)
                + (record.getEvidenceRef() == null || record.getEvidenceRef().isBlank() ? 0 : 1)
                + (record.getEvidenceHash() == null || record.getEvidenceHash().isBlank() ? 0 : 1);
        if (evidenceFilled != 0 && evidenceFilled != 3)
        {
            throw new ServiceException("证据类型/引用/哈希必须同时填写或同时为空");
        }

        record.setId(null);
        record.setTrainingRecordCode(numberGenerator.next(SopConstants.NUMBER_SOP_TRAINING, record.getEmployeeId()));
        record.setTrainRound(nextRound(record.getEmployeeId(), record.getSopVersionId()));
        record.setSopContentHash(version.getContentHash());
        record.setRecordedBy(operatorId);
        record.setRecordedTime(now);
        trainingMapper.insert(record);
        return record.getId();
    }

    @Override
    public IPage<SopTrainingRecord> page(SopTrainingRecord query, int pageNum, int pageSize)
    {
        Page<SopTrainingRecord> page = new Page<>(Math.max(pageNum, 1),
                Math.min(Math.max(pageSize, 1), SopConstants.MAX_PAGE_SIZE));
        return trainingMapper.selectPage(page, Wrappers.<SopTrainingRecord>lambdaQuery()
                .eq(query.getEmployeeId() != null, SopTrainingRecord::getEmployeeId, query.getEmployeeId())
                .eq(query.getSopVersionId() != null, SopTrainingRecord::getSopVersionId, query.getSopVersionId())
                .eq(query.getTrainingResult() != null && !query.getTrainingResult().isBlank(),
                        SopTrainingRecord::getTrainingResult, query.getTrainingResult())
                .orderByDesc(SopTrainingRecord::getRecordedTime));
    }

    private int nextRound(Long employeeId, Long versionId)
    {
        List<SopTrainingRecord> last = trainingMapper.selectList(Wrappers.<SopTrainingRecord>lambdaQuery()
                .eq(SopTrainingRecord::getEmployeeId, employeeId)
                .eq(SopTrainingRecord::getSopVersionId, versionId)
                .orderByDesc(SopTrainingRecord::getTrainRound)
                .last("LIMIT 1"));
        return last.isEmpty() || last.get(0).getTrainRound() == null ? 1 : last.get(0).getTrainRound() + 1;
    }
}
