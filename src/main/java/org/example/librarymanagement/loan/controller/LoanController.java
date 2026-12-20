package org.example.librarymanagement.loan.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.auth.security.AccessPolicy;
import org.example.librarymanagement.loan.dto.CreateLoanRequest;
import org.example.librarymanagement.loan.dto.LoanResponse;
import org.example.librarymanagement.loan.enums.LoanStatus;
import org.example.librarymanagement.loan.service.LoanService;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/loans")
@RequiredArgsConstructor
@Tag(name = "Loans", description = "Kitabın götürülməsi və qaytarılması")
public class LoanController {

    private final LoanService loanService;
    private final AccessPolicy accessPolicy;

    @PostMapping
    @PreAuthorize("@access.canActAsMember(authentication, #request.memberId())")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Kitab götür",
            description = "Üzv eyni anda maksimum 3 aktiv icarəyə malik ola bilər, eyni kitabdan 1 nüsxə götürə bilər. "
                    + "Götürülən zaman availableCopies 1 azalır.")
    @ApiResponse(responseCode = "201", description = "İcarə yaradıldı")
    @ApiResponse(responseCode = "400", description = "Validasiya xətası")
    @ApiResponse(responseCode = "404", description = "Üzv və ya kitab tapılmadı")
    @ApiResponse(responseCode = "409",
            description = "LOAN_LIMIT_REACHED, ALREADY_BORROWED və ya NO_COPIES_AVAILABLE")
    public LoanResponse borrow(@Valid @RequestBody CreateLoanRequest request) {
        return loanService.borrow(request);
    }

    @PostMapping("/{id}/return")
    @PreAuthorize("@access.canAccessLoan(authentication, #id)")
    @Operation(summary = "Kitabı qaytar",
            description = "Yalnız ACTIVE icarə qaytarıla bilər. availableCopies 1 artır.")
    @ApiResponse(responseCode = "200", description = "Qaytarıldı")
    @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND")
    @ApiResponse(responseCode = "409", description = "LOAN_ALREADY_RETURNED")
    public LoanResponse returnLoan(@PathVariable Long id) {
        return loanService.returnLoan(id);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@access.canAccessLoan(authentication, #id)")
    @Operation(summary = "İcarəni ID ilə tap")
    @ApiResponse(responseCode = "200", description = "Tapıldı")
    @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND")
    public LoanResponse getById(@PathVariable Long id) {
        return loanService.getById(id);
    }

    @GetMapping
    @Operation(summary = "İcarələrin siyahısı (səhifələnmiş)",
            description = "İstəyə görə memberId və status (ACTIVE, RETURNED) ilə filtr olunur. "
                    + "USER yalnız öz icarələrini görür.")
    @ApiResponse(responseCode = "200", description = "Siyahı")
    @ApiResponse(responseCode = "400", description = "Yanlış status dəyəri")
    public Page<LoanResponse> getAll(@RequestParam(required = false) Long memberId,
                                     @RequestParam(required = false) LoanStatus status,
                                     @ParameterObject Pageable pageable,
                                     @Parameter(hidden = true) Authentication authentication) {
        return loanService.getAll(accessPolicy.effectiveMemberId(authentication, memberId), status, pageable);
    }
}