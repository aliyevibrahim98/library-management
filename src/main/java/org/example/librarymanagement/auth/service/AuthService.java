package org.example.librarymanagement.auth.service;

import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.auth.dto.AuthResponse;
import org.example.librarymanagement.auth.dto.RegisterRequest;
import org.example.librarymanagement.auth.dto.UserInfoResponse;
import org.example.librarymanagement.auth.jwt.JwtService;
import org.example.librarymanagement.auth.security.AppUserDetails;
import org.example.librarymanagement.common.exception.DuplicateResourceException;
import org.example.librarymanagement.member.entity.Member;
import org.example.librarymanagement.member.enums.MemberErrorCode;
import org.example.librarymanagement.member.repository.MemberRepository;
import org.example.librarymanagement.user.entity.User;
import org.example.librarymanagement.user.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String TOKEN_TYPE = "Bearer";

    private final UserRepository userRepository;
    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    /** Qeydiyyat zamanı həm Member, həm də USER rolunda User yaradılır (tək tranzaksiya). */
    @Transactional
    public UserInfoResponse register(RegisterRequest request) {
        String email = request.email();
        if (userRepository.existsByEmailIgnoreCase(email) || memberRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException(MemberErrorCode.DUPLICATE_EMAIL, email);
        }
        try {
            Member member = memberRepository.save(
                    new Member(request.firstName(), request.lastName(), email));
            User user = userRepository.saveAndFlush(
                    User.createUser(email, passwordEncoder.encode(request.password()), member.getId()));
            return new UserInfoResponse(user.getId(), user.getEmail(), user.getRole(), user.getMemberId());
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException(MemberErrorCode.DUPLICATE_EMAIL, email);
        }
    }

    /** Yanlış e-poçt və ya parol olduqda AuthenticationException (BadCredentialsException) atılır. */
    public AuthResponse login(String email, String password) {
        Authentication authentication = authenticationManager
                .authenticate(new UsernamePasswordAuthenticationToken(email, password));
        AppUserDetails user = (AppUserDetails) authentication.getPrincipal();
        return new AuthResponse(jwtService.generateToken(user), TOKEN_TYPE,
                jwtService.getTtl().toSeconds(), user.getEmail(), user.getRole(), user.getMemberId());
    }
}
