package com.bory.dms.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.bory.dms.config.FileProperties;
import com.bory.dms.domain.dto.FileBindCommand;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.entity.SysFileAttachmentType;
import com.bory.dms.domain.entity.SysFileBlob;
import com.bory.dms.domain.entity.SysFileBusinessType;
import com.bory.dms.domain.entity.SysFileRelation;
import com.bory.dms.domain.enums.BlobStatus;
import com.bory.dms.domain.enums.FileStatus;
import com.bory.dms.domain.vo.FileRelationResult;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.handler.FileBusinessHandler;
import com.bory.dms.handler.FileBusinessHandlerRegistry;
import com.bory.dms.mapper.SysFileBlobMapper;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.dms.mapper.SysFileRelationMapper;
import com.bory.dms.support.FileOperator;
import com.bory.dms.support.FileOperatorProvider;

/**
 * 绑定事务内的版本基线补写：新绑定写 v1（换版后旧内容免回收），幂等重复绑定与失败路径不写版本。
 */
class FileRelationServiceBaselineTest
{
    private static final Long COMPANY_ID = 1L;

    private static final long FILE_ID = 100L;

    private static final long BLOB_ID = 200L;

    private static final long BUSINESS_ID = 500L;

    private static final long RELATION_ID = 700L;

    private static final long OPERATOR_ID = 9L;

    private static final String BUSINESS_TYPE = "PURCHASE_ORDER";

    private static final String ATTACHMENT_TYPE = "INVOICE";

    private final FileProperties properties = mock(FileProperties.class);

    private final FileOperatorProvider operatorProvider = mock(FileOperatorProvider.class);

    private final FileBusinessConfigService configService = mock(FileBusinessConfigService.class);

    private final FileBusinessHandlerRegistry handlerRegistry = mock(FileBusinessHandlerRegistry.class);

    private final SysFileMapper fileMapper = mock(SysFileMapper.class);

    private final SysFileBlobMapper blobMapper = mock(SysFileBlobMapper.class);

    private final SysFileRelationMapper relationMapper = mock(SysFileRelationMapper.class);

    private final FileAuditService auditService = mock(FileAuditService.class);

    private final FileVersionService versionService = mock(FileVersionService.class);

    @Test
    void bindWritesBaselineVersionForNewlyBoundFile()
    {
        stubBindablePath(activeRelations());
        when(fileMapper.selectForUpdate(FILE_ID, COMPANY_ID)).thenReturn(file(FileStatus.ACTIVE));

        List<FileRelationResult> results = service().bind(command());

        assertEquals(1, results.size());
        assertFalse(results.get(0).isIdempotent(), "非幂等路径才应补基线版");
        verify(versionService).ensureBaseline(FILE_ID, COMPANY_ID, OPERATOR_ID);
    }

    @Test
    void bindWritesBaselineVersionForTemporaryFilePromotedByBind()
    {
        stubBindablePath(activeRelations());
        when(fileMapper.selectForUpdate(FILE_ID, COMPANY_ID)).thenReturn(temporaryFile());
        when(fileMapper.updateStatus(FILE_ID, COMPANY_ID, FileStatus.TEMPORARY.name(), FileStatus.ACTIVE.name()))
                .thenReturn(1);

        service().bind(command());

        verify(versionService).ensureBaseline(FILE_ID, COMPANY_ID, OPERATOR_ID);
    }

    @Test
    void idempotentRebindWritesNoVersion()
    {
        stubBindablePath(activeRelations(existingRelation()));

        List<FileRelationResult> results = service().bind(command());

        assertEquals(1, results.size());
        verify(versionService, never()).ensureBaseline(any(), any(), any());
        verify(relationMapper, never()).insert(any(SysFileRelation.class));
    }

    @Test
    void bindFailsWhenBaselineVersionCannotBeWritten()
    {
        stubBindablePath(activeRelations());
        when(fileMapper.selectForUpdate(FILE_ID, COMPANY_ID)).thenReturn(file(FileStatus.ACTIVE));
        doThrow(new FileException(FileErrorCode.FILE_NOT_FOUND, "sys_file_version 不存在"))
                .when(versionService).ensureBaseline(FILE_ID, COMPANY_ID, OPERATOR_ID);

        FileException error = assertThrows(FileException.class, () -> service().bind(command()));

        assertTrue(error.getMessage().contains("sys_file_version"), "基线写入失败必须让绑定整体失败，错误：" + error.getMessage());
    }

    private FileRelationService service()
    {
        return new FileRelationService(properties, operatorProvider, configService, handlerRegistry, fileMapper,
                blobMapper, relationMapper, versionService, auditService);
    }

    private void stubBindablePath(List<SysFileRelation> existing)
    {
        when(properties.getCompanyId()).thenReturn(COMPANY_ID);
        when(operatorProvider.current()).thenReturn(new FileOperator(OPERATOR_ID, "tester", false));
        when(configService.requireEnabledBusinessType(BUSINESS_TYPE)).thenReturn(new SysFileBusinessType());
        when(configService.requireEnabledAttachmentType(BUSINESS_TYPE, ATTACHMENT_TYPE))
                .thenReturn(attachmentType());
        FileBusinessHandler handler = mock(FileBusinessHandler.class);
        when(handler.exists(COMPANY_ID, BUSINESS_ID)).thenReturn(true);
        when(handler.belongsToCompany(COMPANY_ID, BUSINESS_ID)).thenReturn(true);
        when(handler.canManageAttachment(OPERATOR_ID, COMPANY_ID, BUSINESS_ID)).thenReturn(true);
        when(handlerRegistry.getHandler(anyString())).thenReturn(handler);
        when(relationMapper.selectActiveByBusinessForUpdate(COMPANY_ID, BUSINESS_TYPE, BUSINESS_ID))
                .thenReturn(existing);
        when(blobMapper.selectByIdAndCompany(BLOB_ID, COMPANY_ID)).thenReturn(blob());
    }

    private FileBindCommand command()
    {
        FileBindCommand command = new FileBindCommand();
        command.setBusinessType(BUSINESS_TYPE);
        command.setBusinessId(String.valueOf(BUSINESS_ID));
        command.setAttachmentType(ATTACHMENT_TYPE);
        command.setFileIds(List.of(String.valueOf(FILE_ID)));
        return command;
    }

    private List<SysFileRelation> activeRelations(SysFileRelation... extra)
    {
        List<SysFileRelation> relations = new ArrayList<>();
        relations.addAll(List.of(extra));
        return relations;
    }

    private SysFileRelation existingRelation()
    {
        SysFileRelation relation = new SysFileRelation();
        relation.setId(RELATION_ID);
        relation.setCompanyId(COMPANY_ID);
        relation.setFileId(FILE_ID);
        relation.setBusinessType(BUSINESS_TYPE);
        relation.setBusinessId(BUSINESS_ID);
        relation.setAttachmentType(ATTACHMENT_TYPE);
        return relation;
    }

    private SysFileAttachmentType attachmentType()
    {
        SysFileAttachmentType config = new SysFileAttachmentType();
        config.setAttachmentType(ATTACHMENT_TYPE);
        config.setAttachmentName("发票");
        return config;
    }

    private SysFileBlob blob()
    {
        SysFileBlob blob = new SysFileBlob();
        blob.setId(BLOB_ID);
        blob.setCompanyId(COMPANY_ID);
        blob.setBlobStatus(BlobStatus.ACTIVE.name());
        return blob;
    }

    private SysFile file(FileStatus status)
    {
        SysFile file = new SysFile();
        file.setId(FILE_ID);
        file.setCompanyId(COMPANY_ID);
        file.setBlobId(BLOB_ID);
        file.setFileStatus(status.name());
        return file;
    }

    private SysFile temporaryFile()
    {
        SysFile file = file(FileStatus.TEMPORARY);
        file.setTempExpireTime(new Date(System.currentTimeMillis() + 600_000L));
        return file;
    }
}
