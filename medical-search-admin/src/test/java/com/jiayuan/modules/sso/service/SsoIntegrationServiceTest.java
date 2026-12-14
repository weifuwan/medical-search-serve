package com.jiayuan.modules.sso.service;

import com.jiayuan.common.config.SsoConfig;
import com.jiayuan.common.exception.BizException;
import com.jiayuan.common.redis.RedisCache;
import com.jiayuan.modules.security.dto.SsoLoginDTO;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class SsoIntegrationServiceTest {

    private static final String SECRET = "01234567890123456789012345678901";
    private static final String TARGET_SYSTEM = "CBDSES";
    private static final String LOGIN_ID = "admin";
    private static final String NONCE = "abcdefghijklmnopqrstuv";

    @Test
    public void acceptsValidSignatureAndConsumesNonceOnce() throws Exception {
        RedisCache redisCache = mock(RedisCache.class);
        when(redisCache.setIfAbsent(anyString(), eq("1"), anyLong())).thenReturn(true);
        SsoIntegrationService service = service(redisCache);
        SsoLoginDTO request = request(System.currentTimeMillis());

        service.verify(request);

        verify(redisCache).setIfAbsent("medical-search:sso:nonce:" + NONCE, "1", 120L);
    }

    @Test(expected = BizException.class)
    public void rejectsTamperedSignatureBeforeConsumingNonce() throws Exception {
        RedisCache redisCache = mock(RedisCache.class);
        SsoIntegrationService service = service(redisCache);
        SsoLoginDTO request = request(System.currentTimeMillis());
        request.setSignature("0".repeat(64));

        try {
            service.verify(request);
        } finally {
            verify(redisCache, never()).setIfAbsent(anyString(), anyString(), anyLong());
        }
    }

    @Test(expected = BizException.class)
    public void rejectsReplayedNonce() throws Exception {
        RedisCache redisCache = mock(RedisCache.class);
        when(redisCache.setIfAbsent(anyString(), eq("1"), anyLong())).thenReturn(false);
        service(redisCache).verify(request(System.currentTimeMillis()));
    }

    private static SsoIntegrationService service(RedisCache redisCache) {
        SsoConfig config = new SsoConfig();
        config.setSystemId(TARGET_SYSTEM);
        SsoIntegrationService service = new SsoIntegrationService(redisCache, config);
        ReflectionTestUtils.setField(service, "secret", SECRET);
        ReflectionTestUtils.setField(service, "validitySeconds", 60L);
        return service;
    }

    private static SsoLoginDTO request(long timestamp) throws Exception {
        SsoLoginDTO request = new SsoLoginDTO();
        request.setLoginId(LOGIN_ID);
        request.setTimestamp(timestamp);
        request.setNonce(NONCE);
        request.setTargetSystem(TARGET_SYSTEM);
        request.setSignature(sign(TARGET_SYSTEM, LOGIN_ID, timestamp, NONCE));
        return request;
    }

    private static String sign(String targetSystem, String loginId, long timestamp, String nonce) throws Exception {
        String canonical = targetSystem + "\n" + loginId + "\n" + timestamp + "\n" + nonce;
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] digest = mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte value : digest) {
            hex.append(String.format("%02x", value & 0xff));
        }
        return hex.toString();
    }
}
