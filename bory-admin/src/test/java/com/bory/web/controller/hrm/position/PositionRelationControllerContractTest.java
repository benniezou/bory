package com.bory.web.controller.hrm.position;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.lang.reflect.Method;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.annotation.Log;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.enums.BusinessType;
import com.bory.framework.web.exception.GlobalExceptionHandler;
import com.bory.hrm.position.domain.PositionRelation;
import com.bory.hrm.position.dto.PositionDtos;
import com.bory.hrm.position.service.IPositionRelationService;

/**
 * HRM-R4-1 岗位上下级关系 Controller 契约测试：
 * 锁前端 positionRelation.ts 契约（路径/方法/返回结构）、权限码、操作日志，
 * 以及参数校验失败不触达服务、合法请求透传登录用户 ID。
 */
@DisplayName("岗位上下级关系 Controller 契约")
class PositionRelationControllerContractTest
{
    private IPositionRelationService positionRelationService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp()
    {
        positionRelationService = mock(IPositionRelationService.class);
        PositionRelationController controller = new PositionRelationController();
        ReflectionTestUtils.setField(controller, "positionRelationService", positionRelationService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    private static PositionRelation relation(Long id, Long parentId, Long childId,
                                             LocalDate start, LocalDate end, String status)
    {
        PositionRelation r = new PositionRelation();
        r.setId(id);
        r.setCompanyId(1L);
        r.setParentPositionId(parentId);
        r.setChildPositionId(childId);
        r.setRelationType("REPORT_TO");
        r.setEffectiveStartDate(start);
        r.setEffectiveEndDate(end);
        r.setStatus(status);
        return r;
    }

    private void loginAs(long userId, Set<String> permissions)
    {
        User user = new User();
        user.setUserId(userId);
        user.setUserName("operator" + userId);
        LoginUser loginUser = new LoginUser(userId, 100L, user, permissions);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));
    }

    // ---------- 映射 / 权限 / 审计契约 ----------

    @Test
    @DisplayName("类级路径与前端 API 契约一致")
    void requestMappingMatchesFrontendContract()
    {
        RequestMapping mapping = PositionRelationController.class.getAnnotation(RequestMapping.class);
        assertNotNull(mapping, "缺 @RequestMapping");
        assertEquals(1, mapping.value().length);
        assertEquals("/hrm/position-relation", mapping.value()[0]);
    }

    @Test
    @DisplayName("权限码按 list/query/add/edit/remove 五动作落位")
    void permissionAnnotationsMatchCodes() throws Exception
    {
        assertPermission("list", "hrm:position-relation:list", PositionRelation.class);
        assertPermission("listByPosition", "hrm:position-relation:query", Long.class);
        assertPermission("getInfo", "hrm:position-relation:query", Long.class);
        assertPermission("add", "hrm:position-relation:add", PositionDtos.PositionRelationSaveDTO.class);
        assertPermission("edit", "hrm:position-relation:edit", PositionDtos.PositionRelationSaveDTO.class);
        assertPermission("remove", "hrm:position-relation:remove", Long.class);
    }

    @Test
    @DisplayName("六个端点 HTTP 方法/路径匹配前端 positionRelation.ts")
    void httpMappingsMatchFrontendApi() throws Exception
    {
        GetMapping list = PositionRelationController.class
                .getMethod("list", PositionRelation.class).getAnnotation(GetMapping.class);
        assertNotNull(list, "list 缺 @GetMapping");
        assertEquals(1, list.value().length);
        assertEquals("/list", list.value()[0]);

        GetMapping byPosition = PositionRelationController.class
                .getMethod("listByPosition", Long.class).getAnnotation(GetMapping.class);
        assertNotNull(byPosition, "listByPosition 缺 @GetMapping");
        assertEquals(1, byPosition.value().length);
        assertEquals("/by-position/{positionId}", byPosition.value()[0]);

        GetMapping getInfo = PositionRelationController.class
                .getMethod("getInfo", Long.class).getAnnotation(GetMapping.class);
        assertNotNull(getInfo, "getInfo 缺 @GetMapping");
        assertEquals(1, getInfo.value().length);
        assertEquals("/{id}", getInfo.value()[0]);

        PostMapping add = PositionRelationController.class
                .getMethod("add", PositionDtos.PositionRelationSaveDTO.class).getAnnotation(PostMapping.class);
        assertNotNull(add, "add 缺 @PostMapping");
        assertEquals(0, add.value().length, "add 应挂在类级 /hrm/position-relation");

        PutMapping edit = PositionRelationController.class
                .getMethod("edit", PositionDtos.PositionRelationSaveDTO.class).getAnnotation(PutMapping.class);
        assertNotNull(edit, "edit 缺 @PutMapping");
        assertEquals(0, edit.value().length, "edit 应挂在类级 /hrm/position-relation");

        DeleteMapping remove = PositionRelationController.class
                .getMethod("remove", Long.class).getAnnotation(DeleteMapping.class);
        assertNotNull(remove, "remove 缺 @DeleteMapping");
        assertEquals(1, remove.value().length);
        assertEquals("/{id}", remove.value()[0]);
    }

    @Test
    @DisplayName("写端点挂操作日志，查询端点不挂日志")
    void writeEndpointsLogAudit() throws Exception
    {
        assertLog("add", PositionDtos.PositionRelationSaveDTO.class, BusinessType.INSERT);
        assertLog("edit", PositionDtos.PositionRelationSaveDTO.class, BusinessType.UPDATE);
        assertLog("remove", Long.class, BusinessType.DELETE);

        for (String readMethod : List.of("list", "listByPosition", "getInfo"))
        {
            Method method = "list".equals(readMethod)
                    ? PositionRelationController.class.getMethod("list", PositionRelation.class)
                    : PositionRelationController.class.getMethod(readMethod, Long.class);
            assertNull(method.getAnnotation(Log.class), readMethod + " 是查询，不应挂 @Log");
        }
    }

    // ---------- 查询端点 ----------

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("GET /list 返回 TableDataInfo(rows/total) 并接住 startPage 分页")
    void listReturnsPagedRowsAndBindsQuery() throws Exception
    {
        loginAs(9L, Set.of("hrm:position-relation:list"));
        PositionRelation row = relation(100L, 2L, 1L,
                LocalDate.of(2026, 1, 1), null, "ACTIVE");
        Page<PositionRelation> result = new Page<>(1, 10, 1);
        result.setRecords(List.of(row));
        when(positionRelationService.selectPage(any(Page.class), any(PositionRelation.class)))
                .thenReturn(result);

        mockMvc.perform(get("/hrm/position-relation/list")
                        .param("pageNum", "1")
                        .param("pageSize", "10")
                        .param("parentPositionId", "2")
                        .param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.rows[0].id").value("100"))
                .andExpect(jsonPath("$.rows[0].parentPositionId").value("2"))
                .andExpect(jsonPath("$.rows[0].childPositionId").value("1"))
                .andExpect(jsonPath("$.rows[0].status").value("ACTIVE"));

        ArgumentCaptor<Page> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<PositionRelation> queryCaptor = ArgumentCaptor.forClass(PositionRelation.class);
        verify(positionRelationService).selectPage(pageCaptor.capture(), queryCaptor.capture());
        assertEquals(1L, pageCaptor.getValue().getCurrent());
        assertEquals(10L, pageCaptor.getValue().getSize());
        assertEquals(2L, queryCaptor.getValue().getParentPositionId());
        assertEquals("ACTIVE", queryCaptor.getValue().getStatus());
    }

    @Test
    @DisplayName("GET /by-position/{positionId} 返回关系列表")
    void listByPositionReturnsRows() throws Exception
    {
        loginAs(9L, Set.of("hrm:position-relation:query"));
        PositionRelation row = relation(100L, 2L, 1L,
                LocalDate.of(2026, 1, 1), null, "ACTIVE");
        when(positionRelationService.listByPosition(2L)).thenReturn(List.of(row));

        mockMvc.perform(get("/hrm/position-relation/by-position/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data[0].id").value("100"))
                .andExpect(jsonPath("$.data[0].parentPositionId").value("2"))
                .andExpect(jsonPath("$.data[0].childPositionId").value("1"));

        verify(positionRelationService).listByPosition(2L);
        verify(positionRelationService, never()).getInfo(any());
    }

    @Test
    @DisplayName("GET /{id} 返回关系详情")
    void getInfoReturnsDetail() throws Exception
    {
        loginAs(9L, Set.of("hrm:position-relation:query"));
        PositionRelation row = relation(100L, 2L, 1L,
                LocalDate.of(2026, 1, 1), null, "ACTIVE");
        when(positionRelationService.getInfo(100L)).thenReturn(row);

        mockMvc.perform(get("/hrm/position-relation/100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value("100"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        verify(positionRelationService).getInfo(100L);
        verify(positionRelationService, never()).listByPosition(any());
    }

    // ---------- 参数校验 ----------

    @Test
    @DisplayName("POST 缺必填字段在绑定层拦截为 400，不触达服务")
    void addRejectsMissingRequiredFields() throws Exception
    {
        loginAs(9L, Set.of("hrm:position-relation:add"));

        mockMvc.perform(post("/hrm/position-relation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"childPositionId\":1,\"effectiveStartDate\":\"2026-06-01\",\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("上级岗位不能为空"));

        mockMvc.perform(post("/hrm/position-relation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentPositionId\":2,\"effectiveStartDate\":\"2026-06-01\",\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("下级岗位不能为空"));

        mockMvc.perform(post("/hrm/position-relation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentPositionId\":2,\"childPositionId\":1,\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("生效日期不能为空"));

        verify(positionRelationService, never()).create(any(), any());
    }

    @Test
    @DisplayName("POST/PUT 非法状态在绑定层拦截为 400")
    void saveEndpointsRejectInvalidStatus() throws Exception
    {
        loginAs(9L, Set.of("hrm:position-relation:add", "hrm:position-relation:edit"));

        mockMvc.perform(post("/hrm/position-relation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentPositionId\":2,\"childPositionId\":1,\"effectiveStartDate\":\"2026-06-01\",\"status\":\"INVALID\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("状态只能是ACTIVE或INACTIVE"));

        mockMvc.perform(put("/hrm/position-relation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":100,\"parentPositionId\":2,\"childPositionId\":1,\"effectiveStartDate\":\"2026-06-01\",\"status\":\"INVALID\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("状态只能是ACTIVE或INACTIVE"));

        verify(positionRelationService, never()).create(any(), any());
        verify(positionRelationService, never()).update(any(), any());
    }

    @Test
    @DisplayName("PUT 缺父岗位被绑定层拦截（前端解除关系会回传冻结字段）")
    void editRejectsMissingParentPosition() throws Exception
    {
        loginAs(9L, Set.of("hrm:position-relation:edit"));

        mockMvc.perform(put("/hrm/position-relation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":100,\"childPositionId\":1,\"effectiveStartDate\":\"2026-06-01\",\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("上级岗位不能为空"));

        verify(positionRelationService, never()).update(any(), any());
    }

    // ---------- 写端点 ----------

    @Test
    @DisplayName("POST /hrm/position-relation 透传 DTO 与登录用户 ID")
    void addDelegatesDtoAndLoginUserId() throws Exception
    {
        loginAs(9L, Set.of("hrm:position-relation:add"));
        PositionRelation saved = relation(100L, 2L, 1L,
                LocalDate.of(2026, 6, 1), null, "ACTIVE");
        saved.setRemark("note");
        when(positionRelationService.create(any(PositionRelation.class), eq(9L))).thenReturn(saved);

        mockMvc.perform(post("/hrm/position-relation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentPositionId\":2,\"childPositionId\":1,\"relationType\":\"REPORT_TO\","
                                + "\"effectiveStartDate\":\"2026-06-01\",\"status\":\"ACTIVE\",\"remark\":\"note\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value("100"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        ArgumentCaptor<PositionRelation> captor = ArgumentCaptor.forClass(PositionRelation.class);
        verify(positionRelationService).create(captor.capture(), eq(9L));
        PositionRelation input = captor.getValue();
        assertNull(input.getId());
        assertEquals(2L, input.getParentPositionId());
        assertEquals(1L, input.getChildPositionId());
        assertEquals("REPORT_TO", input.getRelationType());
        assertEquals(LocalDate.of(2026, 6, 1), input.getEffectiveStartDate());
        assertNull(input.getEffectiveEndDate());
        assertEquals("ACTIVE", input.getStatus());
        assertEquals("note", input.getRemark());
    }

    @Test
    @DisplayName("PUT /hrm/position-relation 透传解除关系载荷与登录用户 ID")
    void editDelegatesReleasePayloadAndLoginUserId() throws Exception
    {
        loginAs(9L, Set.of("hrm:position-relation:edit"));
        PositionRelation updated = relation(100L, 2L, 1L,
                LocalDate.of(2026, 6, 1), LocalDate.of(2026, 12, 31), "INACTIVE");
        updated.setRemark("released");
        when(positionRelationService.update(any(PositionRelation.class), eq(9L))).thenReturn(updated);

        mockMvc.perform(put("/hrm/position-relation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":100,\"parentPositionId\":2,\"childPositionId\":1,"
                                + "\"relationType\":\"REPORT_TO\",\"effectiveStartDate\":\"2026-06-01\","
                                + "\"effectiveEndDate\":\"2026-12-31\",\"status\":\"INACTIVE\",\"remark\":\"released\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value("100"))
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));

        ArgumentCaptor<PositionRelation> captor = ArgumentCaptor.forClass(PositionRelation.class);
        verify(positionRelationService).update(captor.capture(), eq(9L));
        PositionRelation input = captor.getValue();
        assertEquals(100L, input.getId());
        assertEquals(2L, input.getParentPositionId());
        assertEquals(1L, input.getChildPositionId());
        assertEquals("REPORT_TO", input.getRelationType());
        assertEquals(LocalDate.of(2026, 6, 1), input.getEffectiveStartDate());
        assertEquals(LocalDate.of(2026, 12, 31), input.getEffectiveEndDate());
        assertEquals("INACTIVE", input.getStatus());
        assertEquals("released", input.getRemark());
    }

    @Test
    @DisplayName("DELETE /{id} 透传路径 ID 与登录用户 ID")
    void removeDelegatesPathIdAndLoginUserId() throws Exception
    {
        loginAs(9L, Set.of("hrm:position-relation:remove"));

        mockMvc.perform(delete("/hrm/position-relation/100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(positionRelationService).remove(100L, 9L);
    }

    private static void assertPermission(String methodName, String expectedPerm, Class<?>... parameterTypes)
            throws Exception
    {
        Method method = PositionRelationController.class.getMethod(methodName, parameterTypes);
        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize, methodName + " 缺 @PreAuthorize");
        assertEquals("@ss.hasPermi('" + expectedPerm + "')", preAuthorize.value(),
                methodName + " 权限码漂移");
    }

    private static void assertLog(String methodName, Class<?> parameterType, BusinessType expectedType)
            throws Exception
    {
        Method method = PositionRelationController.class.getMethod(methodName, parameterType);
        Log log = method.getAnnotation(Log.class);
        assertNotNull(log, methodName + " 缺 @Log");
        assertEquals("岗位上下级关系", log.title());
        assertEquals(expectedType, log.businessType());
    }
}
