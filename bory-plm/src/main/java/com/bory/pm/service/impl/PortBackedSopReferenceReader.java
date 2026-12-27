package com.bory.pm.service.impl;

import com.bory.common.esop.port.SopContentQueryPort;
import com.bory.common.esop.port.SopVersionView;
import com.bory.pm.service.SopReferenceReader;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * 经 bory-common 端口（SopContentQueryPort）实现的 SOP 引用校验：
 * bory-sop 装配后覆盖 {@link UnknownSopReferenceReader} 缺省态；端口缺席时回落 UNKNOWN。
 * 悬空不修：MISSING 仅登记展示，不阻断绑定动作（pm-spec §2.1 / 69D D09）。
 *
 * @author bory
 * @date 2026-12-28
 */
@Primary
@Component
public class PortBackedSopReferenceReader implements SopReferenceReader
{
    private final ObjectProvider<SopContentQueryPort> portProvider;

    public PortBackedSopReferenceReader(ObjectProvider<SopContentQueryPort> portProvider)
    {
        this.portProvider = portProvider;
    }

    @Override
    public Result inspect(Long sopId, Long sopVersionId)
    {
        SopContentQueryPort port = portProvider.getIfAvailable();
        if (port == null)
        {
            return Result.UNKNOWN;
        }
        if (sopId == null)
        {
            return Result.MISSING;
        }
        if (sopVersionId != null)
        {
            SopVersionView version = port.findVersion(sopVersionId);
            if (version == null)
            {
                return Result.MISSING;
            }
            String status = version.getVersionStatus();
            if ("RETIRED".equals(status))
            {
                return Result.MISSING;
            }
            return sopId.equals(version.getSopId()) ? Result.OK : Result.MISSING;
        }
        return port.findMaster(sopId) == null ? Result.MISSING : Result.OK;
    }
}
