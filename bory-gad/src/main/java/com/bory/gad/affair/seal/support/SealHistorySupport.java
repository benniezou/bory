package com.bory.gad.affair.seal.support;

import com.bory.gad.affair.seal.vo.SealHistoryVO;
import com.bory.common.support.domain.StatusLog;
import com.bory.common.support.ValueFormats;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** 印章域状态/字段变更历史视图装配。 */
public final class SealHistorySupport {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private SealHistorySupport() {
    }

    public static SealHistoryVO toVO(StatusLog log) {
        SealHistoryVO vo = new SealHistoryVO();
        vo.setId(ValueFormats.id(log.getId()));
        vo.setBusinessType(log.getBusinessType());
        vo.setBusinessId(ValueFormats.id(log.getBusinessId()));
        vo.setStatusDimension(log.getStatusDimension());
        vo.setFromStatus(log.getFromStatus());
        vo.setToStatus(log.getToStatus());
        vo.setActionCode(log.getActionCode());
        vo.setOperatorId(ValueFormats.id(log.getOperatorId()));
        vo.setOperatorName(log.getOperatorName());
        vo.setReason(log.getReason());
        vo.setCreatedAt(log.getCreatedAt() == null ? null : DATE_TIME.format(log.getCreatedAt()));
        return vo;
    }

    public static List<SealHistoryVO> toVOList(List<StatusLog> logs) {
        List<SealHistoryVO> result = new ArrayList<>();
        if (logs == null) {
            return result;
        }
        for (StatusLog log : logs) {
            result.add(toVO(log));
        }
        return result;
    }
}
