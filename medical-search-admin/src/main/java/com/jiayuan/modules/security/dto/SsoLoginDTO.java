package com.jiayuan.modules.security.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.io.Serializable;

/** 业务系统单点登录请求。 */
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

    @ApiModelProperty(value = "HMAC-SHA256 签名", required = true)
    @NotBlank
    @Pattern(regexp = "(?i)[0-9a-f]{64}")
    private String signature;
}
