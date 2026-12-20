package org.example.librarymanagement.auth.security;

import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.loan.repository.LoanRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/** Kimin hansı üzvün adına əməliyyat edə biləcəyini müəyyən edir. SpEL-də @access kimi çağırılır. */
@Component("access")
@RequiredArgsConstructor
public class AccessPolicy {

    private final LoanRepository loanRepository;

    public boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }

    public Long memberIdOf(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof AppUserDetails user) {
            return user.getMemberId();
        }
        return null;
    }

    public boolean canActAsMember(Authentication authentication, Long memberId) {
        return isAdmin(authentication) || (memberId != null && memberId.equals(memberIdOf(authentication)));
    }

    /** İcarə mövcud deyilsə true qaytarır: bu halda Service özü 404 qaytarır. */
    public boolean canAccessLoan(Authentication authentication, Long loanId) {
        if (isAdmin(authentication)) {
            return true;
        }
        Long ownMemberId = memberIdOf(authentication);
        if (ownMemberId == null) {
            return false;
        }
        return loanRepository.findPartiesById(loanId)
                .map(parties -> ownMemberId.equals(parties.getMemberId()))
                .orElse(true);
    }

    /** ADMIN istənilən memberId ilə, USER yalnız özününkü ilə axtarış edə bilər. */
    public Long effectiveMemberId(Authentication authentication, Long requestedMemberId) {
        if (isAdmin(authentication)) {
            return requestedMemberId;
        }
        Long ownMemberId = memberIdOf(authentication);
        if (ownMemberId == null || (requestedMemberId != null && !requestedMemberId.equals(ownMemberId))) {
            throw new AccessDeniedException("Access denied");
        }
        return ownMemberId;
    }
}
