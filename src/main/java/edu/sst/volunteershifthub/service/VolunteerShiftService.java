package edu.sst.volunteershifthub.service;

import edu.sst.volunteershifthub.dto.VolunteerShiftCreateRequest;
import edu.sst.volunteershifthub.dto.VolunteerShiftPatchRequest;
import edu.sst.volunteershifthub.dto.VolunteerShiftReplaceRequest;
import edu.sst.volunteershifthub.dto.VolunteerShiftResponse;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.entity.VolunteerShift;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import edu.sst.volunteershifthub.repository.VolunteerShiftRepository;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class VolunteerShiftService {

    private final VolunteerShiftRepository repository;
    private final OrganizerProfileRepository profileRepository;

    public VolunteerShiftService(VolunteerShiftRepository repository, OrganizerProfileRepository profileRepository) {
        this.repository = repository;
        this.profileRepository = profileRepository;
    }

    @Transactional
    public VolunteerShiftResponse create(VolunteerShiftCreateRequest request) {
        return apply(new VolunteerShift(),
                request.title(), request.description(), request.causeTags(), request.ownerId());
    }

    public List<VolunteerShiftResponse> findAll() {
        return repository.findAll().stream().map(this::toResponse).toList();
    }

    public VolunteerShiftResponse findById(Long id) {
        return toResponse(getShift(id));
    }

    @Transactional
    public VolunteerShiftResponse replace(Long id, VolunteerShiftReplaceRequest request) {
        return apply(getShift(id),
                request.title(), request.description(), request.causeTags(), request.ownerId());
    }

    @Transactional
    public VolunteerShiftResponse patch(Long id, VolunteerShiftPatchRequest request) {
        return apply(getShift(id),
                request.title(), request.description(), request.causeTags(), request.ownerId());
    }

    public List<VolunteerShiftResponse> searchByTag(String tag) {
        return repository.findDistinctByTag(tag.strip()).stream().map(this::toResponse).toList();
    }

    public List<VolunteerShiftResponse> findByOwnerId(Long ownerId) {
        getOwner(ownerId);
        return repository.findByOwner_Id(ownerId).stream().map(this::toResponse).toList();
    }

    private VolunteerShift getShift(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Listing " + id + " not found"));
    }

    private OrganizerProfile getOwner(Long ownerId) {
        return profileRepository.findById(ownerId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Owner profile " + ownerId + " not found"));
    }

    /** Sets every non-null value. Create and replace requests are validated to have no nulls. */
    private VolunteerShiftResponse apply(VolunteerShift shift, String title, String description,
                                         Set<String> causeTags, Long ownerId) {
        if (ownerId != null) {
            shift.setOwner(getOwner(ownerId));
        }
        if (title != null) {
            shift.setTitle(title.strip());
        }
        if (description != null) {
            shift.setDescription(description.strip());
        }
        if (causeTags != null) {
            shift.setCauseTags(causeTags.stream().map(String::strip).collect(Collectors.toSet()));
        }
        return toResponse(repository.save(shift));
    }

    private VolunteerShiftResponse toResponse(VolunteerShift shift) {
        return new VolunteerShiftResponse(shift.getId(), shift.getTitle(), shift.getDescription(),
                shift.getCauseTags().stream().sorted().toList(), shift.getOwner().getId());
    }
}
