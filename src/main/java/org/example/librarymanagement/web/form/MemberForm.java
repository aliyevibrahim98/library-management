package org.example.librarymanagement.web.form;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.example.librarymanagement.member.dto.MemberResponse;

@Getter
@Setter
@NoArgsConstructor
public class MemberForm {

    @NotBlank(message = "{member.firstName.required}")
    @Size(max = 100, message = "{member.firstName.size}")
    private String firstName;

    @NotBlank(message = "{member.lastName.required}")
    @Size(max = 100, message = "{member.lastName.size}")
    private String lastName;

    @NotBlank(message = "{member.email.required}")
    @Email(message = "{member.email.invalid}")
    @Size(max = 255, message = "{member.email.size}")
    private String email;

    public static MemberForm from(MemberResponse member) {
        MemberForm form = new MemberForm();
        form.setFirstName(member.firstName());
        form.setLastName(member.lastName());
        form.setEmail(member.email());
        return form;
    }
}
