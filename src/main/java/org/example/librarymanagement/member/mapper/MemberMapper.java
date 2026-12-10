package org.example.librarymanagement.member.mapper;

import org.example.librarymanagement.member.dto.CreateMemberRequest;
import org.example.librarymanagement.member.dto.MemberResponse;
import org.example.librarymanagement.member.entity.Member;
import org.springframework.stereotype.Component;

@Component
public class MemberMapper {

    public Member toEntity(CreateMemberRequest request) {
        return new Member(request.firstName(), request.lastName(), request.email());
    }

    public MemberResponse toResponse(Member member) {
        return new MemberResponse(
                member.getId(),
                member.getFirstName(),
                member.getLastName(),
                member.getEmail());
    }
}