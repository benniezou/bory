package com.bory.crm.customer.vo;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import com.bory.common.constant.Constants;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.json.JsonMapper;

/**
 * R3-10：CrmCustomerContactVO 的手机号、固定电话、邮箱出参必须按当前登录用户脱敏。
 */
class CrmCustomerContactVOSensitiveTest
{
    private final JsonMapper mapper = JsonMapper.builder().build();

    @AfterEach
    void clearSecurityContext()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void nonAdminSeesMaskedContactFields() throws Exception
    {
        authenticate(2L);

        assertMasked(mapper.writeValueAsString(contact()));
    }

    @Test
    void missingLoginContextFailsClosed() throws Exception
    {
        SecurityContextHolder.clearContext();

        assertMasked(mapper.writeValueAsString(contact()));
    }

    @Test
    void adminSeesOriginalContactFields() throws Exception
    {
        authenticate(Constants.ADMIN_USER_ID);

        String json = mapper.writeValueAsString(contact());
        assertTrue(json.contains("\"mobile\":\"13812345678\""), json);
        assertTrue(json.contains("\"telephone\":\"021-12345678\""), json);
        assertTrue(json.contains("\"email\":\"zhangsan@example.com\""), json);
    }

    private static void assertMasked(String json)
    {
        assertTrue(json.contains("\"mobile\":\"138****5678\""), json);
        assertTrue(json.contains("\"telephone\":\"********5678\""), json);
        assertTrue(json.contains("\"email\":\"z****@example.com\""), json);
        assertFalse(json.contains("13812345678"), json);
        assertFalse(json.contains("021-12345678"), json);
        assertFalse(json.contains("zhangsan@example.com"), json);
    }

    private static void authenticate(Long userId)
    {
        LoginUser loginUser = new LoginUser(new User(userId), Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities()));
    }

    private static CrmCustomerContactVO contact()
    {
        return new CrmCustomerContactVO(1L, 2L, 3L, "张三", "采购部", "经理",
                "13812345678", "021-12345678", "zhangsan@example.com",
                "wechat-1", "BUYER", "MOBILE", 1, "ACTIVE", null,
                null, null, null, null);
    }
}
