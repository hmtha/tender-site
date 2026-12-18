package com.example.tender.service;

import com.example.tender.domain.Role;
import com.example.tender.domain.User;
import com.example.tender.dto.RegisterForm;
import com.example.tender.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 用户注册、检索与账号维护。 */
@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public Optional<User> findByUsername(String username) {
        if (!StringUtils.hasText(username)) {
            return Optional.empty();
        }
        return userRepository.findByUsername(username.trim());
    }

    public User getByUsername(String username) {
        return findByUsername(username)
                .orElseThrow(() -> new BusinessException("用户不存在：" + username));
    }

    public User getById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new BusinessException("用户不存在：" + id));
    }

    /** 供应商自助注册，角色固定为 BIDDER。 */
    @Transactional
    public User register(RegisterForm form) {
        String username = form.getUsername().trim();
        if (userRepository.existsByUsername(username)) {
            throw new BusinessException("账号 " + username + " 已被注册，请更换");
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(form.getPassword()));
        user.setRealName(form.getRealName().trim());
        user.setCompanyName(form.getCompanyName().trim());
        user.setEmail(trimToNull(form.getEmail()));
        user.setPhone(trimToNull(form.getPhone()));
        user.setRole(Role.BIDDER);
        user.setEnabled(true);
        return userRepository.save(user);
    }

    @Transactional
    public void recordLogin(String username) {
        findByUsername(username).ifPresent(u -> {
            u.setLastLoginAt(LocalDateTime.now());
            userRepository.save(u);
        });
    }

    @Transactional
    public void updateProfile(String username, String realName, String companyName, String email, String phone) {
        User user = getByUsername(username);
        if (StringUtils.hasText(realName)) {
            user.setRealName(realName.trim());
        }
        if (StringUtils.hasText(companyName)) {
            user.setCompanyName(companyName.trim());
        }
        user.setEmail(trimToNull(email));
        user.setPhone(trimToNull(phone));
        userRepository.save(user);
    }

    @Transactional
    public void changePassword(String username, String oldPassword, String newPassword, String confirmPassword) {
        User user = getByUsername(username);
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new BusinessException("原密码不正确");
        }
        if (newPassword == null || newPassword.length() < 6 || newPassword.length() > 32) {
            throw new BusinessException("新密码长度需为 6-32 位");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw new BusinessException("两次输入的新密码不一致");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    public Page<User> search(String keyword, Pageable pageable) {
        if (!StringUtils.hasText(keyword)) {
            return userRepository.findAll(pageable);
        }
        String kw = keyword.trim();
        return userRepository
                .findByUsernameContainingIgnoreCaseOrCompanyNameContainingIgnoreCaseOrRealNameContainingIgnoreCase(
                        kw, kw, kw, pageable);
    }

    /** 启用 / 停用账号。管理员不能停用自己，也不能停用最后一个启用的管理员。 */
    @Transactional
    public void setEnabled(Long userId, boolean enabled, String operatorUsername) {
        User user = getById(userId);
        if (!enabled) {
            if (user.getUsername().equals(operatorUsername)) {
                throw new BusinessException("不能停用当前登录的账号");
            }
            if (user.isAdmin() && countEnabledAdmins() <= 1) {
                throw new BusinessException("系统至少需要保留一个启用的管理员账号");
            }
        }
        user.setEnabled(enabled);
        userRepository.save(user);
    }

    /** 管理员重置指定账号的密码（无需原密码）。 */
    @Transactional
    public void resetPassword(Long userId, String newPassword) {
        if (newPassword == null || newPassword.length() < 6 || newPassword.length() > 32) {
            throw new BusinessException("新密码长度需为 6-32 位");
        }
        User user = getById(userId);
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    public long countEnabledAdmins() {        return userRepository.findAll().stream()
                .filter(u -> u.getRole() == Role.ADMIN && u.isEnabled())
                .count();
    }

    public long countSuppliers() {
        return userRepository.countByRole(Role.BIDDER);
    }

    public List<User> findAll() {
        return userRepository.findAll();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
