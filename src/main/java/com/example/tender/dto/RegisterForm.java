package com.example.tender.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 供应商注册表单。 */
public class RegisterForm {

    @NotBlank(message = "登录账号不能为空")
    @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]{3,19}$",
            message = "账号需以字母开头，由 4-20 位字母、数字或下划线组成")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需为 6-32 位")
    private String password;

    @NotBlank(message = "请再次输入密码")
    private String confirmPassword;

    @NotBlank(message = "联系人不能为空")
    @Size(max = 50, message = "联系人不能超过 50 个字符")
    private String realName;

    @NotBlank(message = "企业名称不能为空")
    @Size(max = 150, message = "企业名称不能超过 150 个字符")
    private String companyName;

    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱不能超过 100 个字符")
    private String email;

    @Pattern(regexp = "^$|^[0-9+\\-() ]{6,30}$", message = "联系电话格式不正确")
    private String phone;

    @AssertTrue(message = "两次输入的密码不一致")
    public boolean isPasswordConfirmed() {
        if (password == null || confirmPassword == null) {
            return true;
        }
        return password.equals(confirmPassword);
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getConfirmPassword() {
        return confirmPassword;
    }

    public void setConfirmPassword(String confirmPassword) {
        this.confirmPassword = confirmPassword;
    }

    public String getRealName() {
        return realName;
    }

    public void setRealName(String realName) {
        this.realName = realName;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }
}
