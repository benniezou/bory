package com.bory.dms.job;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.lang.reflect.Field;

import com.bory.dms.config.FileProperties;
import com.bory.dms.service.FileCleanupService;
import org.junit.jupiter.api.Test;

/**
 * START-02-02：非调度节点（bory.scheduler.enabled=false）不得触发 Spring @Scheduled 业务任务。
 */
class DmsJobsSchedulerSwitchTest
{
    @Test
    void orphanCleanupSkipsWhenSchedulerDisabled() throws Exception
    {
        FileCleanupService service = mock(FileCleanupService.class);
        OrphanFileCleanupJob job = new OrphanFileCleanupJob(enabledProperties(), service);
        setField(job, "schedulerEnabled", false);

        job.run();

        verifyNoInteractions(service);
    }

    @Test
    void orphanCleanupRunsWhenSchedulerEnabled() throws Exception
    {
        FileCleanupService service = mock(FileCleanupService.class);
        OrphanFileCleanupJob job = new OrphanFileCleanupJob(enabledProperties(), service);
        setField(job, "schedulerEnabled", true);

        job.run();

        verify(service).cleanupOrphanFiles();
        verify(service).cleanupUnreferencedBlobs();
    }

    @Test
    void previewCleanupSkipsWhenSchedulerDisabled() throws Exception
    {
        FileCleanupService service = mock(FileCleanupService.class);
        PreviewCleanupJob job = new PreviewCleanupJob(enabledProperties(), service);
        setField(job, "schedulerEnabled", false);

        job.run();

        verifyNoInteractions(service);
    }

    @Test
    void storageReconciliationSkipsWhenSchedulerDisabled() throws Exception
    {
        FileCleanupService service = mock(FileCleanupService.class);
        StorageReconciliationJob job = new StorageReconciliationJob(enabledProperties(), service);
        setField(job, "schedulerEnabled", false);

        job.run();

        verifyNoInteractions(service);
    }

    @Test
    void temporaryFileCleanupSkipsWhenSchedulerDisabled() throws Exception
    {
        FileCleanupService service = mock(FileCleanupService.class);
        TemporaryFileCleanupJob job = new TemporaryFileCleanupJob(enabledProperties(), service);
        setField(job, "schedulerEnabled", false);

        job.run();

        verifyNoInteractions(service);
    }

    private static FileProperties enabledProperties()
    {
        FileProperties properties = new FileProperties();
        properties.setEnabled(true);
        assertTrue(properties.isEnabled());
        return properties;
    }

    private static void setField(Object target, String name, boolean value) throws Exception
    {
        Field field;
        try
        {
            field = target.getClass().getDeclaredField(name);
        }
        catch (NoSuchFieldException e)
        {
            throw new AssertionError("缺少调度开关字段 " + name + "，未受 bory.scheduler.enabled 控制", e);
        }
        field.setAccessible(true);
        field.setBoolean(target, value);
        assertFalse(value && !field.getBoolean(target));
    }
}
