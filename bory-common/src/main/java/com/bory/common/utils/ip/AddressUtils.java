package com.bory.common.utils.ip;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.bory.common.config.BoryConfig;
import com.bory.common.constant.Constants;
import com.bory.common.json.BoryJson;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.http.HttpUtils;
import tools.jackson.databind.JsonNode;

/**
 * 获取地址类
 * 
 * @author bory
 */
public class AddressUtils
{
    private static final Logger log = LoggerFactory.getLogger(AddressUtils.class);

    // IP地址查询
    public static final String IP_URL = "https://whois.pconline.com.cn/ipJson.jsp";

    // 未知地址
    public static final String UNKNOWN = "XX XX";

    public static String getRealAddressByIP(String ip)
    {
        // 内网不查询
        if (IpUtils.internalIp(ip))
        {
            return "内网IP";
        }
        if (BoryConfig.isAddressEnabled())
        {
            try
            {
                String rspStr = HttpUtils.sendGet(IP_URL, "ip=" + ip + "&json=true", Constants.GBK);
                if (StringUtils.isEmpty(rspStr))
                {
                    log.error("获取地理位置异常 {}", ip);
                    return UNKNOWN;
                }
                JsonNode obj = BoryJson.wire().readTree(rspStr);
                // B5：非对象响应（含 "null" 字面量）与旧实现 parseObject 失败同样落 UNKNOWN
                if (obj == null || !obj.isObject())
                {
                    return UNKNOWN;
                }
                String region = obj.path("pro").asString(null);
                String city = obj.path("city").asString(null);
                return String.format("%s %s", region, city);
            }
            catch (Exception e)
            {
                log.error("获取地理位置异常 {}", ip, e);
            }
        }
        return UNKNOWN;
    }
}
