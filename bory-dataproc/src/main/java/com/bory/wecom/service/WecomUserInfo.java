package com.bory.wecom.service;

/**
 * OAuth2 网页授权换回的企业微信成员身份。
 *
 * @param userId       企业成员 userid（本系统据此建立会话）；非企业成员时为 openId
 * @param openId        非企业成员标识（可选）
 * @param deviceId      设备号（可选，仅用于风控，不入日志）
 * @param userTicket    用户票据（可选，仅在需要获取用户详情时透传，绝不落库）
 * @author bory
 */
public record WecomUserInfo(String userId, String openId, String deviceId, String userTicket)
{
    /** 是否为企业成员 */
    public boolean isEmployee()
    {
        return userId != null && !userId.isBlank();
    }
}
