
package com.praveen.chirp.auth;

import com.praveen.chirp.user.dto.CreateUserRequest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class JwtAuthorizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private tools.jackson.databind.ObjectMapper objectMapper;

    private final String username = "jwt_test_user";
    private final String password = "StrongTestPassword123!";

    @BeforeEach
    void registerTestUser() throws Exception {

        CreateUserRequest request = new CreateUserRequest(
                username,
                "jwt_test@example.com",
                password);

        mockMvc.perform(post("/api/v1/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }

    private String obtainAccessToken() throws Exception {

        String loginRequest = """
                {
                    "usernameOrEmail": "jwt_test_user",
                    "password": "StrongTestPassword123!"
                }
                """;

        String response = mockMvc.perform(
                post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        tools.jackson.databind.JsonNode json = objectMapper.readTree(response);

        return json.get("accessToken").asText();
    }

    @Test
    void getMe_shouldReturn401_whenTokenIsMissing() throws Exception {

        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getMe_shouldReturn401_whenTokenIsMalformed() throws Exception {

        mockMvc.perform(get("/api/v1/auth/me")
                .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getMe_shouldReturn200_whenTokenIsValid() throws Exception {

        String accessToken = obtainAccessToken();

        mockMvc.perform(get("/api/v1/auth/me")
                .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username));
    }

    @Test
    void getMe_shouldReturn401_whenTokenSignatureIsModified()
            throws Exception {

        String accessToken = obtainAccessToken();

        String[] parts = accessToken.split("\\.");

        // Modify the signature segment
        String modifiedSignature = parts[2].equals("A")
                ? "B"
                : "A";

        String modifiedToken = parts[0] + "."
                + parts[1] + "."
                + modifiedSignature;

        assertNotEquals(accessToken, modifiedToken);

        mockMvc.perform(get("/api/v1/auth/me")
                .header("Authorization", "Bearer " + modifiedToken))
                .andExpect(status().isUnauthorized());
    }
}
