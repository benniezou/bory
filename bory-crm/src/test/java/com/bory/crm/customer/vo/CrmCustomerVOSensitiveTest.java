package com.bory.crm.customer.vo;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
 * R3-10：CrmCustomerVO 的主要电话、邮箱、纳税人识别号、注册号出参必须按当前登录用户脱敏。
 */
class CrmCustomerVOSensitiveTest
{
    private final JsonMapper mapper = JsonMapper.builder().build();

    @AfterEach
    void clearSecurityContext()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void nonAdminSeesMaskedCustomerSensitiveFields() throws Exception
    {
        authenticate(2L);

        String json = mapper.writeValueAsString(customer("021-12345678", "zhangsan@example.com",
                "91310115MA1K4ABCDE", "310115000123456"));
        assertMasked(json);
        assertNonSensitiveFieldsUnchanged(json);
    }

    @Test
    void nonAdminSeesMobileMainPhoneMasked() throws Exception
    {
        authenticate(2L);

        String json = mapper.writeValueAsString(customer("13812345678", "zhangsan@example.com",
                "91310115MA1K4ABCDE", "310115000123456"));
        assertTrue(json.contains("\"mainPhone\":\"138****5678\""), json);
        assertFalse(json.contains("13812345678"), json);
    }

    @Test
    void missingLoginContextFailsClosed() throws Exception
    {
        SecurityContextHolder.clearContext();

        String json = mapper.writeValueAsString(customer("021-12345678", "zhangsan@example.com",
                "91310115MA1K4ABCDE", "310115000123456"));
        assertMasked(json);
    }

    @Test
    void adminSeesOriginalCustomerSensitiveFields() throws Exception
    {
        authenticate(Constants.ADMIN_USER_ID);

        String json = mapper.writeValueAsString(customer("021-12345678", "zhangsan@example.com",
                "91310115MA1K4ABCDE", "310115000123456"));
        assertTrue(json.contains("\"mainPhone\":\"021-12345678\""), json);
        assertTrue(json.contains("\"mainEmail\":\"zhangsan@example.com\""), json);
        assertTrue(json.contains("\"taxpayerNo\":\"91310115MA1K4ABCDE\""), json);
        assertTrue(json.contains("\"registrationNo\":\"310115000123456\""), json);
    }

    @Test
    void nullAndEmptySensitiveFieldsSerializeSafely() throws Exception
    {
        authenticate(2L);

        String nullJson = mapper.writeValueAsString(customer(null, null, null, null));
        assertTrue(nullJson.contains("\"mainPhone\":null"), nullJson);
        assertTrue(nullJson.contains("\"mainEmail\":null"), nullJson);
        assertTrue(nullJson.contains("\"taxpayerNo\":null"), nullJson);
        assertTrue(nullJson.contains("\"registrationNo\":null"), nullJson);

        String emptyJson = mapper.writeValueAsString(customer("", "", "", ""));
        assertTrue(emptyJson.contains("\"mainPhone\":\"\""), emptyJson);
        assertTrue(emptyJson.contains("\"mainEmail\":\"\""), emptyJson);
        assertTrue(emptyJson.contains("\"taxpayerNo\":\"\""), emptyJson);
        assertTrue(emptyJson.contains("\"registrationNo\":\"\""), emptyJson);

        String shortJson = mapper.writeValueAsString(customer("123", "a@b.c", "AB", "1234"));
        assertTrue(shortJson.contains("\"mainPhone\":\"***\""), shortJson);
        assertTrue(shortJson.contains("\"mainEmail\":\"a****@b.c\""), shortJson);
        assertTrue(shortJson.contains("\"taxpayerNo\":\"**\""), shortJson);
        assertTrue(shortJson.contains("\"registrationNo\":\"****\""), shortJson);
        assertFalse(shortJson.contains("\"123\""), shortJson);
    }

    private static void assertMasked(String json)
    {
        assertTrue(json.contains("\"mainPhone\":\"********5678\""), json);
        assertTrue(json.contains("\"mainEmail\":\"z****@example.com\""), json);
        assertTrue(json.contains("\"taxpayerNo\":\"9131**********BCDE\""), json);
        assertTrue(json.contains("\"registrationNo\":\"3101*******3456\""), json);
        assertFalse(json.contains("021-12345678"), json);
        assertFalse(json.contains("zhangsan@example.com"), json);
        assertFalse(json.contains("91310115MA1K4ABCDE"), json);
        assertFalse(json.contains("0115MA1K4A"), json);
        assertFalse(json.contains("310115000123456"), json);
        assertFalse(json.contains("1500012"), json);
    }

    private static void assertNonSensitiveFieldsUnchanged(String json)
    {
        assertTrue(json.contains("\"customerCode\":\"CRM-CU-202612-000001\""), json);
        assertTrue(json.contains("\"customerName\":\"测试客户有限公司\""), json);
        assertTrue(json.contains("\"website\":\"https://customer.example.com\""), json);
        assertTrue(json.contains("\"legalRepresentative\":\"李四\""), json);
        assertTrue(json.contains("\"remarks\":\"vip\""), json);
    }

    private static void authenticate(Long userId)
    {
        LoginUser loginUser = new LoginUser(new User(userId), Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities()));
    }

    private static CrmCustomerVO customer(String mainPhone, String mainEmail, String taxpayerNo,
            String registrationNo)
    {
        return new CrmCustomerVO(1L, "CRM-CU-202612-000001", "测试客户有限公司", "测试客户",
                "ENTERPRISE", "MANUAL", "KEY", "A", "C39", null, "CN",
                "https://customer.example.com", mainPhone, mainEmail, taxpayerNo, registrationNo,
                "李四", 2L, 3L, 4L, new BigDecimal("100000.00"), "CNY", "NET30", "ACTIVE",
                LocalDateTime.of(2026, 1, 1, 10, 0, 0), null, 1, LocalDate.of(2025, 1, 1),
                LocalDateTime.of(2026, 1, 2, 9, 30, 0), "vip", 10L,
                LocalDateTime.of(2026, 1, 1, 9, 0, 0), 10L, LocalDateTime.of(2026, 1, 1, 9, 0, 0), 1);
    }
}
