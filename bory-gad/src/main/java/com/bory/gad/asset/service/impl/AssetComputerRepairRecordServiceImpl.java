package com.bory.gad.asset.service.impl;

import com.bory.gad.asset.domain.AssetComputerRepairRecord;
import com.bory.gad.asset.mapper.AssetComputerRepairRecordMapper;
import com.bory.gad.asset.service.IAssetComputerRepairRecordService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class AssetComputerRepairRecordServiceImpl implements IAssetComputerRepairRecordService {

    private final AssetComputerRepairRecordMapper repairRecordMapper;

    public AssetComputerRepairRecordServiceImpl(AssetComputerRepairRecordMapper repairRecordMapper) {
        this.repairRecordMapper = repairRecordMapper;
    }

    @Override
    public List<AssetComputerRepairRecord> listRepairRecords(AssetComputerRepairRecord query) {
        return repairRecordMapper.selectList(buildQueryWrapper(query));
    }

    @Override
    public IPage<AssetComputerRepairRecord> pageRepairRecords(Page<AssetComputerRepairRecord> page, AssetComputerRepairRecord query) {
        return repairRecordMapper.selectPage(page, buildQueryWrapper(query));
    }

    private LambdaQueryWrapper<AssetComputerRepairRecord> buildQueryWrapper(AssetComputerRepairRecord query) {
        LambdaQueryWrapper<AssetComputerRepairRecord> wrapper = new LambdaQueryWrapper<>();
        if (query != null) {
            if (query.getCompanyId() != null) wrapper.eq(AssetComputerRepairRecord::getCompanyId, query.getCompanyId());
            if (query.getFactoryId() != null) wrapper.eq(AssetComputerRepairRecord::getFactoryId, query.getFactoryId());
            if (StringUtils.hasText(query.getRepairNo())) wrapper.like(AssetComputerRepairRecord::getRepairNo, query.getRepairNo().trim());
            if (query.getComputerId() != null) wrapper.eq(AssetComputerRepairRecord::getComputerId, query.getComputerId());
            if (query.getAssetId() != null) wrapper.eq(AssetComputerRepairRecord::getAssetId, query.getAssetId());
            if (query.getReportUserId() != null) wrapper.eq(AssetComputerRepairRecord::getReportUserId, query.getReportUserId());
            if (query.getRepairUserId() != null) wrapper.eq(AssetComputerRepairRecord::getRepairUserId, query.getRepairUserId());
            if (StringUtils.hasText(query.getFaultType())) wrapper.eq(AssetComputerRepairRecord::getFaultType, query.getFaultType().trim());
            if (StringUtils.hasText(query.getRepairResult())) wrapper.eq(AssetComputerRepairRecord::getRepairResult, query.getRepairResult().trim());
            if (StringUtils.hasText(query.getRepairStatus())) wrapper.eq(AssetComputerRepairRecord::getRepairStatus, query.getRepairStatus().trim());
        }
        wrapper.orderByDesc(AssetComputerRepairRecord::getReportDate).orderByDesc(AssetComputerRepairRecord::getId);
        return wrapper;
    }

    @Override
    public AssetComputerRepairRecord getRepairRecordById(Long id) {
        if (id == null) throw new ServiceException("维修单ID不能为空");
        AssetComputerRepairRecord record = repairRecordMapper.selectById(id);
        if (record == null) throw new ServiceException("电脑维修单不存在: " + id);
        return record;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRepairRecord(AssetComputerRepairRecord record) {
        if (record == null) throw new ServiceException("维修单参数不能为空");
        validateForCreate(record);
        checkRepairNoUnique(record.getRepairNo().trim(), null);

        if (record.getCompanyId() == null) record.setCompanyId(0L);
        if (record.getFactoryId() == null) record.setFactoryId(0L);
        if (!StringUtils.hasText(record.getPlantCode())) record.setPlantCode("");
        record.setRepairNo(record.getRepairNo().trim());
        if (record.getReportDate() == null) record.setReportDate(LocalDateTime.now());
        if (!StringUtils.hasText(record.getRepairStatus())) {
            record.setRepairStatus("PENDING");
        } else {
            record.setRepairStatus(record.getRepairStatus().trim());
        }
        if (record.getVersion() == null) record.setVersion(0);

        repairRecordMapper.insert(record);
        return record.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateRepairRecord(AssetComputerRepairRecord incoming) {
        if (incoming == null || incoming.getId() == null) throw new ServiceException("更新时维修单ID不能为空");
        AssetComputerRepairRecord existing = getRepairRecordById(incoming.getId());

        OptimisticLockUtils.requireVersion(incoming.getVersion(), "电脑维修单");

        if (StringUtils.hasText(incoming.getRepairNo())) {
            String trimmedNo = incoming.getRepairNo().trim();
            checkRepairNoUnique(trimmedNo, existing.getId());
            existing.setRepairNo(trimmedNo);
        }
        if (incoming.getCompanyId() != null) existing.setCompanyId(incoming.getCompanyId());
        if (incoming.getFactoryId() != null) existing.setFactoryId(incoming.getFactoryId());
        if (incoming.getPlantCode() != null) existing.setPlantCode(incoming.getPlantCode());
        if (incoming.getComputerId() != null) existing.setComputerId(incoming.getComputerId());
        if (incoming.getAssetId() != null) existing.setAssetId(incoming.getAssetId());
        if (incoming.getReportUserId() != null) existing.setReportUserId(incoming.getReportUserId());
        if (incoming.getReportDate() != null) existing.setReportDate(incoming.getReportDate());
        existing.setFaultType(incoming.getFaultType());
        if (StringUtils.hasText(incoming.getFaultDescription())) existing.setFaultDescription(incoming.getFaultDescription());
        existing.setFaultImage(incoming.getFaultImage());
        existing.setRepairMethod(incoming.getRepairMethod());
        existing.setRepairUserId(incoming.getRepairUserId());
        existing.setRepairStartTime(incoming.getRepairStartTime());
        existing.setRepairEndTime(incoming.getRepairEndTime());
        validateRepairCost(incoming.getRepairCost());
        existing.setRepairCost(incoming.getRepairCost());
        existing.setReplacementParts(incoming.getReplacementParts());
        existing.setRepairResult(incoming.getRepairResult());
        if (StringUtils.hasText(incoming.getRepairStatus())) existing.setRepairStatus(incoming.getRepairStatus().trim());
        existing.setAcceptanceUserId(incoming.getAcceptanceUserId());
        existing.setAcceptanceTime(incoming.getAcceptanceTime());
        existing.setRemark(incoming.getRemark());
        if (incoming.getUpdateBy() != null) existing.setUpdateBy(incoming.getUpdateBy());

        OptimisticLockUtils.checkUpdated(repairRecordMapper.updateById(existing), "电脑维修单");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteRepairRecords(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw new ServiceException("待删除维修单ID列表不能为空");
        return repairRecordMapper.deleteBatchIds(ids) > 0;
    }

    private void validateForCreate(AssetComputerRepairRecord record) {
        if (!StringUtils.hasText(record.getRepairNo())) throw new ServiceException("维修单号不能为空");
        if (record.getComputerId() == null) throw new ServiceException("电脑ID不能为空");
        if (record.getAssetId() == null) throw new ServiceException("统一资产ID不能为空");
        if (record.getReportUserId() == null) throw new ServiceException("报修人ID不能为空");
        if (!StringUtils.hasText(record.getFaultDescription())) throw new ServiceException("故障描述不能为空");
        validateRepairCost(record.getRepairCost());
    }

    private void validateRepairCost(BigDecimal repairCost) {
        if (repairCost != null && repairCost.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("维修费用不能小于 0");
        }
    }

    private void checkRepairNoUnique(String repairNo, Long excludeId) {
        LambdaQueryWrapper<AssetComputerRepairRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AssetComputerRepairRecord::getRepairNo, repairNo);
        if (excludeId != null) wrapper.ne(AssetComputerRepairRecord::getId, excludeId);
        if (repairRecordMapper.selectCount(wrapper) > 0) {
            throw new ServiceException("维修单号已存在: " + repairNo);
        }
    }
}
