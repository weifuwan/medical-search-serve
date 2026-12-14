package com.jiayuan.modules.sso.service;

import com.jiayuan.common.config.SsoConfig;
import com.jiayuan.common.exception.BizException;
import com.jiayuan.common.redis.RedisCache;
import com.jiayuan.modules.security.dto.SsoLoginDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 校验可信业务系统生成的短时 HMAC 登录请求。
 *
 * <p>签名原文：targetSystem + 换行 + loginId + 换行 + timestamp + 换行 + nonce。</p>
 */
@Service
public class SsoIntegrationService {

    private static final String NONCE_KEY_PREFIX = "medical-search:sso:nonce:";
    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final RedisCache redisCache;
    private final SsoConfig ssoConfig;

    @Value("${medical-search.sso.integration.secret:}")
    private String secret;

    @Value("${medical-search.sso.integration.validity-seconds:60}")
    private long validitySeconds;

    public SsoIntegrationService(RedisCache redisCache, SsoConfig ssoConfig) {
        this.redisCache = redisCache;
        this.ssoConfig = ssoConfig;
    }

    /**
     * 验证签名、目标系统、时间窗口，并通过 Redis 原子占用 nonce 防止重放。
     */
    public void verify(SsoLoginDTO request) {
        if (request == null || request.getTimestamp() == null) {
            throw invalidRequest();
        }

        String configuredSecret = secret == null ? "" : secret.trim();
        if (configuredSecret.getBytes(StandardCharsets.UTF_8).length < 32
                || validitySeconds < 1 || validitySeconds > 300) {
            throw new BizException("业务系统单点登录未正确配置");
        }

        String expectedSystem = trim(ssoConfig.getSystemId());
        String targetSystem = trim(request.getTargetSystem());
        String loginId = trim(request.getLoginId());
        String nonce = trim(request.getNonce());
        String signature = trim(request.getSignature()).toLowerCase(Locale.ROOT);

        if (expectedSystem.isEmpty() || !expectedSystem.equals(targetSystem)
                || loginId.isEmpty() || nonce.length() < 20 || signature.length() != 64) {
            throw invalidRequest();
        }

        long now = System.currentTimeMillis();
        long windowMillis = validitySeconds * 1000L;
        long timestamp = request.getTimestamp();
        if (timestamp < now - windowMillis || timestamp > now + windowMillis) {
            throw invalidRequest();
        }

        String expectedSignature = sign(configuredSecret, targetSystem, loginId, timestamp, nonce);
        if (!MessageDigest.isEqual(
                expectedSignature.getBytes(StandardCharsets.US_ASCII),
                signature.getBytes(StandardCharsets.US_ASCII))) {
            throw invalidRequest();
        }

        // Redis SET NX + TTL 保证同一个签名请求最多成功一次，Redis 不可用时失败关闭。
        if (!redisCache.setIfAbsent(NONCE_KEY_PREFIX + nonce, "1", Math.max(120L, validitySeconds * 2L))) {
            throw new BizException("单点登录请求已使用或已失效");
        }
    }

    private String sign(String configuredSecret, String targetSystem, String loginId, long timestamp, String nonce) {
        String canonical = targetSystem + "\n" + loginId + "\n" + timestamp + "\n" + nonce;
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(configuredSecret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            byte[] digest = mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte value : digest) {
                hex.append(String.format("%02x", value & 0xff));
            }
            return hex.toString();
        } catch (Exception ex) {
            throw new BizException("单点登录请求校验失败");
        }
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static BizException invalidRequest() {
        return new BizException("单点登录请求无效或已过期");
    }
}
