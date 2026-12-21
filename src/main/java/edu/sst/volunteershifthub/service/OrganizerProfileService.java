package edu.sst.volunteershifthub.service;

import edu.sst.volunteershifthub.dto.OrganizerProfileCreateRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfilePatchRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfileReplaceRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfileResponse;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class OrganizerProfileService {

    private final OrganizerProfileRepository repository;

    public OrganizerProfileService(OrganizerProfileRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public OrganizerProfileResponse create(OrganizerProfileCreateRequest request) {
        return apply(new OrganizerProfile(),
                request.organizationName(), request.email(), request.mission(), request.causes());
    }

    public List<OrganizerProfileResponse> findAll() {
        return repository.findAll().stream().map(this::toResponse).toList();
    }

    public OrganizerProfileResponse findById(Long id) {
        return toResponse(getProfile(id));
    }

    @Transactional
    public OrganizerProfileResponse replace(Long id, OrganizerProfileReplaceRequest request) {
        return apply(getProfile(id),
                request.organizationName(), request.email(), request.mission(), request.causes());
    }

    @Transactional
    public OrganizerProfileResponse patch(Long id, OrganizerProfilePatchRequest request) {
        return apply(getProfile(id),
                request.organizationName(), request.email(), request.mission(), request.causes());
    }

    public List<OrganizerProfileResponse> searchByTag(String tag) {
        return repository.findDistinctByTag(tag.strip()).stream().map(this::toResponse).toList();
    }

    private OrganizerProfile getProfile(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile " + id + " not found"));
    }

    /** Sets every non-null value. Create and replace requests are validated to have no nulls. */
    private OrganizerProfileResponse apply(OrganizerProfile profile, String organizationName, String email,
                                           String mission, Set<String> causes) {
        if (email != null) {
            // Lowercase so the database unique constraint also ignores case.
            String normalized = email.strip().toLowerCase(Locale.ROOT);
            repository.findByEmailIgnoreCase(normalized)
                    .filter(other -> !other.getId().equals(profile.getId()))
                    .ifPresent(other -> {
                        throw emailConflict();
                    });
            profile.setEmail(normalized);
        }
        if (organizationName != null) {
            profile.setOrganizationName(organizationName.strip());
        }
        if (mission != null) {
            profile.setMission(mission.strip());
        }
        if (causes != null) {
            profile.setCauses(causes.stream().map(String::strip).collect(Collectors.toSet()));
        }
        try {
            return toResponse(repository.saveAndFlush(profile));
        } catch (DataIntegrityViolationException e) {
            // Two simultaneous requests can both pass the check above; the unique constraint stops the second.
            throw emailConflict();
        }
    }

    private static ResponseStatusException emailConflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Contact email is already in use");
    }

    private OrganizerProfileResponse toResponse(OrganizerProfile profile) {
        return new OrganizerProfileResponse(profile.getId(), profile.getOrganizationName(), profile.getEmail(),
                profile.getMission(), profile.getCauses().stream().sorted().toList());
    }
}
