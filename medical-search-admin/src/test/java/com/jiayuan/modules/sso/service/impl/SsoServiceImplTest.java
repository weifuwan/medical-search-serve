package com.jiayuan.modules.sso.service.impl;

import com.jiayuan.common.config.SsoConfig;
import com.jiayuan.common.exception.BizException;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

public class SsoServiceImplTest {

    private static final String SECRET = "01234567890123456789012345678901";

    @Test
    public void acceptsValidBusinessLoginSignature() throws Exception {
        long timestamp = System.currentTimeMillis();
        service().validateBusinessLogin("admin", timestamp, sign("admin", timestamp));
    }

    @Test(expected = BizException.class)
    public void rejectsModifiedLoginId() throws Exception {
        long timestamp = System.currentTimeMillis();
        service().validateBusinessLogin("other-user", timestamp, sign("admin", timestamp));
    }

    @Test(expected = BizException.class)
    public void rejectsExpiredSignature() throws Exception {
        long timestamp = System.currentTimeMillis() - 120_000L;
        service().validateBusinessLogin("admin", timestamp, sign("admin", timestamp));
    }

    private static SsoServiceImpl service() {
        SsoServiceImpl service = new SsoServiceImpl(new SsoConfig());
        ReflectionTestUtils.setField(service, "businessSsoSecret", SECRET);
        return service;
    }

    private static String sign(String loginId, long timestamp) throws Exception {
        String content = loginId + "\n" + timestamp;
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] digest = mac.doFinal(content.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte value : digest) {
            hex.append(String.format("%02x", value & 0xff));
        }
        return hex.toString();
    }
}
