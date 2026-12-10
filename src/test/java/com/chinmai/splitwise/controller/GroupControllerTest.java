package com.chinmai.splitwise.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.chinmai.splitwise.dto.GroupResponse;
import com.chinmai.splitwise.exception.GlobalExceptionHandler;
import com.chinmai.splitwise.exception.ResourceNotFoundException;
import com.chinmai.splitwise.service.GroupService;

public class GroupControllerTest {

    private MockMvc mockMvc;

    @Mock
    private GroupService groupService;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
        mockMvc = MockMvcBuilders.standaloneSetup(new GroupController(groupService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    public void createGroup_Returns201() throws Exception {
        String json = "{\"name\": \"Trip to Hawaii\"}";
        mockMvc.perform(post("/api/groups?creatorUserId=1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isCreated());
    }

    @Test
    public void createGroup_BlankName_Returns400() throws Exception {
        String json = "{\"name\": \"\"}";
        mockMvc.perform(post("/api/groups?creatorUserId=1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void addMemberToGroup_Returns201() throws Exception {
        mockMvc.perform(post("/api/groups/1/members/2"))
                .andExpect(status().isCreated());
    }

    @Test
    public void createGroup_InvalidUser_Returns404() throws Exception {
        String json = "{\"name\": \"Trip to Hawaii\"}";
        Mockito.doThrow(new ResourceNotFoundException("User not found"))
                .when(groupService).createGroup(any(), eq(999L));

        mockMvc.perform(post("/api/groups?creatorUserId=999")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isNotFound());
    }

    @Test
    public void addSameMemberTwice_Returns400() throws Exception {
        Mockito.doThrow(new IllegalArgumentException("User already in group"))
                .when(groupService).addMember(1L, 2L);

        mockMvc.perform(post("/api/groups/1/members/2"))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void addNonExistentUserOrGroup_Returns404() throws Exception {
        Mockito.doThrow(new ResourceNotFoundException("Not found"))
                .when(groupService).addMember(999L, 999L);

        mockMvc.perform(post("/api/groups/999/members/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void getMyGroups_Returns200() throws Exception {
        Mockito.when(groupService.getMyGroups())
                .thenReturn(List.of(new GroupResponse(1L, "Goa Trip", "Alice")));

        mockMvc.perform(get("/api/groups"))
                .andExpect(status().isOk());
    }
}
