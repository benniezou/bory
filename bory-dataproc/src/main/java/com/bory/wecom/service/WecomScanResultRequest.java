package com.bory.wecom.service;

/**
 * 前端 {@code ww.scanQRCode({needResult:true})} 回传的扫码结果。
 *
 * <p><b>全部字段都是不可信外部输入</b>：身份由 Controller 从登录态取，不采信 body 中的任何用户字段。
 * {@code code} 只为兼容前端模板保留，处理器不使用它做身份判定，也不写进事件。
 *
 * @param resultStr 扫码得到的字符串
 * @param scanType  企微返回的扫码类型（qrCode / barCode），可为空
 * @param code      可选的 OAuth2 code（本接口不使用）
 * @author bory
 */
public record WecomScanResultRequest(String resultStr, String scanType, String code)
{
}
