package com.bory.fms.gl.service;

import java.util.List;
import com.bory.fms.gl.domain.GlCloseLog;
import com.bory.fms.gl.domain.dto.ClosePrecheckResult;

/** 期间结账服务 */
public interface ICloseService
{
    /** 结账预检（会持久化检查结果与 READY/BLOCKED 状态） */
    ClosePrecheckResult precheck(Long periodId);

    /** 执行结账：锁定期间后重新预检，通过才封账 */
    void close(Long periodId, String reason);

    /** 反结账：后续期间已结账时禁止 */
    void reopen(Long periodId, String reason);

    List<GlCloseLog> selectLogs(Long periodId);
}
