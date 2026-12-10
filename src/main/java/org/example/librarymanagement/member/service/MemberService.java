package org.example.librarymanagement.member.service;

import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.common.exception.BusinessRuleException;
import org.example.librarymanagement.common.exception.DuplicateResourceException;
import org.example.librarymanagement.common.exception.ResourceNotFoundException;
import org.example.librarymanagement.common.exception.ResourceType;
import org.example.librarymanagement.loan.repository.LoanRepository;
import org.example.librarymanagement.member.dto.CreateMemberRequest;
import org.example.librarymanagement.member.dto.MemberResponse;
import org.example.librarymanagement.member.dto.UpdateMemberRequest;
import org.example.librarymanagement.member.entity.Member;
import org.example.librarymanagement.member.enums.MemberErrorCode;
import org.example.librarymanagement.member.mapper.MemberMapper;
import org.example.librarymanagement.member.repository.MemberRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;
    private final LoanRepository loanRepository;
    private final MemberMapper memberMapper;

    @Transactional
    public MemberResponse create(CreateMemberRequest request) {
        if (memberRepository.existsByEmailIgnoreCase(request.email())) {
            throw new DuplicateResourceException(MemberErrorCode.DUPLICATE_EMAIL, request.email());
        }
        Member member = memberMapper.toEntity(request);
        return memberMapper.toResponse(saveAndFlushUnique(member, request.email()));
    }

    @Transactional(readOnly = true)
    public MemberResponse getById(Long id) {
        return memberMapper.toResponse(memberRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ResourceType.MEMBER, id)));
    }

    @Transactional(readOnly = true)
    public Page<MemberResponse> getAll(Pageable pageable) {
        return memberRepository.findAll(pageable).map(memberMapper::toResponse);
    }

    @Transactional
    public MemberResponse update(Long id, UpdateMemberRequest request) {
        Member member = memberRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(ResourceType.MEMBER, id));

        if (memberRepository.existsByEmailIgnoreCaseAndIdNot(request.email(), id)) {
            throw new DuplicateResourceException(MemberErrorCode.DUPLICATE_EMAIL, request.email());
        }

        member.setFirstName(request.firstName());
        member.setLastName(request.lastName());
        member.setEmail(request.email());

        return memberMapper.toResponse(saveAndFlushUnique(member, request.email()));
    }

    @Transactional
    public void delete(Long id) {
        Member member = memberRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(ResourceType.MEMBER, id));

        if (loanRepository.existsByMemberId(id)) {
            throw new BusinessRuleException(MemberErrorCode.DELETE_BLOCKED_BY_HISTORY);
        }
        try {
            memberRepository.delete(member);
            memberRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessRuleException(MemberErrorCode.DELETE_BLOCKED_BY_HISTORY);
        }
    }

    private Member saveAndFlushUnique(Member member, String email) {
        try {
            return memberRepository.saveAndFlush(member);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException(MemberErrorCode.DUPLICATE_EMAIL, email);
        }
    }
}