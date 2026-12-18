package com.sample.reliefLink.request.service;

import com.sample.reliefLink.audit.service.AuditService;
import com.sample.reliefLink.auth.AppUser;
import com.sample.reliefLink.auth.AppUserRepository;
import com.sample.reliefLink.auth.Role;
import com.sample.reliefLink.exception.BadRequestException;
import com.sample.reliefLink.exception.ForbiddenOperationException;
import com.sample.reliefLink.exception.InsufficientQuantityException;
import com.sample.reliefLink.exception.InvalidStateTransitionException;
import com.sample.reliefLink.exception.ResourceNotFoundException;
import com.sample.reliefLink.offer.entity.ResourceOffer;
import com.sample.reliefLink.offer.enums.OfferStatus;
import com.sample.reliefLink.offer.enums.ResourceCategory;
import com.sample.reliefLink.offer.repository.ResourceOfferRepository;
import com.sample.reliefLink.partner.entity.PartnerOrganization;
import com.sample.reliefLink.partner.enums.VerificationStatus;
import com.sample.reliefLink.partner.repository.PartnerRepository;
import com.sample.reliefLink.request.dto.DonateResourceDTO;
import com.sample.reliefLink.request.dto.DonationDispatchDTO;
import com.sample.reliefLink.request.dto.ResourceDonationResponseDTO;
import com.sample.reliefLink.request.dto.ResourceRequestCreateDTO;
import com.sample.reliefLink.request.dto.ResourceRequestResponseDTO;
import com.sample.reliefLink.request.entity.ResourceDonation;
import com.sample.reliefLink.request.entity.ResourceRequest;
import com.sample.reliefLink.request.enums.DonationStatus;
import com.sample.reliefLink.request.enums.RequestStatus;
import com.sample.reliefLink.request.enums.RequestUrgency;
import com.sample.reliefLink.request.repository.ResourceDonationRepository;
import com.sample.reliefLink.request.repository.ResourceRequestRepository;
import com.sample.reliefLink.storage.FileStorageService;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ResourceRequestService {

    private static final String ENTITY_REQUEST = "RESOURCE_REQUEST";
    private static final String ENTITY_DONATION = "RESOURCE_DONATION";

    private final ResourceRequestRepository requestRepository;
    private final ResourceDonationRepository donationRepository;
    private final PartnerRepository partnerRepository;
    private final ResourceOfferRepository offerRepository;
    private final AppUserRepository appUserRepository;
    private final FileStorageService fileStorageService;
    private final AuditService auditService;

    public ResourceRequestService(
            ResourceRequestRepository requestRepository,
            ResourceDonationRepository donationRepository,
            PartnerRepository partnerRepository,
            ResourceOfferRepository offerRepository,
            AppUserRepository appUserRepository,
            FileStorageService fileStorageService,
            AuditService auditService) {
        this.requestRepository = requestRepository;
        this.donationRepository = donationRepository;
        this.partnerRepository = partnerRepository;
        this.offerRepository = offerRepository;
        this.appUserRepository = appUserRepository;
        this.fileStorageService = fileStorageService;
        this.auditService = auditService;
    }

    @Transactional
    public ResourceRequestResponseDTO createRequest(
            ResourceRequestCreateDTO dto,
            String coordinatorEmail) {
        String coordinatorName = appUserRepository.findByEmailIgnoreCase(coordinatorEmail)
                .map(AppUser::getName)
                .orElse(coordinatorEmail);

        ResourceRequest req = new ResourceRequest();
        req.setTitle(dto.getTitle().trim());
        req.setCategory(dto.getCategory());
        req.setPlace(dto.getPlace().trim());
        req.setDisasterType(trimToNull(dto.getDisasterType()));
        req.setUrgency(dto.getUrgency() != null ? dto.getUrgency() : RequestUrgency.HIGH);
        req.setDescription(trimToNull(dto.getDescription()));
        req.setRequiredQuantity(dto.getRequiredQuantity());
        req.setRemainingQuantity(dto.getRequiredQuantity());
        req.setUnit(dto.getUnit().trim());
        req.setNeededBy(dto.getNeededBy());
        req.setStatus(RequestStatus.OPEN);
        req.setCreatedByEmail(coordinatorEmail);
        req.setCreatedByName(coordinatorName);

        ResourceRequest saved = requestRepository.save(req);
        auditService.recordUserAction(
                null,
                coordinatorEmail,
                ENTITY_REQUEST,
                saved.getId(),
                "REQUEST_CREATED",
                "Raised disaster request for " + saved.getPlace() + ": "
                        + saved.getRequiredQuantity() + " " + saved.getUnit() + " of " + saved.getCategory());
        return toRequestDTO(saved);
    }

    @Transactional(readOnly = true)
    public List<ResourceRequestResponseDTO> getOpenRequests(ResourceCategory category, String place) {
        return requestRepository.findOpenRequests(category, trimToNull(place)).stream()
                .map(this::toRequestDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ResourceRequestResponseDTO> getAllRequests(
            RequestStatus status,
            ResourceCategory category,
            String place) {
        return requestRepository.findAllFiltered(status, category, trimToNull(place)).stream()
                .map(this::toRequestDTO)
                .toList();
    }

    @Transactional
    public ResourceRequestResponseDTO closeRequest(Long requestId, String coordinatorEmail) {
        ResourceRequest request = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource request not found"));
        request.setStatus(RequestStatus.CLOSED);
        ResourceRequest saved = requestRepository.save(request);
        auditService.recordUserAction(
                null,
                coordinatorEmail,
                ENTITY_REQUEST,
                saved.getId(),
                "REQUEST_CLOSED",
                "Closed resource request #" + saved.getId());
        return toRequestDTO(saved);
    }

    @Transactional
    public ResourceDonationResponseDTO donateToRequest(
            Long requestId,
            Long partnerId,
            DonateResourceDTO dto,
            String actorEmail) {
        PartnerOrganization partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner organization not found"));

        if (partner.getVerificationStatus() != VerificationStatus.VERIFIED) {
            throw new ForbiddenOperationException("Only verified organizations can donate resources");
        }

        ResourceRequest request = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource request not found"));

        if (request.getStatus() == RequestStatus.CLOSED || request.getStatus() == RequestStatus.FULFILLED) {
            throw new InvalidStateTransitionException("This resource request is already closed or fulfilled");
        }

        BigDecimal donateAmount = dto.getQuantity();
        if (donateAmount.compareTo(request.getRemainingQuantity()) > 0) {
            throw new InsufficientQuantityException(
                    "Donation quantity (" + donateAmount + ") exceeds remaining required quantity ("
                            + request.getRemainingQuantity() + " " + request.getUnit() + ")");
        }

        ResourceOffer linkedOffer = null;
        if (dto.getOfferId() != null) {
            linkedOffer = offerRepository.findForUpdate(dto.getOfferId(), partnerId)
                    .orElseThrow(() -> new ResourceNotFoundException("Selected resource offer not found"));

            if (linkedOffer.getStatus() == OfferStatus.CANCELLED
                    || linkedOffer.getStatus() == OfferStatus.EXPIRED
                    || !linkedOffer.getAvailableUntil().isAfter(LocalDateTime.now())) {
                throw new InvalidStateTransitionException("Selected resource offer is cancelled or expired");
            }
            if (linkedOffer.getCategory() != request.getCategory()) {
                throw new BadRequestException("Selected offer category (" + linkedOffer.getCategory()
                        + ") does not match request category (" + request.getCategory() + ")");
            }
            if (!linkedOffer.getUnit().equalsIgnoreCase(request.getUnit())) {
                throw new BadRequestException("Selected offer unit (" + linkedOffer.getUnit()
                        + ") must match request unit (" + request.getUnit() + ")");
            }
            if (linkedOffer.getAvailableQuantity().compareTo(donateAmount) < 0) {
                throw new InsufficientQuantityException(
                        "Selected offer only has " + linkedOffer.getAvailableQuantity()
                                + " " + linkedOffer.getUnit() + " available");
            }

            BigDecimal newOfferAvail = linkedOffer.getAvailableQuantity().subtract(donateAmount);
            BigDecimal committed = linkedOffer.getQuantity().subtract(newOfferAvail);
            linkedOffer.setAvailableQuantity(newOfferAvail);
            if (newOfferAvail.signum() == 0) {
                linkedOffer.setStatus(OfferStatus.FULLY_ALLOCATED);
            } else if (committed.signum() > 0) {
                linkedOffer.setStatus(OfferStatus.PARTIALLY_ALLOCATED);
            }
            offerRepository.save(linkedOffer);
        }

        BigDecimal newRemaining = request.getRemainingQuantity().subtract(donateAmount);
        request.setRemainingQuantity(newRemaining);
        request.setStatus(newRemaining.signum() == 0
                ? RequestStatus.FULFILLED
                : RequestStatus.PARTIALLY_FULFILLED);
        requestRepository.save(request);

        ResourceDonation donation = new ResourceDonation();
        donation.setRequest(request);
        donation.setPartner(partner);
        donation.setOffer(linkedOffer);
        donation.setDonatedQuantity(donateAmount);
        donation.setUnit(request.getUnit());
        donation.setNotes(trimToNull(dto.getNotes()));
        donation.setStatus(DonationStatus.PLEDGED);

        ResourceDonation savedDonation = donationRepository.save(donation);
        auditService.recordUserAction(
                null,
                actorEmail,
                ENTITY_DONATION,
                savedDonation.getId(),
                "RESOURCE_DONATED",
                "Partner '" + partner.getName() + "' donated " + donateAmount + " " + request.getUnit()
                        + " to request #" + request.getId() + " (" + request.getPlace() + "); remaining: " + newRemaining);

        return toDonationDTO(savedDonation);
    }

    @Transactional(readOnly = true)
    public List<ResourceDonationResponseDTO> getDonationsForPartner(Long partnerId) {
        return donationRepository.findByPartner_IdOrderByCreatedAtDesc(partnerId).stream()
                .map(this::toDonationDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ResourceDonationResponseDTO> getDonationsForRequest(Long requestId) {
        if (!requestRepository.existsById(requestId)) {
            throw new ResourceNotFoundException("Resource request not found");
        }
        return donationRepository.findByRequest_IdOrderByCreatedAtDesc(requestId).stream()
                .map(this::toDonationDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ResourceDonationResponseDTO> getAllDonations() {
        return donationRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toDonationDTO)
                .toList();
    }

    @Transactional
    public ResourceDonationResponseDTO assignVolunteerDispatch(
            Long donationId,
            DonationDispatchDTO dto,
            String coordinatorEmail) {
        ResourceDonation donation = donationRepository.findById(donationId)
                .orElseThrow(() -> new ResourceNotFoundException("Donation record not found"));

        if (donation.getStatus() == DonationStatus.DISTRIBUTED) {
            throw new InvalidStateTransitionException("Donation has already been distributed");
        }

        donation.setVolunteerName(dto.getVolunteerName().trim());
        donation.setStatus(DonationStatus.DISPATCHED);
        ResourceDonation saved = donationRepository.save(donation);

        auditService.recordUserAction(
                null,
                coordinatorEmail,
                ENTITY_DONATION,
                saved.getId(),
                "VOLUNTEER_DISPATCHED",
                "Assigned volunteer '" + saved.getVolunteerName() + "' for donation #" + saved.getId());

        return toDonationDTO(saved);
    }

    @Transactional
    public ResourceDonationResponseDTO uploadDistributionProof(
            Long donationId,
            MultipartFile proofImage,
            String proofNotes,
            String coordinatorEmail) {
        ResourceDonation donation = donationRepository.findById(donationId)
                .orElseThrow(() -> new ResourceNotFoundException("Donation record not found"));

        FileStorageService.StoredFile stored = fileStorageService.storeProofImage(proofImage);
        donation.setProofImageFileName(stored.originalFilename());
        donation.setProofImageContentType(stored.contentType());
        donation.setProofImagePath(stored.relativePath());
        donation.setProofNotes(trimToNull(proofNotes));
        donation.setProofUploadedBy(coordinatorEmail);
        donation.setProofUploadedAt(LocalDateTime.now());
        donation.setStatus(DonationStatus.DISTRIBUTED);

        ResourceDonation saved = donationRepository.save(donation);
        auditService.recordUserAction(
                null,
                coordinatorEmail,
                ENTITY_DONATION,
                saved.getId(),
                "DISTRIBUTION_PROOF_UPLOADED",
                "Uploaded proof of distribution for donation #" + saved.getId()
                        + " (" + saved.getRequest().getPlace() + ")");

        return toDonationDTO(saved);
    }

    @Transactional(readOnly = true)
    public ProofImageResource getProofImage(Long donationId, AppUser requester) {
        ResourceDonation donation = donationRepository.findById(donationId)
                .orElseThrow(() -> new ResourceNotFoundException("Donation record not found"));

        if (requester.getRole() == Role.PARTNER) {
            if (requester.getPartnerId() == null
                    || !requester.getPartnerId().equals(donation.getPartner().getId())) {
                throw new ForbiddenOperationException("You do not have permission to view this proof image");
            }
        } else if (requester.getRole() != Role.COORDINATOR && requester.getRole() != Role.REVIEWER) {
            throw new ForbiddenOperationException("Access denied");
        }

        if (donation.getProofImagePath() == null || donation.getProofImagePath().isBlank()) {
            throw new ResourceNotFoundException("No proof of distribution image uploaded yet");
        }

        Resource resource = fileStorageService.loadAsResource(donation.getProofImagePath());
        return new ProofImageResource(
                resource,
                donation.getProofImageFileName() != null ? donation.getProofImageFileName() : "proof.jpg",
                donation.getProofImageContentType() != null ? donation.getProofImageContentType() : "image/jpeg");
    }

    private ResourceRequestResponseDTO toRequestDTO(ResourceRequest r) {
        ResourceRequestResponseDTO dto = new ResourceRequestResponseDTO();
        dto.setId(r.getId());
        dto.setTitle(r.getTitle());
        dto.setCategory(r.getCategory());
        dto.setPlace(r.getPlace());
        dto.setDisasterType(r.getDisasterType());
        dto.setUrgency(r.getUrgency());
        dto.setDescription(r.getDescription());
        dto.setRequiredQuantity(r.getRequiredQuantity());
        dto.setRemainingQuantity(r.getRemainingQuantity());
        dto.setFulfilledQuantity(r.getRequiredQuantity().subtract(r.getRemainingQuantity()));
        dto.setUnit(r.getUnit());
        dto.setNeededBy(r.getNeededBy());
        dto.setStatus(r.getStatus());
        dto.setCreatedByEmail(r.getCreatedByEmail());
        dto.setCreatedByName(r.getCreatedByName());
        dto.setCreatedAt(r.getCreatedAt());
        dto.setUpdatedAt(r.getUpdatedAt());
        return dto;
    }

    private ResourceDonationResponseDTO toDonationDTO(ResourceDonation d) {
        ResourceDonationResponseDTO dto = new ResourceDonationResponseDTO();
        dto.setId(d.getId());
        dto.setRequestId(d.getRequest().getId());
        dto.setRequestTitle(d.getRequest().getTitle());
        dto.setRequestPlace(d.getRequest().getPlace());
        dto.setDisasterType(d.getRequest().getDisasterType());
        dto.setCategory(d.getRequest().getCategory());
        dto.setPartnerId(d.getPartner().getId());
        dto.setPartnerName(d.getPartner().getName());
        dto.setOfferId(d.getOffer() != null ? d.getOffer().getId() : null);
        dto.setDonatedQuantity(d.getDonatedQuantity());
        dto.setUnit(d.getUnit());
        dto.setNotes(d.getNotes());
        dto.setVolunteerName(d.getVolunteerName());
        dto.setStatus(d.getStatus());
        dto.setHasProofImage(d.getProofImagePath() != null && !d.getProofImagePath().isBlank());
        dto.setProofImageFileName(d.getProofImageFileName());
        dto.setProofNotes(d.getProofNotes());
        dto.setProofUploadedBy(d.getProofUploadedBy());
        dto.setProofUploadedAt(d.getProofUploadedAt());
        dto.setCreatedAt(d.getCreatedAt());
        return dto;
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public record ProofImageResource(Resource resource, String fileName, String contentType) {
    }
}
