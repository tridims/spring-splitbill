package com.tridims.splitbill.group.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateGroupRequest(
        @NotBlank String name,
        @NotNull @Size(min = 2) List<@NotBlank String> participants
) {
}
