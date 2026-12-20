package io.github.bookmole511.approval;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class ApprovalApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void createApproval() throws Exception {
        String requester = token("requester-create");

        mockMvc.perform(post("/api/v1/approvals")
                        .header("Authorization", "Bearer " + requester)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"출장비","type":"expense","amount":120000,"approvers":["kim-create","lee-create"]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("pending"))
                .andExpect(jsonPath("$.data.currentApprover").value("kim-create"))
                .andExpect(jsonPath("$.data.approvers[0]").value("kim-create"))
                .andExpect(jsonPath("$.data.approvers[1]").value("lee-create"));
    }

    @Test
    void advanceToNextApprover() throws Exception {
        String requester = token("requester-advance");
        String first = token("kim-advance");
        String second = token("lee-advance");
        String id = create(requester, "kim-advance", "lee-advance");

        mockMvc.perform(patch("/api/v1/approvals/" + id + "/status")
                        .header("Authorization", "Bearer " + first)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"approved","comment":"1차 확인"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("pending"))
                .andExpect(jsonPath("$.data.currentApprover").value("lee-advance"));

        mockMvc.perform(patch("/api/v1/approvals/" + id + "/status")
                        .header("Authorization", "Bearer " + second)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"approved","comment":"2차 확인"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("approved"))
                .andExpect(jsonPath("$.data.currentApprover").value("lee-advance"));

        mockMvc.perform(get("/api/v1/approvals/" + id + "/history")
                        .header("Authorization", "Bearer " + requester))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[1].comment").value("1차 확인"))
                .andExpect(jsonPath("$.data[2].comment").value("2차 확인"));
    }

    @Test
    void rejectWhenUserCannotViewOrApprove() throws Exception {
        String requester = token("requester-deny");
        String outsider = token("outsider-deny");
        String id = create(requester, "kim-deny");

        mockMvc.perform(get("/api/v1/approvals/" + id)
                        .header("Authorization", "Bearer " + outsider))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        mockMvc.perform(patch("/api/v1/approvals/" + id + "/status")
                        .header("Authorization", "Bearer " + requester)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"approved"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void emptyStatusFilterStillReturnsRows() throws Exception {
        String requester = token("requester-filter");
        create(requester, "kim-filter");

        mockMvc.perform(get("/api/v1/approvals")
                        .param("status", "")
                        .header("Authorization", "Bearer " + requester))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagination.total").value(1))
                .andExpect(jsonPath("$.data[0].title").value("출장비"));
    }

    @Test
    void validationFailureIncludesFieldErrors() throws Exception {
        String requester = token("requester-valid");

        mockMvc.perform(post("/api/v1/approvals")
                        .header("Authorization", "Bearer " + requester)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"","type":"expense","amount":-1,"approvers":["kim-valid"]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[?(@.field=='title')]").exists())
                .andExpect(jsonPath("$.error.details[?(@.field=='amount')]").exists());
    }

    private String create(String requesterToken, String... approvers) throws Exception {
        StringBuilder approverJson = new StringBuilder();
        for (int i = 0; i < approvers.length; i++) {
            if (i > 0) {
                approverJson.append(',');
            }
            approverJson.append('"').append(approvers[i]).append('"');
        }
        MvcResult result = mockMvc.perform(post("/api/v1/approvals")
                        .header("Authorization", "Bearer " + requesterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"출장비","type":"expense","amount":120000,"approvers":[%s]}
                                """.formatted(approverJson)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.path("data").path("id").asText();
    }

    @Test
    void loginRejectsWrongPassword() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"loginId":"requester-001","password":"wrong-password"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.message").value("아이디 또는 비밀번호가 올바르지 않습니다."));
    }

    @Test
    void refreshRotatesTokenAndLogoutRevokesIt() throws Exception {
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"loginId":"requester-001","password":"password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn();
        JsonNode loginBody = objectMapper.readTree(login.getResponse().getContentAsString()).path("data");
        String refreshToken = loginBody.path("refreshToken").asText();

        MvcResult refreshed = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"%s"}
                                """.formatted(refreshToken)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode refreshedBody = objectMapper.readTree(refreshed.getResponse().getContentAsString()).path("data");
        String newAccessToken = refreshedBody.path("accessToken").asText();
        String newRefreshToken = refreshedBody.path("refreshToken").asText();

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"%s"}
                                """.formatted(refreshToken)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + newAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"%s"}
                                """.formatted(newRefreshToken)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"%s"}
                                """.formatted(newRefreshToken)))
                .andExpect(status().isUnauthorized());
    }

    private String token(String userId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"loginId":"%s","password":"password"}
                                """.formatted(userId)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data")
                .path("accessToken")
                .asText();
    }
}
