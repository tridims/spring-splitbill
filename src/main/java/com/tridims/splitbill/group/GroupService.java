package com.tridims.splitbill.group;

import com.tridims.splitbill.common.exception.ConflictException;
import com.tridims.splitbill.common.exception.InvalidRequestException;
import com.tridims.splitbill.common.exception.ResourceNotFoundException;
import com.tridims.splitbill.group.dto.CreateGroupRequest;
import com.tridims.splitbill.group.dto.GroupResponse;
import com.tridims.splitbill.group.dto.ParticipantResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class GroupService {

    private final GroupRepository groupRepository;

    public GroupService(GroupRepository groupRepository) {
        this.groupRepository = groupRepository;
    }

    @Transactional
    public GroupResponse createGroup(CreateGroupRequest request) {
        if (request == null) {
            throw new InvalidRequestException("request must not be null");
        }
        if (request.name() == null || request.name().isBlank()) {
            throw new InvalidRequestException("group name must not be blank");
        }
        if (request.participants() == null || request.participants().size() < 2) {
            throw new InvalidRequestException("at least 2 participants are required");
        }

        BillGroup group = new BillGroup(request.name().trim());
        Set<String> seenNormalizedNames = new HashSet<>();

        for (String rawName : request.participants()) {
            if (rawName == null || rawName.isBlank()) {
                throw new InvalidRequestException("participant name must not be blank");
            }
            String trimmedName = rawName.trim();
            String normalizedName = Participant.normalizeName(trimmedName);
            if (!seenNormalizedNames.add(normalizedName)) {
                throw new ConflictException("duplicate participant name: " + trimmedName);
            }
            group.addParticipant(new Participant(trimmedName));
        }

        BillGroup saved = groupRepository.save(group);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public GroupResponse getGroup(UUID groupId) {
        BillGroup group = groupRepository.findWithParticipantsById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("group not found: " + groupId));
        return toResponse(group);
    }

    private GroupResponse toResponse(BillGroup group) {
        List<ParticipantResponse> participants = group.getParticipants().stream()
                .sorted(Comparator.comparing(Participant::getName))
                .map(p -> new ParticipantResponse(p.getId(), p.getName()))
                .toList();
        return new GroupResponse(group.getId(), group.getName(), participants, group.getCreatedAt());
    }
}
