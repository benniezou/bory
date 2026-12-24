package com.bory.wecom.service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.bory.common.exception.ServiceException;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.support.BoundedTtlCache;
import com.bory.wecom.config.WecomProperties;
import com.bory.wecom.config.WecomScanProperties;

/**
 * 扫一扫结果回传处理器（仅 {@code bory.wecom.scan.enabled=true} 时注册）。
 *
 * <p>企业微信没有扫码结果的服务端回调，结果只存在于前端 JS 回调里，因此
 * {@code POST /wecom/scan/result} 是唯一入口。这里把「不可信输入 → 可消费事件」的边界收口：
 * <ol>
 *   <li>身份从登录态由 Controller 传入，不采信 body；</li>
 *   <li>{@code resultStr} 按 UTF-8 字节限长，{@code scanType} 走白名单，{@code code} 不用于身份；</li>
 *   <li>以 {@code sha256(userId + NUL + resultStr)} 做有界 TTL 幂等，重复提交不发事件；</li>
 *   <li>日志只记摘要前缀、长度与类型，<b>绝不记 resultStr</b>；业务消费走
 *       {@link WecomScanResultEvent}，需要留痕只用 digest。</li>
 * </ol>
 *
 * <p>幂等表是进程内有界表（{@link BoundedTtlCache}），多实例部署若要求跨实例强幂等，
 * 应由业务侧在消费事件时用数据库唯一键兜住 —— 这与外呼网关「本地表可丢、落库才算数」的口径一致。
 *
 * @author bory
 */
@Component
@ConditionalOnProperty(prefix = "bory.wecom.scan", name = "enabled", havingValue = "true")
public class WecomScanResultHandler
{
    private static final Logger log = LoggerFactory.getLogger(WecomScanResultHandler.class);

    private static final Set<String> SCAN_TYPES = Set.of("qrCode", "barCode");
    private static final String DEFAULT_SCAN_TYPE = "qrCode";
    private static final int MAX_OPTIONAL_CODE_LENGTH = 512;
    private static final int LOG_DIGEST_PREFIX = 8;

    private final WecomProperties props;
    private final ApplicationEventPublisher publisher;
    private final BoundedTtlCache<String, String> dedup;

    public WecomScanResultHandler(WecomProperties props, ApplicationEventPublisher publisher)
    {
        this.props = props;
        this.publisher = publisher;
        WecomScanProperties cfg = props.getScan();
        this.dedup = new BoundedTtlCache<>(cfg.getDedupMaxEntries(),
                Duration.ofSeconds(Math.max(1, cfg.getDedupWindowSeconds())));
    }

    /**
     * @param userId 登录态中的本系统用户标识，不接受前端传入
     * @param req    前端回传的扫码结果
     */
    public WecomScanReceipt handle(String userId, WecomScanResultRequest req)
    {
        if (userId == null || userId.isBlank())
        {
            throw new ServiceException("扫码结果缺少登录态身份");
        }
        if (req == null || req.resultStr() == null || req.resultStr().isBlank())
        {
            throw new ServiceException("扫码结果不能为空");
        }
        WecomScanProperties cfg = props.getScan();
        int bytes = req.resultStr().getBytes(StandardCharsets.UTF_8).length;
        if (bytes > cfg.getMaxResultBytes())
        {
            throw new ServiceException("扫码结果超出长度限制: " + cfg.getMaxResultBytes() + " 字节");
        }
        String scanType = req.scanType() == null || req.scanType().isBlank()
                ? DEFAULT_SCAN_TYPE : req.scanType();
        if (!SCAN_TYPES.contains(scanType))
        {
            throw new ServiceException("不支持的扫码类型");
        }
        if (req.code() != null && req.code().length() > MAX_OPTIONAL_CODE_LENGTH)
        {
            throw new ServiceException("扫码回传的 code 超出长度限制");
        }

        String digest = CanonicalJson.sha256Hex(
                (userId + "\u0000" + req.resultStr()).getBytes(StandardCharsets.UTF_8));
        if (!dedup.putIfAbsent(digest, userId))
        {
            log.info("企业微信扫码结果重复提交已忽略: digest={} bytes={} scanType={}",
                    shortDigest(digest), bytes, scanType);
            return new WecomScanReceipt(false, true, digest);
        }
        publisher.publishEvent(new WecomScanResultEvent(userId, req.resultStr(), scanType, digest,
                Instant.now().getEpochSecond()));
        log.info("企业微信扫码结果已受理: digest={} bytes={} scanType={}",
                shortDigest(digest), bytes, scanType);
        return new WecomScanReceipt(true, false, digest);
    }

    private static String shortDigest(String digest)
    {
        return digest == null ? "" : digest.substring(0, Math.min(LOG_DIGEST_PREFIX, digest.length()));
    }
}
