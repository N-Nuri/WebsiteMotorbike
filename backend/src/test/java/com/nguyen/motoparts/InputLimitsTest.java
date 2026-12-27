package com.nguyen.motoparts;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nguyen.motoparts.common.exception.GlobalExceptionHandler;
import com.nguyen.motoparts.common.storage.PhotoStorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Dữ liệu quá dài hoặc quá lớn phải trả câu báo lỗi rõ ràng, không được thành lỗi hệ thống (500). */
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
@SpringBootTest(
        classes = MotoPartsApplication.class,
        properties = {
                "spring.datasource.url=${TEST_DB_URL}",
                "spring.datasource.username=${TEST_DB_USERNAME:postgres}",
                "spring.datasource.password=${TEST_DB_PASSWORD:}",
                "spring.jpa.hibernate.ddl-auto=update",
                "spring.jpa.show-sql=false",
                "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
                "app.admin.email=admin-test@example.com",
                "app.admin.password=AdminPass123"
        })
@AutoConfigureMockMvc
class InputLimitsTest {

    private static final String PASSWORD = "Passw0rd!x";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockBean PhotoStorageService photoStorage;

    private record Reply(int status, JsonNode body) {
        @Override
        public String toString() {
            String text = String.valueOf(body);
            return status + " " + (text.length() > 160 ? text.substring(0, 160) + "..." : text);
        }
    }

    private Reply send(MockHttpServletRequestBuilder request, String token) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        MvcResult r = mvc.perform(request).andReturn();
        String text = r.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return new Reply(r.getResponse().getStatus(), text.isBlank() ? null : json.readTree(text));
    }

    private Reply postJson(String url, Object body, String token) throws Exception {
        return send(post(url).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)), token);
    }

    private String adminToken() throws Exception {
        return postJson("/api/auth/login", Map.of("email", "admin-test@example.com", "password", "AdminPass123"), null)
                .body().get("token").asText();
    }

    private static Map<String, Object> bike(String field, Object value) {
        String id = UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> body = new LinkedHashMap<>(Map.of("name", "Xe " + id, "price", 1000000, "status", "SOLD",
                "brand", "Honda", "model", "Vision", "registrationYear", 2020, "ownerCount", 1,
                "accidentHistory", "Không", "chassisNumber", "C" + id));
        body.put("engineNumber", "E" + id);
        body.put("odometerAtIntake", 100);
        body.put(field, value);
        return body;
    }

    private static void print(String input, Object expected, Object actual) {
        System.out.println("input: " + input + " | expected: " + expected + " | actual: " + actual);
    }

    @Test
    void longMotorbikeTextIsRejectedWithAMessage() throws Exception {
        String admin = adminToken();
        for (String field : new String[]{"name", "brand", "model", "accidentHistory", "chassisNumber", "engineNumber"}) {
            Reply r = postJson("/api/admin/motorbikes", bike(field, "x".repeat(300)), admin);
            print(field + " = 300 ký tự", 400, r);
            assertEquals(400, r.status(), field);
        }
    }

    @Test
    void longSparePartTextIsRejectedWithAMessage() throws Exception {
        String admin = adminToken();
        for (String field : new String[]{"name", "partType"}) {
            Map<String, Object> body = new LinkedHashMap<>(Map.of("name", "Nhớt", "price", 1000, "status", "SOLD",
                    "partType", "Nhớt", "partOrigin", "GENUINE"));
            body.put(field, "y".repeat(300));
            Reply r = postJson("/api/admin/spare-parts", body, admin);
            print(field + " = 300 ký tự", 400, r);
            assertEquals(400, r.status(), field);
        }
    }

    @Test
    void longPhotoCaptionIsRejectedBeforeUploading() throws Exception {
        String admin = adminToken();
        when(photoStorage.upload(any(), any())).thenReturn("motorbikes/a.png");
        when(photoStorage.publicUrl(any())).thenReturn("http://localhost/a.png");
        String id = postJson("/api/admin/motorbikes", bike("price", 2000000), admin).body().get("productId").asText();

        Reply r = send(multipart("/api/admin/motorbikes/" + id + "/photos")
                .file(new MockMultipartFile("file", "a.png", "image/png", new byte[]{1}))
                .param("caption", "c".repeat(300)), admin);

        print("chú thích ảnh 300 ký tự", 400, r);
        assertEquals(400, r.status());
        org.mockito.Mockito.verify(photoStorage, org.mockito.Mockito.never()).upload(any(), any());
    }

    @Test
    void longEmailIsReportedAsTooLongNotAsAlreadyRegistered() throws Exception {
        String email = "a".repeat(60) + "@" + ("b".repeat(60) + ".").repeat(4) + "test";
        Reply r = postJson("/api/auth/register", Map.of("email", email, "password", PASSWORD), null);
        print("email " + email.length() + " ký tự", 400, r);
        assertEquals(400, r.status());
    }

    @Test
    void hugePageNumberGivesAnEmptyPage() throws Exception {
        Reply r = send(get("/api/products?page=999999999&size=50"), null);
        print("page=999999999&size=50", "200, không có sản phẩm", r);
        assertEquals(200, r.status());
        assertEquals(0, r.body().get("items").size());
    }

    @Test
    void percentSignInTheSearchBoxIsAnOrdinaryCharacter() throws Exception {
        String admin = adminToken();
        postJson("/api/admin/motorbikes", bike("price", 3000000), admin);
        Reply r = send(get("/api/products").param("keyword", "%"), null);
        int matches = 0;
        for (JsonNode item : r.body().get("items")) {
            if (!item.get("name").asText().contains("%")) {
                matches++;
            }
        }
        print("tìm '%'", "0 sản phẩm không chứa '%'", matches);
        assertEquals(0, matches);
    }

    @RestController
    static class TooLargeController {
        @GetMapping("/too-large")
        void fail() {
            throw new MaxUploadSizeExceededException(5 * 1024 * 1024);
        }
    }

    @Test
    void oversizedUploadExplainsTheLimit() throws Exception {
        MvcResult r = MockMvcBuilders.standaloneSetup(new TooLargeController())
                .setControllerAdvice(new GlobalExceptionHandler()).build()
                .perform(get("/too-large")).andReturn();
        String message = json.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("message").asText();
        print("ảnh lớn hơn 5MB", "413 Mỗi ảnh tối đa 5MB.", r.getResponse().getStatus() + " " + message);
        assertEquals(413, r.getResponse().getStatus());
        assertEquals("Mỗi ảnh tối đa 5MB.", message);
    }
}
