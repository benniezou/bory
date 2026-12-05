package com.bory.eam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.eam.domain.EamCalibrationRecord;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.dto.EamCalibrationRenewDTO;
import com.bory.eam.mapper.EamCalibrationRecordMapper;
import com.bory.eam.mapper.EamEquipmentMapper;
import com.bory.eam.service.IEamCalibrationRecordService;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 设备校准台账服务实现：状态按下次到期日实时计算，续期原地更新并重算到期日。
 *
 * @author bory
 * @date 2026-12-05
 */
@Service
public class EamCalibrationRecordServiceImpl implements IEamCalibrationRecordService
{
    private static final String STATUS_VALID = "VALID";
    private static final String STATUS_EXPIRING_SOON = "EXPIRING_SOON";
    private static final String STATUS_EXPIRED = "EXPIRED";

    /** 临期窗口：下次到期日在今天起 30 天内（含） */
    private static final int EXPIRING_SOON_DAYS = 30;

    private static final String EQUIP_SCRAPPED = "SCRAPPED";

    @Autowired
    private EamCalibrationRecordMapper recordMapper;

    @Autowired
    private EamEquipmentMapper equipmentMapper;

    @Override
    public List<EamCalibrationRecord> selectEamCalibrationRecordList(EamCalibrationRecord query)
    {
        EamCalibrationRecord cond = query == null ? new EamCalibrationRecord() : query;
        List<EamCalibrationRecord> list = recordMapper.selectList(buildQueryWrapper(cond));
        LocalDate today = LocalDate.now();
        list.forEach(r -> r.setStatus(resolveStatus(r.getNextCalDate(), today)));
        if (StringUtils.hasText(cond.getStatus()))
        {
            list.removeIf(r -> !cond.getStatus().equals(r.getStatus()));
        }
        return list;
    }

    @Override
    public IPage<EamCalibrationRecord> pageEamCalibrationRecordList(Page<EamCalibrationRecord> page,
            EamCalibrationRecord query)
    {
        EamCalibrationRecord cond = query == null ? new EamCalibrationRecord() : query;
        LocalDate today = LocalDate.now();
        // status 为计算列无法进 SQL：按状态筛选时先查出再内存过滤后重分页
        if (!StringUtils.hasText(cond.getStatus()))
        {
            IPage<EamCalibrationRecord> result = recordMapper.selectPage(page, buildQueryWrapper(cond));
            result.getRecords().forEach(r -> r.setStatus(resolveStatus(r.getNextCalDate(), today)));
            return result;
        }
        List<EamCalibrationRecord> matched = recordMapper.selectList(buildQueryWrapper(cond));
        matched.forEach(r -> r.setStatus(resolveStatus(r.getNextCalDate(), today)));
        matched.removeIf(r -> !cond.getStatus().equals(r.getStatus()));
        int from = (int) Math.min((page.getCurrent() - 1) * page.getSize(), matched.size());
        int to = (int) Math.min(from + page.getSize(), matched.size());
        page.setRecords(matched.subList(from, to));
        page.setTotal(matched.size());
        return page;
    }

    @Override
    public EamCalibrationRecord selectById(Long id)
    {
        EamCalibrationRecord record = recordMapper.selectById(id);
        if (record != null)
        {
            record.setStatus(resolveStatus(record.getNextCalDate(), LocalDate.now()));
        }
        return record;
    }

    @Override
    public int insertEamCalibrationRecord(EamCalibrationRecord record)
    {
        if (record == null || record.getEquipId() == null)
        {
            throw new ServiceException("设备不能为空");
        }
        validateCertNo(record.getCertNo());
        if (record.getLastCalDate() == null)
        {
            throw new ServiceException("上次校准日期不能为空");
        }
        validateCycle(record.getCalibrationCycleMonths());
        EamEquipment equipment = equipmentMapper.selectById(record.getEquipId());
        if (equipment == null)
        {
            throw new ServiceException("设备不存在: " + record.getEquipId());
        }
        if (EQUIP_SCRAPPED.equals(equipment.getStatus()))
        {
            throw new ServiceException("设备已报废，不能新建校准台账");
        }
        Long exists = recordMapper.selectCount(new LambdaQueryWrapper<EamCalibrationRecord>()
                .eq(EamCalibrationRecord::getEquipId, record.getEquipId()));
        if (exists != null && exists > 0)
        {
            throw new ServiceException("设备已存在校准台账，请使用续期");
        }
        record.setEquipCode(equipment.getEquipCode());
        record.setEquipName(equipment.getAssetName());
        // 继承设备归属维度，保证后续按公司/工厂统计口径一致
        record.setCompanyId(equipment.getCompanyId());
        record.setFactoryId(equipment.getFactoryId());
        record.setPlantCode(equipment.getPlantCode());
        record.setNextCalDate(record.getLastCalDate().plusMonths(record.getCalibrationCycleMonths()));
        try
        {
            return recordMapper.insert(record);
        }
        catch (DuplicateKeyException e)
        {
            // uk_cal_equip_active 并发兜底：预检查之间另一事务已插入同一设备的台账
            throw new ServiceException("设备已存在校准台账，请使用续期");
        }
    }

    @Override
    public int updateEamCalibrationRecord(EamCalibrationRecord record)
    {
        if (record == null || record.getId() == null)
        {
            throw new ServiceException("校准台账ID不能为空");
        }
        EamCalibrationRecord existing = recordMapper.selectById(record.getId());
        if (existing == null)
        {
            throw new ServiceException("校准台账不存在: " + record.getId());
        }
        // 台账与设备一一绑定：设备快照不可变更，归属维度随之保留
        if (record.getCertNo() != null)
        {
            validateCertNo(record.getCertNo());
            existing.setCertNo(record.getCertNo());
        }
        if (record.getCalibrationCycleMonths() != null)
        {
            validateCycle(record.getCalibrationCycleMonths());
            existing.setCalibrationCycleMonths(record.getCalibrationCycleMonths());
        }
        if (record.getLastCalDate() != null)
        {
            existing.setLastCalDate(record.getLastCalDate());
        }
        existing.setAccuracyClass(record.getAccuracyClass());
        existing.setAgency(record.getAgency());
        existing.setRemark(record.getRemark());
        existing.setNextCalDate(existing.getLastCalDate().plusMonths(existing.getCalibrationCycleMonths()));
        OptimisticLockUtils.checkUpdated(recordMapper.updateById(existing), "校准台账");
        return 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteEamCalibrationRecordByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("待删除校准台账ID不能为空");
        }
        return recordMapper.deleteBatchIds(Arrays.asList(ids));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void renew(Long id, EamCalibrationRenewDTO dto)
    {
        EamCalibrationRecord record = recordMapper.selectById(id);
        if (record == null)
        {
            throw new ServiceException("校准台账不存在: " + id);
        }
        if (dto == null || dto.getLastCalDate() == null)
        {
            throw new ServiceException("本次校准日期不能为空");
        }
        record.setLastCalDate(dto.getLastCalDate());
        record.setNextCalDate(dto.getLastCalDate().plusMonths(record.getCalibrationCycleMonths()));
        if (StringUtils.hasText(dto.getCertNo()))
        {
            record.setCertNo(dto.getCertNo());
        }
        if (StringUtils.hasText(dto.getAgency()))
        {
            record.setAgency(dto.getAgency());
        }
        if (StringUtils.hasText(dto.getAccuracyClass()))
        {
            record.setAccuracyClass(dto.getAccuracyClass());
        }
        OptimisticLockUtils.checkUpdated(recordMapper.updateById(record), "校准台账");
    }

    @Override
    public String resolveStatus(LocalDate nextCalDate, LocalDate today)
    {
        if (nextCalDate == null)
        {
            return STATUS_VALID;
        }
        if (nextCalDate.isBefore(today))
        {
            return STATUS_EXPIRED;
        }
        if (!nextCalDate.isAfter(today.plusDays(EXPIRING_SOON_DAYS)))
        {
            return STATUS_EXPIRING_SOON;
        }
        return STATUS_VALID;
    }

    /** 台账查询条件（分页与非分页共用） */
    private LambdaQueryWrapper<EamCalibrationRecord> buildQueryWrapper(EamCalibrationRecord cond)
    {
        String equipCode = escapeLike(cond.getEquipCode());
        String agency = escapeLike(cond.getAgency());
        return new LambdaQueryWrapper<EamCalibrationRecord>()
                .eq(cond.getEquipId() != null, EamCalibrationRecord::getEquipId, cond.getEquipId())
                .like(equipCode != null, EamCalibrationRecord::getEquipCode, equipCode)
                .like(agency != null, EamCalibrationRecord::getAgency, agency)
                .ge(cond.getBeginNextCalDate() != null, EamCalibrationRecord::getNextCalDate, cond.getBeginNextCalDate())
                .le(cond.getEndNextCalDate() != null, EamCalibrationRecord::getNextCalDate, cond.getEndNextCalDate())
                // id 兜底：同日到期多行时保证跨页顺序稳定，避免重复/漏行
                .orderByAsc(EamCalibrationRecord::getNextCalDate)
                .orderByAsc(EamCalibrationRecord::getId);
    }

    private void validateCycle(Integer cycleMonths)
    {
        if (cycleMonths == null || cycleMonths < 1)
        {
            throw new ServiceException("校准周期必须不小于1个月");
        }
    }

    private void validateCertNo(String certNo)
    {
        if (!StringUtils.hasText(certNo))
        {
            throw new ServiceException("校准证书编号不能为空");
        }
    }

    /** LIKE 通配符转义，避免用户输入 %/_ 被当通配符 */
    private String escapeLike(String keyword)
    {
        if (keyword == null)
        {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.isEmpty())
        {
            return null;
        }
        return trimmed.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
