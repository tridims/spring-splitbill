package com.tridims.splitbill.group.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateGroupRequest(
        @Schema(description = "Group name", example = "Weekend Trip")
        @NotBlank String name,
        @Schema(description = "Participant display names; at least two are required")
        @NotNull @Size(min = 2) List<@NotBlank String> participants
) {
}
