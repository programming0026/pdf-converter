package com.juniverse.pdf.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;

/**
 * Bean with an invalid field, used to produce real constraint violations in the tests.
 *
 * @author Java Universe
 */
@Getter
public class ValidationSampleDTO {

    /** A name that must not be blank; it starts blank, so validating the bean fails.
	 *  Gets the name.
	 *
	 * @return the (blank) name
	 */
    @NotBlank(message = "no puede estar vacío")
    private final String name = "";

}
