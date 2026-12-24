package com.bory.gad.affair.seal.support;

import com.bory.gad.affair.seal.constants.SealApplicationConstants;
import com.bory.gad.affair.seal.domain.Seal;
import com.bory.gad.affair.seal.domain.SealApplication;
import com.bory.gad.affair.seal.domain.SealApplicationDetail;
import com.bory.gad.affair.seal.domain.SealUsageRecord;
import com.bory.gad.affair.seal.vo.SealApplicationDetailRowVO;
import com.bory.gad.affair.seal.vo.SealApplicationVO;
import com.bory.gad.affair.seal.vo.SealFileVO;
import com.bory.gad.affair.seal.vo.SealUsageRecordVO;
import com.bory.gad.common.support.ValueFormats;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** 印章域实体到视图的统一转换与到期日计算。 */
public final class SealConvertSupport {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private SealConvertSupport() {
    }

    public static String formatDateTime(LocalDateTime value) {
        return value == null ? null : DATE_TIME.format(value);
    }

    public static String formatDate(LocalDate value) {
        return value == null ? null : DATE.format(value);
    }

    /** 到期日公式：start_date + term（YEAR/MONTH/DAY），统一用 LocalDate.plusYears/plusMonths/plusDays。 */
    public static LocalDate computeAutoExpiry(LocalDate startDate, Integer contractTerm, String contractTermUnit) {
        if (startDate == null) {
            throw new IllegalArgumentException("startDate 不能为空");
        }
        if (contractTerm == null || contractTerm <= 0) {
            throw new IllegalArgumentException("contractTerm 必须大于 0");
        }
        String unit = contractTermUnit == null ? "" : contractTermUnit.trim().toUpperCase();
        if (SealApplicationConstants.TERM_YEAR.equals(unit)) {
            return startDate.plusYears(contractTerm);
        }
        if (SealApplicationConstants.TERM_MONTH.equals(unit)) {
            return startDate.plusMonths(contractTerm);
        }
        if (SealApplicationConstants.TERM_DAY.equals(unit)) {
            return startDate.plusDays(contractTerm);
        }
        throw new IllegalArgumentException("contractTermUnit 仅支持 YEAR/MONTH/DAY");
    }

    public static LocalDate tryComputeAutoExpiry(LocalDate startDate, Integer contractTerm, String contractTermUnit) {
        try {
            return computeAutoExpiry(startDate, contractTerm, contractTermUnit);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    public static SealApplicationVO toApplicationVO(SealApplication app, Seal seal, Integer detailCount) {
        SealApplicationVO vo = new SealApplicationVO();
        fillApplicationVO(vo, app, seal, detailCount);
        return vo;
    }

    public static void fillApplicationVO(SealApplicationVO vo, SealApplication app, Seal seal, Integer detailCount) {
        vo.setId(ValueFormats.id(app.getId()));
        vo.setApplicationNo(app.getApplicationNo());
        vo.setSealId(ValueFormats.id(app.getSealId()));
        if (seal != null) {
            vo.setSealCode(seal.getSealCode());
            vo.setSealName(seal.getSealName());
        }
        vo.setApplicantEmployeeId(ValueFormats.id(app.getApplicantEmployeeId()));
        vo.setDepartmentId(ValueFormats.id(app.getDepartmentId()));
        vo.setUseTime(formatDateTime(app.getUseTime()));
        vo.setReason(app.getReason());
        vo.setRemark(app.getRemark());
        vo.setApplicationStatus(app.getApplicationStatus());
        vo.setDetailCount(detailCount);
        vo.setCreatedBy(ValueFormats.id(app.getCreatedBy()));
        vo.setCreatedAt(formatDateTime(app.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(app.getUpdatedBy()));
        vo.setUpdatedAt(formatDateTime(app.getUpdatedAt()));
    }

    public static SealApplicationDetailRowVO toDetailVO(SealApplicationDetail detail, SealFileVO documentFile) {
        SealApplicationDetailRowVO vo = new SealApplicationDetailRowVO();
        vo.setId(ValueFormats.id(detail.getId()));
        vo.setApplicationId(ValueFormats.id(detail.getApplicationId()));
        vo.setCounterpartyName(detail.getCounterpartyName());
        vo.setDocumentType(detail.getDocumentType());
        vo.setDocumentAmount(ValueFormats.decimal(detail.getDocumentAmount()));
        vo.setCurrencyCode(detail.getCurrencyCode());
        vo.setStartDate(formatDate(detail.getStartDate()));
        vo.setContractTerm(detail.getContractTerm());
        vo.setContractTermUnit(detail.getContractTermUnit());
        vo.setExpiryDate(formatDate(detail.getExpiryDate()));
        LocalDate auto = tryComputeAutoExpiry(detail.getStartDate(), detail.getContractTerm(), detail.getContractTermUnit());
        vo.setAutoExpiryDate(formatDate(auto));
        vo.setExpiryManualFlag(detail.getExpiryManualFlag() == null ? 0 : detail.getExpiryManualFlag());
        vo.setDocumentFileRelationId(ValueFormats.id(detail.getDocumentFileRelationId()));
        vo.setDocumentFile(documentFile);
        vo.setRemark(detail.getRemark());
        vo.setSortOrder(detail.getSortOrder() == null ? 0 : detail.getSortOrder());
        vo.setCreatedAt(formatDateTime(detail.getCreatedAt()));
        vo.setUpdatedAt(formatDateTime(detail.getUpdatedAt()));
        return vo;
    }

    public static SealUsageRecordVO toUsageVO(SealUsageRecord usage, SealApplication app, Seal seal,
                                              SealFileVO usageFile) {
        SealUsageRecordVO vo = new SealUsageRecordVO();
        vo.setId(ValueFormats.id(usage.getId()));
        vo.setUsageNo(usage.getUsageNo());
        vo.setApplicationId(ValueFormats.id(usage.getApplicationId()));
        if (app != null) {
            vo.setApplicationNo(app.getApplicationNo());
            vo.setSealId(usage.getSealId() == null ? ValueFormats.id(app.getSealId()) : ValueFormats.id(usage.getSealId()));
        } else if (usage.getSealId() != null) {
            vo.setSealId(ValueFormats.id(usage.getSealId()));
        }
        if (seal != null) {
            vo.setSealCode(seal.getSealCode());
            vo.setSealName(seal.getSealName());
        }
        vo.setUsageTime(formatDateTime(usage.getUsageTime()));
        vo.setOperatorEmployeeId(ValueFormats.id(usage.getOperatorEmployeeId()));
        vo.setWitnessEmployeeId(ValueFormats.id(usage.getWitnessEmployeeId()));
        vo.setActualDocumentCount(usage.getActualDocumentCount());
        vo.setUsageResult(usage.getUsageResult());
        vo.setUsageStatus(usage.getUsageStatus());
        vo.setUsageFileRelationId(ValueFormats.id(usage.getUsageFileRelationId()));
        vo.setUsageFile(usageFile);
        vo.setRemark(usage.getRemark());
        vo.setCreatedBy(ValueFormats.id(usage.getCreatedBy()));
        vo.setCreatedAt(formatDateTime(usage.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(usage.getUpdatedBy()));
        vo.setUpdatedAt(formatDateTime(usage.getUpdatedAt()));
        return vo;
    }

    public static LocalDate parseDateOrNull(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim(), DATE);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }
}
