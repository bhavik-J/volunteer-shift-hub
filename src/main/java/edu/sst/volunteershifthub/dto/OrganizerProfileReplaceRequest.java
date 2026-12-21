package edu.sst.volunteershifthub.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.Set;

public record OrganizerProfileReplaceRequest(
        @NotBlank @Size(max = 150) String organizationName,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 2000) String mission,
        @NotEmpty Set<@NotBlank @Size(max = 50) String> causes) {
}
