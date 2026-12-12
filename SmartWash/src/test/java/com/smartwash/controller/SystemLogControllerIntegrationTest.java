package com.smartwash.controller;

import com.smartwash.utils.JwtUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 运行日志查询接口集成测试（test profile：H2 + mock Redis）。
 *
 * <p>验证：{@code /admin/system-logs} 的匿名 401 / user 403 / admin 200 三层权限，
 * 以及 admin 能读到 logDir 下写入的日志文件内容（端到端契约）。
 */
@SpringBootTest(properties = "smartwash.log.dir=target/test-system-logs")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("运行日志查询接口集成测试")
class SystemLogControllerIntegrationTest {

    private static final String PHONE = "13900139000";
    private static final String ADMIN_NAME = "log_admin";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private JwtUtil jwtUtil;

    @MockBean
    private StringRedisTemplate stringRedisTemplate;
    @MockBean
    private ValueOperations<String, String> valueOperations;

    private String userToken;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        lenient().when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().when(valueOperations.get(anyString())).thenReturn(null);
        lenient().when(stringRedisTemplate.hasKey(anyString())).thenReturn(false);

        jdbcTemplate.update("DELETE FROM users WHERE phone_number = ?", PHONE);
        jdbcTemplate.update("DELETE FROM admin_users WHERE username = ?", ADMIN_NAME);
        jdbcTemplate.update("INSERT INTO users(user_id, school_id, phone_number, password) VALUES (9101, 1, ?, 'pwd')", PHONE);
        jdbcTemplate.update("INSERT INTO admin_users(admin_id, username, password_hash, role_id) VALUES (9101, ?, 'pwd', 1)", ADMIN_NAME);

        Path dir = Paths.get("target/test-system-logs");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("smartwash.log"),
                "2026-12-13 00:00:00.000 [main] [] [android/lite/1.0.0/wifi] INFO  c.s.Test - 集成测试日志\n",
                StandardCharsets.UTF_8);

        userToken = jwtUtil.generatorToken("user-" + PHONE);
        adminToken = jwtUtil.generatorToken("admin-" + ADMIN_NAME);
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM users WHERE phone_number = ?", PHONE);
        jdbcTemplate.update("DELETE FROM admin_users WHERE username = ?", ADMIN_NAME);
    }

    @Test
    @DisplayName("匿名访问运行日志：401")
    void anonymous_401() throws Exception {
        mockMvc.perform(get("/admin/system-logs"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("user 角色访问运行日志：403")
    void userRole_403() throws Exception {
        mockMvc.perform(get("/admin/system-logs").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("admin 访问运行日志：200 且读到文件内容")
    void admin_200_readsLogFile() throws Exception {
        mockMvc.perform(get("/admin/system-logs").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.file").value("smartwash.log"))
                .andExpect(jsonPath("$.data.records[0].message").value("集成测试日志"))
                .andExpect(jsonPath("$.data.records[0].platform").value("android"))
                .andExpect(jsonPath("$.data.records[0].appChannel").value("lite"));
    }
}
