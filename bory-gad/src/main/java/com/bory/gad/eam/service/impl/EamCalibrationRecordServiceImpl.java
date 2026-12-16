package com.bory.gad.eam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.eam.domain.EamCalibrationRecord;
import com.bory.gad.eam.domain.EamEquipment;
import com.bory.gad.eam.domain.dto.EamCalibrationRenewDTO;
import com.bory.gad.eam.mapper.EamCalibrationRecordMapper;
import com.bory.gad.eam.mapper.EamEquipmentMapper;
import com.bory.gad.eam.service.IEamCalibrationRecordService;
import java.time.LocalDate;
import java.util.Arrays;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 设备校准台账服务实现：状态按下次到期日实时计算，续期原地更新并重算到期日。
 *
 * 可选字段语义：证书编号/周期/校准日传 null 时保留原值；精度等级/机构/备注为显式赋值
 * （传空串落空串，不支持通过 null 清空）。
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
    public IPage<EamCalibrationRecord> pageEamCalibrationRecordList(Page<EamCalibrationRecord> page,
            EamCalibrationRecord query)
    {
        EamCalibrationRecord cond = query == null ? new EamCalibrationRecord() : query;
        IPage<EamCalibrationRecord> result = recordMapper.selectPage(page, buildQueryWrapper(cond));
        LocalDate today = LocalDate.now();
        result.getRecords().forEach(r -> r.setStatus(resolveStatus(r.getNextCalDate(), today)));
        return result;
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
        // 新建不允许客户端注入主键/逻辑删除标志/版本号，防止幽灵台账
        record.setId(null);
        record.setIsDeleted(0);
        record.setVersion(0);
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
        // 编辑保存必须带客户端版本号，否则退化为无保护的整行覆盖
        OptimisticLockUtils.requireVersion(record.getVersion(), "校准台账");
        EamCalibrationRecord existing = recordMapper.selectById(record.getId());
        if (existing == null)
        {
            throw new ServiceException("校准台账不存在: " + record.getId());
        }
        if (record.getEquipId() != null && !record.getEquipId().equals(existing.getEquipId()))
        {
            throw new ServiceException("不支持变更台账所属设备，请删除后重建");
        }
        ensureEquipmentNotScrapped(existing.getEquipId());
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
        // 以客户端版本号作为 WHERE 条件，陈旧表单保存时 0 行报冲突
        existing.setVersion(record.getVersion());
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
        ensureEquipmentNotScrapped(record.getEquipId());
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

    /** 台账查询条件（status 为计算列，按 next_cal_date 与今天的关系等价下推 SQL） */
    private LambdaQueryWrapper<EamCalibrationRecord> buildQueryWrapper(EamCalibrationRecord cond)
    {
        LocalDate today = LocalDate.now();
        String equipCode = escapeLike(cond.getEquipCode());
        String agency = escapeLike(cond.getAgency());
        LambdaQueryWrapper<EamCalibrationRecord> wrapper = new LambdaQueryWrapper<EamCalibrationRecord>()
                .eq(cond.getEquipId() != null, EamCalibrationRecord::getEquipId, cond.getEquipId())
                .like(equipCode != null, EamCalibrationRecord::getEquipCode, equipCode)
                .like(agency != null, EamCalibrationRecord::getAgency, agency)
                .ge(cond.getBeginNextCalDate() != null, EamCalibrationRecord::getNextCalDate, cond.getBeginNextCalDate())
                .le(cond.getEndNextCalDate() != null, EamCalibrationRecord::getNextCalDate, cond.getEndNextCalDate());
        String status = cond.getStatus();
        if (StringUtils.hasText(status))
        {
            if (STATUS_EXPIRED.equals(status))
            {
                wrapper.lt(EamCalibrationRecord::getNextCalDate, today);
            }
            else if (STATUS_EXPIRING_SOON.equals(status))
            {
                wrapper.ge(EamCalibrationRecord::getNextCalDate, today)
                        .le(EamCalibrationRecord::getNextCalDate, today.plusDays(EXPIRING_SOON_DAYS));
            }
            else if (STATUS_VALID.equals(status))
            {
                wrapper.gt(EamCalibrationRecord::getNextCalDate, today.plusDays(EXPIRING_SOON_DAYS));
            }
            else
            {
                // 契约：status 仅接受 VALID/EXPIRING_SOON/EXPIRED 三枚举值，非法值按参数错误拒绝
                throw new ServiceException("非法的校准状态: " + status);
            }
        }
        // id 兜底：同日到期多行时保证跨页顺序稳定，避免重复/漏行
        return wrapper.orderByAsc(EamCalibrationRecord::getNextCalDate)
                .orderByAsc(EamCalibrationRecord::getId);
    }

    /** 报废设备冻结台账：新建/编辑/续期一并拒绝 */
    private void ensureEquipmentNotScrapped(Long equipId)
    {
        EamEquipment equipment = equipId == null ? null : equipmentMapper.selectById(equipId);
        if (equipment != null && EQUIP_SCRAPPED.equals(equipment.getStatus()))
        {
            throw new ServiceException("设备已报废，不能维护校准台账");
        }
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
