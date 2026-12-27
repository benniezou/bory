package com.bory.qms.inspection.integration;

import com.bory.common.port.InspectionTaskRefQueryPort;
import com.bory.qms.inspection.domain.InspectionTask;
import com.bory.qms.inspection.mapper.InspectionTaskMapper;
import org.springframework.stereotype.Component;

/**
 * {@link InspectionTaskRefQueryPort} 的 QMS 侧适配（A02-004：消费方不再直引 Mapper）。
 *
 * @author bory
 * @date 2026-12-28
 */
@Component
public class InspectionTaskRefQueryPortImpl implements InspectionTaskRefQueryPort
{
    private final InspectionTaskMapper inspectionTaskMapper;

    public InspectionTaskRefQueryPortImpl(InspectionTaskMapper inspectionTaskMapper)
    {
        this.inspectionTaskMapper = inspectionTaskMapper;
    }

    @Override
    public InspectionTaskRef findById(Long id)
    {
        if (id == null)
        {
            return null;
        }
        InspectionTask task = inspectionTaskMapper.selectById(id);
        if (task == null)
        {
            return null;
        }
        return new InspectionTaskRef(task.getId(), task.getTaskNo(),
                task.getTaskStatus(), task.getInspectionType());
    }
}
