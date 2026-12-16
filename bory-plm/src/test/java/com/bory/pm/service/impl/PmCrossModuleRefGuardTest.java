package com.bory.pm.service.impl;

import java.util.List;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.material.domain.MaterialBom;
import com.bory.material.mapper.MaterialBomMapper;
import com.bory.pm.domain.dto.PmBomLinkDTO;
import com.bory.pm.domain.dto.PmQaLinkSaveDTO;
import com.bory.pm.domain.PmProjectBomHistory;
import com.bory.pm.domain.PmProjectBomLink;
import com.bory.pm.domain.PmProjectPrototype;
import com.bory.pm.domain.PmProjectQaLink;
import com.bory.pm.mapper.PmProjectBomHistoryMapper;
import com.bory.pm.mapper.PmProjectBomLinkMapper;
import com.bory.pm.mapper.PmProjectPrototypeMapper;
import com.bory.pm.mapper.PmProjectQaLinkMapper;
import com.bory.pm.mapper.PmProjectRdProfileMapper;
import com.bory.pm.service.IPmProjectService;
import com.bory.qms.Inspection.domain.InspectionTask;
import com.bory.qms.Inspection.mapper.InspectionTaskMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * BORY-12-0334（Q118）：PLM 跨模块引用落库前守卫。
 * <p>
 * linkBom 引用 bory-md material_bom：版本行必须存在、已发布（bom_status=2），
 * 且与主档同族（parent_material_id + bom_type 一致），落库时快照 bomNo/bomVersion，
 * 履历快照 to/from 版本可读字段（悬空旧行仅快照置空、不阻断）；
 * linkQa 引用 bory-qms qm_inspection_task：检验批次必须存在、未取消且类型与
 * linkType 一致，落库时快照检验任务单号。
 */
class PmCrossModuleRefGuardTest
{
    private static final Long PROJECT_ID = 7L;
    private static final Long OPERATOR = 9L;
    private static final Long BOM_ID = 100L;
    private static final Long VERSION_ID = 200L;
    private static final Long PROTOTYPE_ID = 300L;
    private static final Long INSP_LOT_ID = 400L;

    private PmProjectBomLinkMapper bomLinkMapper;
    private PmProjectBomHistoryMapper bomHistoryMapper;
    private MaterialBomMapper materialBomMapper;
    private PmProjectQaLinkMapper qaLinkMapper;
    private PmProjectPrototypeMapper prototypeMapper;
    private InspectionTaskMapper inspectionTaskMapper;
    private IPmProjectService projectService;
    private PmRdServiceImpl rdService;
    private PmQaLinkServiceImpl qaLinkService;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PmProjectBomLink.class);
        TableInfoHelper.initTableInfo(assistant, PmProjectQaLink.class);

        PmProjectRdProfileMapper rdProfileMapper = mock(PmProjectRdProfileMapper.class);
        bomLinkMapper = mock(PmProjectBomLinkMapper.class);
        bomHistoryMapper = mock(PmProjectBomHistoryMapper.class);
        materialBomMapper = mock(MaterialBomMapper.class);
        qaLinkMapper = mock(PmProjectQaLinkMapper.class);
        prototypeMapper = mock(PmProjectPrototypeMapper.class);
        inspectionTaskMapper = mock(InspectionTaskMapper.class);
        projectService = mock(IPmProjectService.class);
        rdService = new PmRdServiceImpl(rdProfileMapper, bomLinkMapper, bomHistoryMapper,
                materialBomMapper, projectService);
        qaLinkService = new PmQaLinkServiceImpl(qaLinkMapper, prototypeMapper,
                inspectionTaskMapper, projectService);
    }

    /* ================= 桩装配 ================= */

    /** bory-md material_bom 版本行（每行即一个版本，id 为版本ID） */
    private static MaterialBom mdBom(Long id, String bomNo, String version, String status,
                                     Long parentMaterialId, String bomType)
    {
        MaterialBom bom = new MaterialBom();
        bom.setId(id);
        bom.setBomNo(bomNo);
        bom.setBomVersion(version);
        bom.setBomStatus(status);
        bom.setParentMaterialId(parentMaterialId);
        bom.setBomType(bomType);
        return bom;
    }

    /** 默认场景：版本行 200 已发布，主档行 100 与其同族 */
    private void stubPublishedFamily()
    {
        when(materialBomMapper.selectById(VERSION_ID))
                .thenReturn(mdBom(VERSION_ID, "BOM-202612-00001", "V1.1", "2", 501L, "2"));
        when(materialBomMapper.selectById(BOM_ID))
                .thenReturn(mdBom(BOM_ID, "BOM-202612-00001", "V1.0", "2", 501L, "2"));
    }

    private static PmBomLinkDTO bomDto()
    {
        PmBomLinkDTO dto = new PmBomLinkDTO();
        dto.setProjectId(PROJECT_ID);
        dto.setBomId(BOM_ID);
        dto.setBomVersionId(VERSION_ID);
        return dto;
    }

    private static PmProjectBomLink activeLink(Long bomVersionId)
    {
        PmProjectBomLink link = new PmProjectBomLink();
        link.setId(555L);
        link.setProjectId(PROJECT_ID);
        link.setBomId(BOM_ID);
        link.setBomVersionId(bomVersionId);
        return link;
    }

    private static PmQaLinkSaveDTO qaDto(String linkType)
    {
        PmQaLinkSaveDTO dto = new PmQaLinkSaveDTO();
        dto.setProjectId(PROJECT_ID);
        dto.setPrototypeId(PROTOTYPE_ID);
        dto.setInspLotId(INSP_LOT_ID);
        dto.setLinkType(linkType);
        return dto;
    }

    private static PmProjectPrototype prototype()
    {
        PmProjectPrototype prototype = new PmProjectPrototype();
        prototype.setId(PROTOTYPE_ID);
        prototype.setProjectId(PROJECT_ID);
        return prototype;
    }

    private static InspectionTask inspTask(String taskNo, String status, String inspectionType)
    {
        InspectionTask task = new InspectionTask();
        task.setId(INSP_LOT_ID);
        task.setTaskNo(taskNo);
        task.setTaskStatus(status);
        task.setInspectionType(inspectionType);
        return task;
    }

    /** QA 关联除检验批次守卫外的其余桩全通过 */
    private void stubQaOtherwisePassing()
    {
        when(prototypeMapper.selectById(PROTOTYPE_ID)).thenReturn(prototype());
        when(qaLinkMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
    }

    /* ================= linkBom：md 侧存在性/发布态守卫 ================= */

    @Test
    void linkBomRejectsMissingBomVersion()
    {
        when(materialBomMapper.selectById(VERSION_ID)).thenReturn(null);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(OPERATOR);
            ServiceException ex = assertThrows(ServiceException.class, () -> rdService.linkBom(bomDto()));
            assertEquals("BOM版本不存在或已删除：" + VERSION_ID, ex.getMessage());
        }
        verify(bomLinkMapper, never()).insert(any(PmProjectBomLink.class));
    }

    @Test
    void linkBomRejectsUnpublishedBomVersion()
    {
        when(materialBomMapper.selectById(VERSION_ID))
                .thenReturn(mdBom(VERSION_ID, "BOM-202612-00001", "V1.1", "0", 501L, "2"));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(OPERATOR);
            ServiceException ex = assertThrows(ServiceException.class, () -> rdService.linkBom(bomDto()));
            assertEquals("BOM版本「BOM-202612-00001 V1.1」未处于已发布状态，不能关联项目", ex.getMessage());
        }
        verify(bomLinkMapper, never()).insert(any(PmProjectBomLink.class));
    }

    @Test
    void linkBomRejectsMissingBomMaster()
    {
        when(materialBomMapper.selectById(VERSION_ID))
                .thenReturn(mdBom(VERSION_ID, "BOM-202612-00001", "V1.1", "2", 501L, "2"));
        when(materialBomMapper.selectById(BOM_ID)).thenReturn(null);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(OPERATOR);
            ServiceException ex = assertThrows(ServiceException.class, () -> rdService.linkBom(bomDto()));
            assertEquals("BOM主档不存在或已删除：" + BOM_ID, ex.getMessage());
        }
    }

    @Test
    void linkBomRejectsVersionOfDifferentBomFamily()
    {
        // 版本行与主档行成品物料不同族
        when(materialBomMapper.selectById(VERSION_ID))
                .thenReturn(mdBom(VERSION_ID, "BOM-202612-00002", "V2.0", "2", 502L, "2"));
        when(materialBomMapper.selectById(BOM_ID))
                .thenReturn(mdBom(BOM_ID, "BOM-202612-00001", "V1.0", "2", 501L, "2"));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(OPERATOR);
            ServiceException ex = assertThrows(ServiceException.class, () -> rdService.linkBom(bomDto()));
            assertEquals("BOM版本与BOM主档不属于同一BOM（成品物料与BOM类型须一致）", ex.getMessage());
        }
    }

    @Test
    void linkBomSnapshotsBomNoAndVersionOnNewLink()
    {
        stubPublishedFamily();
        when(bomLinkMapper.selectList(any(Wrapper.class))).thenReturn(List.of());
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(OPERATOR);
            rdService.linkBom(bomDto());
        }
        ArgumentCaptor<PmProjectBomLink> captor = ArgumentCaptor.forClass(PmProjectBomLink.class);
        verify(bomLinkMapper).insert(captor.capture());
        assertEquals("BOM-202612-00001", captor.getValue().getBomNo());
        assertEquals("V1.1", captor.getValue().getBomVersion());
    }

    @Test
    void replaceLinkSnapshotsHistoryAndToleratesDanglingOldVersion()
    {
        // 旧生效关联指向已删除的 199 版本（历史悬空行）：替换不被阻断，from 快照为空
        stubPublishedFamily();
        when(bomLinkMapper.selectList(any(Wrapper.class))).thenReturn(List.of(activeLink(199L)));
        when(materialBomMapper.selectById(199L)).thenReturn(null);
        PmBomLinkDTO dto = bomDto();
        dto.setChangeReason("工程变更 ECN-001");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(OPERATOR);
            rdService.linkBom(dto);
        }
        ArgumentCaptor<PmProjectBomHistory> captor = ArgumentCaptor.forClass(PmProjectBomHistory.class);
        verify(bomHistoryMapper).insert(captor.capture());
        PmProjectBomHistory history = captor.getValue();
        assertEquals("BOM-202612-00001", history.getBomNo());
        assertNull(history.getFromBomVersion());
        assertEquals("V1.1", history.getToBomVersion());
        assertEquals(199L, history.getFromBomVersionId());
        verify(bomLinkMapper).deleteById(555L);
    }

    /* ================= linkQa：QMS 侧存在性守卫 ================= */

    @Test
    void linkQaRejectsMissingInspLot()
    {
        when(prototypeMapper.selectById(PROTOTYPE_ID)).thenReturn(prototype());
        when(inspectionTaskMapper.selectById(INSP_LOT_ID)).thenReturn(null);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(OPERATOR);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> qaLinkService.linkQa(qaDto("IQC")));
            assertEquals("品质检验批次不存在或已删除：" + INSP_LOT_ID, ex.getMessage());
        }
        verify(qaLinkMapper, never()).insert(any(PmProjectQaLink.class));
    }

    @Test
    void linkQaRejectsCancelledInspTask()
    {
        stubQaOtherwisePassing();
        when(inspectionTaskMapper.selectById(INSP_LOT_ID))
                .thenReturn(inspTask("IT-202612-00001", "CANCELLED", "IQC"));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(OPERATOR);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> qaLinkService.linkQa(qaDto("IQC")));
            assertEquals("检验任务「IT-202612-00001」已取消，不能关联项目", ex.getMessage());
        }
    }

    @Test
    void linkQaRejectsTypeMismatch()
    {
        stubQaOtherwisePassing();
        when(inspectionTaskMapper.selectById(INSP_LOT_ID))
                .thenReturn(inspTask("IT-202612-00001", "COMPLETED", "FQC"));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(OPERATOR);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> qaLinkService.linkQa(qaDto("IQC")));
            assertEquals("检验关联类型与检验任务类型不一致：任务为 FQC，关联为 IQC", ex.getMessage());
        }
    }

    @Test
    void linkQaSnapshotsTaskNoOnValidLink()
    {
        stubQaOtherwisePassing();
        when(inspectionTaskMapper.selectById(INSP_LOT_ID))
                .thenReturn(inspTask("IT-202612-00001", "COMPLETED", "IQC"));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(OPERATOR);
            qaLinkService.linkQa(qaDto("IQC"));
        }
        ArgumentCaptor<PmProjectQaLink> captor = ArgumentCaptor.forClass(PmProjectQaLink.class);
        verify(qaLinkMapper).insert(captor.capture());
        assertEquals("IT-202612-00001", captor.getValue().getInspTaskNo());
        assertEquals(INSP_LOT_ID, captor.getValue().getInspLotId());
    }
}
