package com.nguyen.motoparts.auth;

import com.nguyen.motoparts.account.repository.UserRepository;
import com.nguyen.motoparts.common.enums.UserRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Tạo hai tài khoản khách dùng thử khi khởi động nếu đặt DEMO_PASSWORD (mật khẩu chung, từ 8 ký tự), nên mật khẩu
 * không nằm trong code. Đã có tài khoản cùng email thì giữ nguyên.
 */
@Component
public class DemoAccountSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoAccountSeeder.class);
    private static final List<String> EMAILS = List.of("khach1@motoparts.demo", "khach2@motoparts.demo");

    private final AuthService authService;
    private final UserRepository userRepository;
    private final String password;

    public DemoAccountSeeder(AuthService authService, UserRepository userRepository,
                             @Value("${app.demo.password:}") String password) {
        this.authService = authService;
        this.userRepository = userRepository;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (password.isBlank()) {
            return;
        }
        if (password.length() < 8) {
            log.warn("DEMO_PASSWORD ngan hon 8 ky tu, bo qua tai khoan demo.");
            return;
        }
        for (String email : EMAILS) {
            if (!userRepository.existsByEmailIgnoreCase(email)) {
                userRepository.save(authService.createUser(email, password, null, UserRole.CUSTOMER));
                log.info("Da tao tai khoan demo {}", email);
            }
        }
    }
}
