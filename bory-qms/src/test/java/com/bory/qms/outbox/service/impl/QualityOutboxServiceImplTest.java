package com.bory.qms.outbox.service.impl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import com.bory.qms.outbox.domain.IntegrationOutbox;
import com.bory.qms.outbox.mapper.IntegrationOutboxMapper;

class QualityOutboxServiceImplTest
{
    private static QualityOutboxServiceImpl serviceWith(IntegrationOutboxMapper mapper) throws Exception
    {
        QualityOutboxServiceImpl service = new QualityOutboxServiceImpl();
        Field field = QualityOutboxServiceImpl.class.getDeclaredField("outboxMapper");
        field.setAccessible(true);
        field.set(service, mapper);
        return service;
    }

    @Test
    void enqueueInsertsOnceAndIgnoresDuplicateKeyForSameEventKey() throws Exception
    {
        IntegrationOutboxMapper mapper = mock(IntegrationOutboxMapper.class);
        when(mapper.insert(any(IntegrationOutbox.class)))
                .thenThrow(new DuplicateKeyException("Duplicate entry for key event_key"))
                .thenReturn(1);
        QualityOutboxServiceImpl service = serviceWith(mapper);

        assertDoesNotThrow(() -> service.enqueue("QMS:INSPECTION_RESULT:1", "INSPECTION_RESULT",
                "INSPECTION", 1L, "{}"));
        assertDoesNotThrow(() -> service.enqueue("QMS:INSPECTION_RESULT:2", "INSPECTION_RESULT",
                "INSPECTION", 2L, "{}"));
        verify(mapper, times(2)).insert(any(IntegrationOutbox.class));
    }
}
