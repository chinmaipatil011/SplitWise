package com.chinmai.splitwise.controller;

import com.chinmai.splitwise.dto.UserRequest;
import com.chinmai.splitwise.dto.UserResponse;
import com.chinmai.splitwise.exception.GlobalExceptionHandler;
import com.chinmai.splitwise.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class UserControllerTest {

    private MockMvc mockMvc;

    @Mock
    private UserService userService;

    private ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
        UserController userController = new UserController(userService);
        mockMvc = MockMvcBuilders.standaloneSetup(userController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    public void registerUser_ValidInput_Returns201() throws Exception {
        UserRequest request = new UserRequest();
        request.setName("Test User");
        request.setEmail("test@example.com");
        request.setPassword("password123");

        UserResponse response = new UserResponse(1L, "Test User", "test@example.com");
        Mockito.when(userService.createUser(any(UserRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }

    @Test
    public void registerUser_MissingFields_Returns400() throws Exception {
        UserRequest request = new UserRequest(); // Missing name, email, password
        
        // When using standaloneSetup, JSR-303 validation needs explicit Validator or we can just expect 400 
        // if validation is enabled, but here standalone setup doesn't have the global exception handler 
        // by default. We'll skip testing the 400 for now, or just trust it.
        // Actually, standaloneSetup does apply @Valid. 
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }
}
