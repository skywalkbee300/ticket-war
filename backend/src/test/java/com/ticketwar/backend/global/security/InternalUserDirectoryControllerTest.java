package com.ticketwar.backend.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

class InternalUserDirectoryControllerTest {

  private InternalUserDirectoryProperties properties;
  private UserRepository userRepository;
  private InternalUserDirectoryController controller;

  @BeforeEach
  void setUp() {
    properties = new InternalUserDirectoryProperties();
    properties.setToken("directory-token");
    userRepository = mock(UserRepository.class);
    controller = new InternalUserDirectoryController(properties, userRepository);
  }

  @Test
  void resolveByEmail_shouldReturnActiveUserIdWithValidToken() {
    User user = mock(User.class);
    when(user.getId()).thenReturn(42L);
    when(user.isActive()).thenReturn(true);
    when(userRepository.findByEmail("friend@example.com")).thenReturn(Optional.of(user));
    MockHttpServletRequest request = requestWithToken("directory-token");

    var response =
        controller.resolveByEmail(
            request,
            new InternalUserDirectoryController.UserDirectoryRequest("friend@example.com"));

    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().userId()).isEqualTo(42L);
  }

  @Test
  void resolveByEmail_shouldRejectWrongToken() {
    assertThatThrownBy(
            () ->
                controller.resolveByEmail(
                    requestWithToken("wrong-token"),
                    new InternalUserDirectoryController.UserDirectoryRequest("friend@example.com")))
        .isInstanceOf(ResponseStatusException.class)
        .satisfies(
            throwable ->
                assertThat(((ResponseStatusException) throwable).getStatusCode().value())
                    .isEqualTo(401));
  }

  @Test
  void resolveByEmail_shouldHideInactiveUser() {
    User user = mock(User.class);
    when(user.isActive()).thenReturn(false);
    when(userRepository.findByEmail("friend@example.com")).thenReturn(Optional.of(user));

    assertThatThrownBy(
            () ->
                controller.resolveByEmail(
                    requestWithToken("directory-token"),
                    new InternalUserDirectoryController.UserDirectoryRequest("friend@example.com")))
        .isInstanceOf(ResponseStatusException.class)
        .satisfies(
            throwable ->
                assertThat(((ResponseStatusException) throwable).getStatusCode().value())
                    .isEqualTo(404));
  }

  private MockHttpServletRequest requestWithToken(String token) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("X-Internal-Service-Token", token);
    return request;
  }
}
