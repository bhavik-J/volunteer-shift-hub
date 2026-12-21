package edu.sst.volunteershifthub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Set;

/** A null field, whether omitted or sent as null, means "leave unchanged". The patterns reject blank text. */
public record VolunteerShiftPatchRequest(
        @Pattern(regexp = "(?s).*\\S.*", message = "must not be blank") @Size(max = 150) String title,
        @Pattern(regexp = "(?s).*\\S.*", message = "must not be blank") @Size(max = 2000) String description,
        @Size(min = 1) Set<@NotBlank @Size(max = 50) String> causeTags,
        Long ownerId) {
}
