package com.tridims.splitbill.group.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record GroupResponse(
        UUID id,
        String name,
        List<ParticipantResponse> participants,
        Instant createdAt
) {
}
