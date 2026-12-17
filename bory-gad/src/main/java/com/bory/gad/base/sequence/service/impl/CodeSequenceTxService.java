package com.bory.gad.base.sequence.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.base.sequence.domain.GadCodeSequence;
import com.bory.gad.base.sequence.mapper.GadCodeSequenceMapper;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * GAD 公共编码流水写事务。
 *
 * <p>并发生成编码必须在事务内通过 {@code SELECT ... FOR UPDATE} 行锁串行推进；
 * 流水只增不减、不回收、不提供物理删除。
 */
@Service
public class CodeSequenceTxService {

    private static final String LABEL = "编码流水";

    private final GadCodeSequenceMapper sequenceMapper;

    public CodeSequenceTxService(GadCodeSequenceMapper sequenceMapper) {
        this.sequenceMapper = sequenceMapper;
    }

    /** 新增流水：按 (sequenceKey, sequenceScope) 先查重再落库，并发唯一键冲突由调用方翻译。 */
    @Transactional(rollbackFor = Exception.class)
    public Long create(GadCodeSequence row) {
        GadCodeSequence existing = sequenceMapper.selectByScope(row.getSequenceKey(),
                row.getSequenceScope());
        if (existing != null) {
            throw new ServiceException("编码流水已存在：sequenceKey=" + row.getSequenceKey()
                    + "，sequenceScope=" + row.getSequenceScope());
        }
        sequenceMapper.insert(row);
        return row.getId();
    }

    /** 修改流水（编码前缀/步长）：id + versionNo CAS。 */
    @Transactional(rollbackFor = Exception.class)
    public void update(GadCodeSequence current, GadCodeSequence patch) {
        int rows = sequenceMapper.update(patch, Wrappers.<GadCodeSequence>lambdaUpdate()
                .eq(GadCodeSequence::getId, current.getId())
                .eq(GadCodeSequence::getVersionNo, current.getVersionNo()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
    }

    /**
     * 推进流水并生成新值：行锁读取 → 步长/当前值校验 → 防溢出递增 → CAS 写回。
     *
     * @return 更新后的流水实体（currentValue 为新值、versionNo 已递增）
     */
    @Transactional(rollbackFor = Exception.class)
    public GadCodeSequence advance(String sequenceKey, String sequenceScope, OperatorContext operator) {
        GadCodeSequence current = sequenceMapper.selectByScopeForUpdate(sequenceKey, sequenceScope);
        if (current == null) {
            throw new ServiceException("编码流水不存在：sequenceKey=" + sequenceKey
                    + "，sequenceScope=" + sequenceScope);
        }
        int step = current.getStepValue() == null ? 0 : current.getStepValue();
        if (step < 1) {
            throw new ServiceException("编码流水递增步长必须大于 0");
        }
        Long currentValue = current.getCurrentValue();
        if (currentValue == null || currentValue < 0L) {
            throw new ServiceException("编码流水当前值不能为负数");
        }
        long newValue;
        try {
            newValue = Math.addExact(currentValue, (long) step);
        } catch (ArithmeticException ex) {
            throw new ServiceException("编码流水已达上限");
        }
        int currentVersion = current.getVersionNo() == null ? 0 : current.getVersionNo();
        int newVersion = currentVersion + 1;
        LocalDateTime now = LocalDateTime.now();
        Long operatorId = operator == null ? null : operator.getOperatorId();
        GadCodeSequence patch = new GadCodeSequence();
        patch.setCurrentValue(newValue);
        patch.setVersionNo(newVersion);
        patch.setUpdatedBy(operatorId);
        patch.setUpdatedAt(now);
        int rows = sequenceMapper.update(patch, Wrappers.<GadCodeSequence>lambdaUpdate()
                .eq(GadCodeSequence::getId, current.getId())
                .eq(GadCodeSequence::getVersionNo, currentVersion));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        current.setCurrentValue(newValue);
        current.setVersionNo(newVersion);
        current.setUpdatedBy(operatorId);
        current.setUpdatedAt(now);
        return current;
    }
}
