package org.wolvitor.common.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.services.UserService;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    // Regression test for the bug fixed alongside the Inventory FE work:
    // User.campaigns is a bidirectional @ManyToMany with Campaign.users/
    // owner/coOwners, and neither entity breaks the cycle for Jackson.
    // Returning the raw entity (as this endpoint used to) recurses forever
    // for any user who belongs to a campaign, producing a 500. Building a
    // self-referencing User/Campaign pair here reproduces exactly that
    // shape; the controller must map to UserSummaryDTO before it reaches
    // Jackson, or this test hangs/fails instead of asserting cleanly.
    @Test
    void getUserByIdReturnsSummaryEvenWhenUserBelongsToACampaign() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        User user = new User();
        user.setId(2L);
        user.setName("inventory-tester");
        user.setEmail("inventory-tester@example.invalid");
        user.setLoginCode("should-not-be-serialized");

        Campaign campaign = new Campaign();
        campaign.setId(10L);
        campaign.setName("Inventory Test Campaign");
        campaign.setOwner(user);
        campaign.setUsers(List.of(user));

        user.setCampaigns(List.of(campaign));

        when(userService.getUserById(2L)).thenReturn(user);

        mockMvc.perform(get("/api/users/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2))
                .andExpect(jsonPath("$.name").value("inventory-tester"))
                .andExpect(jsonPath("$.loginCode").doesNotExist())
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.campaigns").doesNotExist());
    }
}
