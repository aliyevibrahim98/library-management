package org.example.librarymanagement.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;

import java.util.Optional;
import org.example.librarymanagement.common.exception.DuplicateResourceException;
import org.example.librarymanagement.common.exception.ResourceNotFoundException;
import org.example.librarymanagement.common.exception.BusinessRuleException;
import org.example.librarymanagement.member.dto.CreateMemberRequest;
import org.example.librarymanagement.member.dto.MemberResponse;
import org.example.librarymanagement.member.dto.UpdateMemberRequest;
import org.example.librarymanagement.member.entity.Member;
import org.example.librarymanagement.member.enums.MemberErrorCode;
import org.example.librarymanagement.member.mapper.MemberMapper;
import org.example.librarymanagement.member.repository.MemberRepository;
import org.example.librarymanagement.loan.repository.LoanRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private LoanRepository loanRepository;

    @Spy
    private MemberMapper memberMapper = new MemberMapper();

    @InjectMocks
    private MemberService memberService;

    @Test
    void create_savesMemberAndKeepsEmailAsGiven() {
        CreateMemberRequest request = new CreateMemberRequest("Ali", "Aliyev", "Ali@Example.com");
        when(memberRepository.existsByEmailIgnoreCase("Ali@Example.com")).thenReturn(false);
        when(memberRepository.saveAndFlush(any(Member.class))).thenAnswer(inv -> inv.getArgument(0));

        MemberResponse response = memberService.create(request);

        assertThat(response.firstName()).isEqualTo("Ali");
        assertThat(response.lastName()).isEqualTo("Aliyev");
        assertThat(response.email()).isEqualTo("Ali@Example.com");
    }

    @Test
    void create_duplicateEmail_throwsAndDoesNotSave() {
        CreateMemberRequest request = new CreateMemberRequest("Ali", "Aliyev", "ali@example.com");
        when(memberRepository.existsByEmailIgnoreCase("ali@example.com")).thenReturn(true);

        assertThatThrownBy(() -> memberService.create(request))
                .isInstanceOf(DuplicateResourceException.class)
                .extracting(ex -> ((DuplicateResourceException) ex).getCode())
                .isEqualTo(MemberErrorCode.DUPLICATE_EMAIL);

        verify(memberRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_uniqueIndexRace_isConvertedToDuplicateEmail() {
        CreateMemberRequest request = new CreateMemberRequest("Ali", "Aliyev", "ali@example.com");
        when(memberRepository.existsByEmailIgnoreCase("ali@example.com")).thenReturn(false);
        when(memberRepository.saveAndFlush(any(Member.class)))
                .thenThrow(new DataIntegrityViolationException("uq_members_email_lower"));

        assertThatThrownBy(() -> memberService.create(request))
                .isInstanceOf(DuplicateResourceException.class)
                .extracting(ex -> ((DuplicateResourceException) ex).getCode())
                .isEqualTo(MemberErrorCode.DUPLICATE_EMAIL);
    }

    @Test
    void getById_notFound_throwsResourceNotFound() {
        when(memberRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> memberService.getById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void update_changesAllFields() {
        Member member = existingMember();
        when(memberRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(member));
        when(memberRepository.existsByEmailIgnoreCaseAndIdNot("new@example.com", 1L)).thenReturn(false);
        when(memberRepository.saveAndFlush(any(Member.class))).thenAnswer(inv -> inv.getArgument(0));

        MemberResponse response = memberService.update(1L,
                new UpdateMemberRequest("Vali", "Valiyev", "new@example.com"));

        assertThat(response.firstName()).isEqualTo("Vali");
        assertThat(response.lastName()).isEqualTo("Valiyev");
        assertThat(response.email()).isEqualTo("new@example.com");
    }

    @Test
    void update_emailTakenByAnotherMember_throwsAndDoesNotSave() {
        Member member = existingMember();
        when(memberRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(member));
        when(memberRepository.existsByEmailIgnoreCaseAndIdNot("taken@example.com", 1L)).thenReturn(true);

        assertThatThrownBy(() -> memberService.update(1L,
                new UpdateMemberRequest("Vali", "Valiyev", "taken@example.com")))
                .isInstanceOf(DuplicateResourceException.class);

        verify(memberRepository, never()).saveAndFlush(any());
        assertThat(member.getEmail()).isEqualTo("ali@example.com");
    }

    @Test
    void update_notFound_throwsResourceNotFound() {
        when(memberRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> memberService.update(99L,
                new UpdateMemberRequest("Vali", "Valiyev", "new@example.com")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void delete_existingMember_deletesIt() {
        Member member = existingMember();
        when(memberRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(member));
        when(loanRepository.existsByMemberId(1L)).thenReturn(false);

        memberService.delete(1L);

        verify(memberRepository).delete(member);
        verify(memberRepository).flush();
    }

    @Test
    void delete_notFound_throwsAndDeletesNothing() {
        when(memberRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> memberService.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(memberRepository, never()).delete(any());
    }

    @Test
    void delete_withLoanHistory_throwsDeleteBlockedAndDeletesNothing() {
        Member member = existingMember();
        when(memberRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(member));
        when(loanRepository.existsByMemberId(1L)).thenReturn(true);

        assertThatThrownBy(() -> memberService.delete(1L))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(ex -> ((BusinessRuleException) ex).getCode())
                .isEqualTo(MemberErrorCode.DELETE_BLOCKED_BY_HISTORY);

        verify(memberRepository, never()).delete(any());
    }

    @Test
    void delete_foreignKeyViolation_isConvertedToDeleteBlocked() {
        Member member = existingMember();
        when(memberRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(member));
        when(loanRepository.existsByMemberId(1L)).thenReturn(false);
        doThrow(new DataIntegrityViolationException("fk_loans_member")).when(memberRepository).flush();

        assertThatThrownBy(() -> memberService.delete(1L))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(ex -> ((BusinessRuleException) ex).getCode())
                .isEqualTo(MemberErrorCode.DELETE_BLOCKED_BY_HISTORY);
    }

    private Member existingMember() {
        Member member = new Member("Ali", "Aliyev", "ali@example.com");
        ReflectionTestUtils.setField(member, "id", 1L);
        return member;
    }
}