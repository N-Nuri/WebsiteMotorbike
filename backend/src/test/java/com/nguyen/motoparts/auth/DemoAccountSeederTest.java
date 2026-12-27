package com.nguyen.motoparts.auth;

import com.nguyen.motoparts.account.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Hai tài khoản khách dùng thử được tạo khi đặt DEMO_PASSWORD. Cách chạy giống {@link AuthSecurityTest}. */
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
@SpringBootTest(
        classes = AuthSecurityTest.TestApp.class,
        properties = {
                "spring.datasource.url=${TEST_DB_URL}",
                "spring.datasource.username=${TEST_DB_USERNAME:postgres}",
                "spring.datasource.password=${TEST_DB_PASSWORD:}",
                "spring.jpa.hibernate.ddl-auto=update",
                "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
                "app.cors.allowed-origins=http://localhost:5173",
                "app.demo.password=DemoTest123"
        })
@AutoConfigureMockMvc
class DemoAccountSeederTest {

    @Autowired MockMvc mvc;
    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;

    private void assertCustomerCanLogin(String email, String password) throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"));
    }

    @Test
    void startupCreatesTwoCustomerAccountsThatCanLogIn() throws Exception {
        assertCustomerCanLogin("khach1@motoparts.demo", "DemoTest123");
        assertCustomerCanLogin("khach2@motoparts.demo", "DemoTest123");
    }

    @Test
    void runningAgainKeepsTheExistingPassword() throws Exception {
        new DemoAccountSeeder(authService, userRepository, "AnotherPass123").run(null);

        assertCustomerCanLogin("khach1@motoparts.demo", "DemoTest123");
    }

    @Test
    void passwordShorterThanEightCharactersCreatesNothing() {
        userRepository.findByEmailIgnoreCase("khach2@motoparts.demo").ifPresent(userRepository::delete);

        new DemoAccountSeeder(authService, userRepository, "short").run(null);

        assertFalse(userRepository.existsByEmailIgnoreCase("khach2@motoparts.demo"));
        new DemoAccountSeeder(authService, userRepository, "DemoTest123").run(null);
    }
}
