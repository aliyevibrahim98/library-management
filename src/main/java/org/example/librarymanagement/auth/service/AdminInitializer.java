package org.example.librarymanagement.auth.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.librarymanagement.auth.config.AdminProperties;
import org.example.librarymanagement.user.entity.User;
import org.example.librarymanagement.user.repository.UserRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Tətbiq başlayanda ilk ADMIN hesabını yaradır (artıq varsa heç nə etmir). */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminProperties adminProperties;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByEmailIgnoreCase(adminProperties.email())) {
            return;
        }
        userRepository.save(User.createAdmin(adminProperties.email(),
                passwordEncoder.encode(adminProperties.password())));
        log.info("Initial admin account created: {}", adminProperties.email());
    }
}
