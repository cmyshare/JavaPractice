package com.open.redis.dto;

import javax.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 用户DTO类
 * @author cmy
 * @version 1.0
 * @date 2026/04/18
 */
@Data
public class UserDTO {
    
    /**
     * 用户ID
     */
    private Long id;
    
    /**
     * 用户名
     */
    @NotBlank(message = "用户名不能为空")
    private String username;
    
    /**
     * 密码
     */
    @NotBlank(message = "密码不能为空")
    private String password;
    
    /**
     * 邮箱
     */
    @NotBlank(message = "邮箱不能为空")
    private String email;
    
    /**
     * 手机号
     */
    @NotBlank(message = "手机号不能为空")
    private String phone;
}