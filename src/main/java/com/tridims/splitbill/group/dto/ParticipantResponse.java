package com.tridims.splitbill.group.dto;

import java.util.UUID;

public record ParticipantResponse(
        UUID id,
        String name
) {
}
