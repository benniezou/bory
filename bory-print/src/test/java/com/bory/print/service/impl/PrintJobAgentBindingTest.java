package com.bory.print.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.print.domain.PrintJob;
import com.bory.print.mapper.PrintJobMapper;

/**
 * 代理通道任务归属守卫（P4-047）：PDF 下载与结果上报前必须由当前代理认领。
 */
@ExtendWith(MockitoExtension.class)
class PrintJobAgentBindingTest
{
    private static final Long JOB_ID = 42L;

    private static final String AGENT = "agent1";

    @Mock
    private PrintJobMapper printJobMapper;

    @InjectMocks
    private PrintJobServiceImpl service;

    @Test
    void rejectsJobClaimedByAnotherAgent()
    {
        when(printJobMapper.selectById(JOB_ID)).thenReturn(job(AGENT));
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.requireClaimedByAgent(JOB_ID, "agent2"));
        assertEquals(HttpStatus.FORBIDDEN, e.getCode());
    }

    @Test
    void rejectsUnclaimedJob()
    {
        when(printJobMapper.selectById(JOB_ID)).thenReturn(job(null));
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.requireClaimedByAgent(JOB_ID, AGENT));
        assertEquals(HttpStatus.FORBIDDEN, e.getCode());
    }

    @Test
    void allowsClaimedAgent()
    {
        PrintJob claimed = job(AGENT);
        when(printJobMapper.selectById(JOB_ID)).thenReturn(claimed);
        assertSame(claimed, service.requireClaimedByAgent(JOB_ID, AGENT));
    }

    @Test
    void rejectsBlankAgentCode()
    {
        when(printJobMapper.selectById(JOB_ID)).thenReturn(job(AGENT));
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.requireClaimedByAgent(JOB_ID, " "));
        assertEquals(HttpStatus.FORBIDDEN, e.getCode());
    }

    private static PrintJob job(String agentCode)
    {
        PrintJob job = new PrintJob();
        job.setId(JOB_ID);
        job.setAgentCode(agentCode);
        return job;
    }
}
