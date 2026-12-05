package com.bory.eam.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.eam.domain.EamCalibrationRecord;
import com.bory.eam.domain.dto.EamCalibrationRenewDTO;
import java.time.LocalDate;
import java.util.List;

/**
 * 设备校准台账服务。
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IEamCalibrationRecordService
{
    /** 校准台账列表（状态实时计算，不落库） */
    List<EamCalibrationRecord> selectEamCalibrationRecordList(EamCalibrationRecord query);

    /** 校准台账分页列表（状态实时计算，不落库） */
    IPage<EamCalibrationRecord> pageEamCalibrationRecordList(Page<EamCalibrationRecord> page, EamCalibrationRecord query);

    /** 台账详情（含实时状态） */
    EamCalibrationRecord selectById(Long id);

    /** 新建台账：一台设备一条有效台账，按周期计算下次到期日 */
    int insertEamCalibrationRecord(EamCalibrationRecord record);

    /** 编辑台账（周期/上次校准日变化时重算下次到期日） */
    int updateEamCalibrationRecord(EamCalibrationRecord record);

    /** 删除台账（逻辑删除） */
    int deleteEamCalibrationRecordByIds(Long[] ids);

    /** 续期：更新上次校准日并重算下次到期日 */
    void renew(Long id, EamCalibrationRenewDTO dto);

    /** 校准状态口径：EXPIRED（已过期）/ EXPIRING_SOON（30 天内到期）/ VALID */
    String resolveStatus(LocalDate nextCalDate, LocalDate today);
}
