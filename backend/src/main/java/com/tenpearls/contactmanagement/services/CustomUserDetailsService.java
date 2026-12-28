package com.tenpearls.contactmanagement.services;

import com.tenpearls.contactmanagement.model.User;
import com.tenpearls.contactmanagement.repository.UserRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String subject) throws UsernameNotFoundException {
        Long userId = parseUserId(subject);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        int tokenVersion = user.getTokenVersion() != null ? user.getTokenVersion() : 0;
        return new CustomUserDetails(user.getId(), user.getPassword(), tokenVersion);
    }

    private Long parseUserId(String subject) {
        if (subject == null || subject.trim().isEmpty()) {
            throw new UsernameNotFoundException("User not found");
        }
        try {
            return Long.valueOf(subject.trim());
        } catch (NumberFormatException ex) {
            throw new UsernameNotFoundException("User not found");
        }
    }

    public static class CustomUserDetails extends org.springframework.security.core.userdetails.User {
        private final Long userId;
        private final int tokenVersion;

        public CustomUserDetails(Long userId, String password, int tokenVersion) {
            super(String.valueOf(userId), password, List.of(new SimpleGrantedAuthority("ROLE_USER")));
            this.userId = userId;
            this.tokenVersion = tokenVersion;
        }

        public Long getUserId() {
            return userId;
        }

        public int getTokenVersion() {
            return tokenVersion;
        }
    }
}
