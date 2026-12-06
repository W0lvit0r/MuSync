package org.wolvitor.common;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;
import org.wolvitor.common.auth.AuthContext;
import org.wolvitor.common.controller.CampaignController;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.common.utils.AuthUtils;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JwtInterceptorTest {

    private final CampaignRepository campaignRepository = mock(CampaignRepository.class);
    private final JwtInterceptor interceptor = new JwtInterceptor(campaignRepository);
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @BeforeEach
    void setUp() {
        new AuthUtils(mock(UserRepository.class), "test-secret-that-is-long-enough-for-hs256!");
    }

    private MockHttpServletRequest request(String token, Map<String, String> pathVariables) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/whatever");
        if (token != null) {
            request.addHeader("Authorization", "Bearer " + token);
        }
        request.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, pathVariables);
        return request;
    }

    @Test
    void missingTokenIs401() throws Exception {
        assertThat(interceptor.preHandle(request(null, Map.of()), response, new Object())).isFalse();
        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void invalidTokenIs401NotAServerError() throws Exception {
        assertThat(interceptor.preHandle(request("garbage", Map.of()), response, new Object())).isFalse();
        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void validTokenStoresTheUserIdOnTheRequest() throws Exception {
        MockHttpServletRequest request = request(AuthUtils.createToken(5L), Map.of());

        assertThat(interceptor.preHandle(request, response, new Object())).isTrue();
        assertThat(request.getAttribute(AuthContext.CURRENT_USER_ID)).isEqualTo(5L);
        verify(campaignRepository, never()).isMember(any(), any());
    }

    @Test
    void campaignMemberIsLetThrough() throws Exception {
        when(campaignRepository.isMember(3L, 5L)).thenReturn(true);

        assertThat(interceptor.preHandle(request(AuthUtils.createToken(5L), Map.of("campaignId", "3")), response, new Object()))
                .isTrue();
    }

    @Test
    void nonMemberIs403() throws Exception {
        when(campaignRepository.isMember(3L, 5L)).thenReturn(false);

        assertThat(interceptor.preHandle(request(AuthUtils.createToken(5L), Map.of("campaignId", "3")), response, new Object()))
                .isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void nonNumericCampaignIdIsDenied() throws Exception {
        assertThat(interceptor.preHandle(request(AuthUtils.createToken(5L), Map.of("campaignId", "abc")), response, new Object()))
                .isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void idOnCampaignControllerRoutesIsACampaignId() throws Exception {
        HandlerMethod handler = new HandlerMethod(mock(CampaignController.class),
                CampaignController.class.getMethod("getCampaignById", long.class));
        when(campaignRepository.isMember(8L, 5L)).thenReturn(false);

        assertThat(interceptor.preHandle(request(AuthUtils.createToken(5L), Map.of("id", "8")), response, handler))
                .isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void idOnOtherRoutesIsNotTreatedAsACampaignId() throws Exception {
        assertThat(interceptor.preHandle(request(AuthUtils.createToken(5L), Map.of("id", "8")), response, new Object()))
                .isTrue();
        verify(campaignRepository, never()).isMember(any(), any());
    }

    @Test
    void preflightRequestsPass() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/1/notes");

        assertThat(interceptor.preHandle(request, response, new Object())).isTrue();
    }
}
