package com.jiayuan.modules.security.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.io.Serializable;

/**
 * 可信业务系统发起的单点登录请求。
 *
 * @author Yak Ops
 */
@Data
@ApiModel(value = "业务系统单点登录请求")
public class SsoLoginDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "统一登录账号，对应本系统 sys_user.login_id", required = true)
    @NotBlank
    @Size(max = 128)
    private String loginId;

    @ApiModelProperty(value = "签名生成时间，Unix 毫秒时间戳", required = true)
    @NotNull
    private Long timestamp;

    @ApiModelProperty(value = "一次性随机数", required = true)
    @NotBlank
    @Pattern(regexp = "[A-Za-z0-9_-]{20,128}")
    private String nonce;

    @ApiModelProperty(value = "目标系统编码，例如 CBDSES", required = true)
    @NotBlank
    @Size(max = 64)
    private String targetSystem;

    @ApiModelProperty(value = "HMAC-SHA256 十六进制签名", required = true)
    @NotBlank
    @Pattern(regexp = "(?i)[0-9a-f]{64}")
    private String signature;
}
