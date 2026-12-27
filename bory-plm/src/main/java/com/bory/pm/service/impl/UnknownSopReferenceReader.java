package com.bory.pm.service.impl;

import com.bory.pm.service.SopReferenceReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * SOP 引用校验缺省实现：bory-sop 模块尚未建立时的接口位占位。
 * <p>
 * 一律返回 {@link SopReferenceReader.Result#UNKNOWN}（暂不可校验），调用方按
 * 「登记悬空=关联异常不阻断」处理（pm-spec §2.1 悬空不修原则）。SOP 批次落地后
 * 由 bory-sop 提供真实实现并以 @Primary 覆盖本缺省 bean，bory-plm 不 import 其包。
 *
 * @author bory
 * @date 2026-12-27
 */
@Component
public class UnknownSopReferenceReader implements SopReferenceReader
{
    private static final Logger log = LoggerFactory.getLogger(UnknownSopReferenceReader.class);

    @Override
    public Result inspect(Long sopId, Long sopVersionId)
    {
        log.debug("SOP 引用暂不可校验（bory-sop 未落地）：sopId={} sopVersionId={}", sopId, sopVersionId);
        return Result.UNKNOWN;
    }
}
