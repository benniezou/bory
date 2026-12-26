package com.bory.eam.calibration.domain.dto;

import java.time.LocalDate;

/**
 * 校准续期入参。
 *
 * @author bory
 * @date 2026-12-05
 */
public class EamCalibrationRenewDTO
{
    /** 本次校准日期（必填，按台账周期重算下次到期） */
    private LocalDate lastCalDate;

    /** 校准证书编号（不传保留原值） */
    private String certNo;

    /** 校准/检定机构（不传保留原值） */
    private String agency;

    /** 精度等级/允许误差（不传保留原值） */
    private String accuracyClass;

    public LocalDate getLastCalDate() { return lastCalDate; }
    public void setLastCalDate(LocalDate lastCalDate) { this.lastCalDate = lastCalDate; }

    public String getCertNo() { return certNo; }
    public void setCertNo(String certNo) { this.certNo = certNo; }

    public String getAgency() { return agency; }
    public void setAgency(String agency) { this.agency = agency; }

    public String getAccuracyClass() { return accuracyClass; }
    public void setAccuracyClass(String accuracyClass) { this.accuracyClass = accuracyClass; }
}
