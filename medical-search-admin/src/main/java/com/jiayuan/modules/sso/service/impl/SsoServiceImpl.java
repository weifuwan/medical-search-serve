package com.jiayuan.modules.sso.service.impl;

import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONUtil;
import com.jiayuan.common.cache.SysConfigCache;
import com.jiayuan.common.config.SsoConfig;
import com.jiayuan.common.constant.SysConstant;
import com.jiayuan.common.exception.BizException;
import com.jiayuan.modules.security.dto.SsoUserDTO;
import com.jiayuan.modules.sso.dto.SsoUserRegisterDto;
import com.jiayuan.modules.sso.service.SsoService;
import com.jiayuan.modules.sys.entity.SysUserEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * @Title: com.jiayuan.modules.sso.service.impl
 * @Package: SsoServiceImpl
 * @Description: 单点登录接口实现
 * @Author: 李建奎
 * @Date: 创建时间 2024/8/22
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SsoServiceImpl implements SsoService {


    private final SsoConfig ssoConfig;

    @Value("${medical-search.sso.shared-secret:}")
    private String businessSsoSecret;

    private static final long BUSINESS_SSO_VALIDITY_MILLIS = 60_000L;

    @Override
    public SsoUserDTO ssoTokenValidate(String singleToken) {
        // sso token验证
        String ssoUrlOfDb = SysConfigCache.getConfigValue(SysConstant.SSO_SERVICE_TOKENVERIFICATION_ADDR);
        log.info("ssoUrlOfDb -> " + ssoUrlOfDb);
        if (StrUtil.isBlank(ssoUrlOfDb)) {
            log.info("ssoUrlOfDb is null ");
            ssoUrlOfDb = ssoConfig.getLoginUrl();
        }
        log.info("ssoUrlOfDb mid -> " + ssoUrlOfDb);

        log.info("ssoUrlOfDb backend -> " + ssoUrlOfDb);
        Map<String, Object> param = MapUtil.newHashMap();
        param.put("systemId", ssoConfig.getSystemId());
        param.put("token", singleToken);
        final String body = JSONUtil.toJsonStr(param);
        final String result = HttpUtil.post(ssoUrlOfDb, body, 60000);
        log.info("result -> " + result);
        if (StrUtil.isEmpty(result)) {
            throw new BizException("单点登录返回空！");
        }
        final SsoUserDTO ssoUserDTO = JSONUtil.toBean(result, SsoUserDTO.class, true);
        log.info("单点登录token校验返回结果:{}", result);
        if (Objects.isNull(ssoUserDTO)) {
            throw new BizException("单点登录token验证返回结果对象解析为空");
        }
        final String userName = ssoUserDTO.getUserId();
        if (StrUtil.isBlank(userName)) {
            throw new BizException("单点登录token验证返回结果对象属性userName为空");
        }

        return ssoUserDTO;
    }


    @Override
    public void validateBusinessLogin(String loginId, Long timestamp, String signature) {
        String account = loginId == null ? "" : loginId.trim();
        String signedValue = signature == null ? "" : signature.trim().toLowerCase(Locale.ROOT);
        if (account.isEmpty() || account.length() > 128 || timestamp == null
                || !signedValue.matches("[0-9a-f]{64}")) {
            throw new BizException("单点登录请求无效");
        }

        String secret = businessSsoSecret == null ? "" : businessSsoSecret.trim();
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new BizException("业务系统单点登录密钥未配置");
        }

        long now = System.currentTimeMillis();
        if (timestamp < now - BUSINESS_SSO_VALIDITY_MILLIS
                || timestamp > now + BUSINESS_SSO_VALIDITY_MILLIS) {
            throw new BizException("单点登录请求已过期");
        }

        String expected = signBusinessLogin(secret, account, timestamp);
        if (!MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.US_ASCII),
                signedValue.getBytes(StandardCharsets.US_ASCII))) {
            throw new BizException("单点登录签名验证失败");
        }
    }

    private static String signBusinessLogin(String secret, String loginId, long timestamp) {
        String content = loginId + "\n" + timestamp;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte value : digest) {
                hex.append(String.format("%02x", value & 0xff));
            }
            return hex.toString();
        } catch (Exception ex) {
            throw new BizException("单点登录签名验证失败");
        }
    }

    @Async("taskExecutorSync")
    @Override
    public void ssoUserRegister(SysUserEntity sysUserEntity) {
        String ssoUserRegisterUrlOfDb = SysConfigCache.getConfigValue(SysConstant.SSO_SERVICE_REGISTRATION_ADDR);
        if (StrUtil.isBlank(ssoUserRegisterUrlOfDb)) {
            ssoUserRegisterUrlOfDb = ssoConfig.getUserRegisterUrl();
        }

        String ssoCertificateOfDb = SysConfigCache.getConfigValue(SysConstant.SSO_SERVICE_CERTIFICATE);
        if (StrUtil.isBlank(ssoCertificateOfDb)) {
            ssoCertificateOfDb = ssoConfig.getCertificate();
        }

        //性别转化
//        String gender = null;
        String gender = sysUserEntity.getGender();
//        if (Objects.nonNull(sex)) {
//            gender = sex == 1 ? "M" : "F";
//        }

        SsoUserRegisterDto ssoUserRegisterDto = SsoUserRegisterDto.builder()
                .systemId(ssoConfig.getSystemId())
                .groupCode(ssoConfig.getGroupCode())
                .orgCode(ssoConfig.getOrgCode())
                .userId(sysUserEntity.getLoginId())
                .userName(sysUserEntity.getUserName())
                .certificate(ssoCertificateOfDb)
                .deleteFlag("0")
                .gender(gender)
                .idCard(sysUserEntity.getIdCard())
                .type(Objects.nonNull(sysUserEntity.getUserId()) ? "UPDATE" : "NEW")
                .build();
        final String body = JSONUtil.toJsonStr(ssoUserRegisterDto);
        final String result = HttpUtil.post(ssoUserRegisterUrlOfDb, body, 60000);
        log.info("单点登录用户注册返回结果:{}", result);
    }
}
