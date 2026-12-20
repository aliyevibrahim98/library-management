package org.example.librarymanagement.member.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.member.dto.CreateMemberRequest;
import org.example.librarymanagement.member.dto.MemberResponse;
import org.example.librarymanagement.member.dto.UpdateMemberRequest;
import org.example.librarymanagement.member.service.MemberService;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/api/v1/members")
@RequiredArgsConstructor
@Tag(name = "Members", description = "Üzvlərin idarə olunması")
public class MemberController {

    private final MemberService memberService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Yeni üzv yarat",
            description = "E-poçt böyük/kiçik hərfə həssas olmayaraq unikal olmalıdır.")
    @ApiResponse(responseCode = "201", description = "Üzv yaradıldı")
    @ApiResponse(responseCode = "400", description = "Validasiya xətası")
    @ApiResponse(responseCode = "409", description = "DUPLICATE_EMAIL")
    public MemberResponse create(@Valid @RequestBody CreateMemberRequest request) {
        return memberService.create(request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Üzvü ID ilə tap")
    @ApiResponse(responseCode = "200", description = "Tapıldı")
    @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND")
    public MemberResponse getById(@PathVariable Long id) {
        return memberService.getById(id);
    }

    @GetMapping
    @Operation(summary = "Üzvlərin siyahısı (səhifələnmiş)",
            description = "page, size (max 100), sort parametrləri dəstəklənir.")
    @ApiResponse(responseCode = "200", description = "Siyahı")
    public Page<MemberResponse> getAll(@ParameterObject Pageable pageable) {
        return memberService.getAll(pageable);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Üzvü yenilə")
    @ApiResponse(responseCode = "200", description = "Yeniləndi")
    @ApiResponse(responseCode = "400", description = "Validasiya xətası")
    @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND")
    @ApiResponse(responseCode = "409", description = "DUPLICATE_EMAIL")
    public MemberResponse update(@PathVariable Long id, @Valid @RequestBody UpdateMemberRequest request) {
        return memberService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Üzvü sil", description = "İcarə tarixçəsi olan üzv silinmir.")
    @ApiResponse(responseCode = "204", description = "Silindi")
    @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND")
    @ApiResponse(responseCode = "409", description = "DELETE_BLOCKED_BY_HISTORY")
    public void delete(@PathVariable Long id) {
        memberService.delete(id);
    }
}