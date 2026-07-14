package com.ticketwar.backend.global.security;

import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/internal/user-directory")
public class InternalUserDirectoryController {

  private final InternalUserDirectoryProperties properties;
  private final UserRepository userRepository;

  public InternalUserDirectoryController(
      InternalUserDirectoryProperties properties, UserRepository userRepository) {
    this.properties = properties;
    this.userRepository = userRepository;
  }

  @PostMapping("/resolve-by-email")
  public ResponseEntity<UserDirectoryResponse> resolveByEmail(
      HttpServletRequest servletRequest, @Valid @RequestBody UserDirectoryRequest request) {
    requireInternalToken(servletRequest);
    User user =
        userRepository
            .findByEmail(request.email().trim())
            .filter(User::isActive)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Active user not found."));
    return ResponseEntity.ok(new UserDirectoryResponse(user.getId()));
  }

  private void requireInternalToken(HttpServletRequest request) {
    if (!properties.isConfigured()) {
      throw new ResponseStatusException(
          HttpStatus.SERVICE_UNAVAILABLE, "User directory token is not configured.");
    }
    if (!properties.matches(request.getHeader(properties.getTokenHeader()))) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Internal token is required.");
    }
  }

  public record UserDirectoryRequest(@NotBlank @Email @Size(max = 120) String email) {}

  public record UserDirectoryResponse(Long userId) {}
}
