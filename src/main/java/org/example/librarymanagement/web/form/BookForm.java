package org.example.librarymanagement.web.form;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.example.librarymanagement.book.dto.BookResponse;

@Getter
@Setter
@NoArgsConstructor
public class BookForm {

    @NotBlank(message = "{book.isbn.required}")
    @Size(max = 32, message = "{book.isbn.size}")
    private String isbn;

    @NotBlank(message = "{book.title.required}")
    @Size(max = 255, message = "{book.title.size}")
    private String title;

    @NotBlank(message = "{book.author.required}")
    @Size(max = 255, message = "{book.author.size}")
    private String author;

    @NotNull(message = "{book.totalCopies.required}")
    @Min(value = 0, message = "{book.totalCopies.min}")
    private Integer totalCopies;

    public static BookForm from(BookResponse book) {
        BookForm form = new BookForm();
        form.setIsbn(book.isbn());
        form.setTitle(book.title());
        form.setAuthor(book.author());
        form.setTotalCopies(book.totalCopies());
        return form;
    }
}
