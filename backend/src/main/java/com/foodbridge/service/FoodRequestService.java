package com.foodbridge.service;

import com.foodbridge.enums.*;

import com.foodbridge.dto.RequestDtos.*;
import com.foodbridge.entity.*;
import com.foodbridge.exception.ApiException;
import com.foodbridge.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class FoodRequestService {

    private final DonationRequestRepository requestRepository;
    private final FoodDonationRepository donationRepository;
    private final NgoRepository ngoRepository;
    private final DonorRepository donorRepository;
    private final VolunteerAssignmentRepository assignmentRepository;
    private final DeliveryRepository deliveryRepository;
    private final NotificationService notificationService;
    private final FoodScienceDatasetService datasetService;
    private final SecureRandom random = new SecureRandom();

    public FoodRequestService(
            DonationRequestRepository requestRepository,
            FoodDonationRepository donationRepository,
            NgoRepository ngoRepository,
            DonorRepository donorRepository,
            VolunteerAssignmentRepository assignmentRepository,
            DeliveryRepository deliveryRepository,
            NotificationService notificationService,
            FoodScienceDatasetService datasetService
    ) {
        this.requestRepository = requestRepository;
        this.donationRepository = donationRepository;
        this.ngoRepository = ngoRepository;
        this.donorRepository = donorRepository;
        this.assignmentRepository = assignmentRepository;
        this.deliveryRepository = deliveryRepository;
        this.notificationService = notificationService;
        this.datasetService = datasetService;
    }

    public DonationRequest getEntityById(Long id) {
        return requestRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Donation request not found"));
    }

    /**
     * Uses PESSIMISTIC_WRITE lock inside a database transaction on FoodDonation
     * so concurrent NGO requests can NEVER overbook remainingServings.
     */
    @Transactional
    public FoodRequestResponse createRequest(User actor, CreateFoodRequest dto) {
        if (actor.getRole() != Role.NGO && actor.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only NGOs / recipient organizations can request surplus food");
        }

        NGO ngo = ngoRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "NGO profile required to claim donations"));

        // Row-level pessimistic write lock prevents concurrent overbooking
        FoodDonation donation = donationRepository.findByIdForUpdate(dto.listingId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Food donation not found"));

        if (donation.getStatus() != ListingStatus.AVAILABLE && donation.getStatus() != ListingStatus.PARTIALLY_CLAIMED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This food donation is no longer available");
        }
        if (donation.getExpiresAt().isBefore(LocalDateTime.now())) {
            donation.setStatus(ListingStatus.EXPIRED);
            donationRepository.save(donation);
            throw new ApiException(HttpStatus.BAD_REQUEST, "This food donation has passed its safe consumption deadline");
        }
        if (dto.requestedServings() > donation.getRemainingServings()) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Requested quantity exceeds available quantity. Only " + donation.getRemainingServings() + " servings remain.");
        }

        int updatedRemaining = donation.getRemainingServings() - dto.requestedServings();
        donation.setRemainingServings(updatedRemaining);
        donation.setStatus(updatedRemaining == 0 ? ListingStatus.CLAIMED : ListingStatus.PARTIALLY_CLAIMED);
        donationRepository.save(donation);

        DonationRequest req = new DonationRequest();
        req.setDonation(donation);
        req.setNgo(ngo);
        req.setRequestedServings(dto.requestedServings());
        req.setNeedsVolunteer(dto.needsVolunteer());
        req.setDropoffAddress(dto.dropoffAddress().trim());
        req.setDropoffCity(dto.dropoffCity() != null && !dto.dropoffCity().isBlank()
                ? dto.dropoffCity().trim() : donation.getCity());
        req.setNotes(dto.notes());
        req.setStatus(RequestStatus.PENDING);
        req.setHandoverCode(String.format("%04d", 1000 + random.nextInt(9000)));

        DonationRequest saved = requestRepository.save(req);

        notificationService.notifyUser(
                donation.getDonor().getUser(),
                "New NGO Food Request",
                ngo.getOrganizationName() + " requested " + dto.requestedServings() + " servings of \"" + donation.getTitle() + "\".",
                "ACTION"
        );
        notificationService.logActivity(actor, "FOOD_REQUESTED",
                ngo.getOrganizationName() + " requested " + dto.requestedServings() + " servings of \"" + donation.getTitle() + "\"");

        return FoodRequestResponse.from(saved);
    }

    @Transactional
    public FoodRequestResponse approveRequest(Long requestId, User actor) {
        DonationRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Donation request not found"));

        if (!req.getDonation().getDonor().getUser().getId().equals(actor.getId()) && actor.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the food donor or admin can accept this request");
        }
        if (req.getStatus() != RequestStatus.PENDING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only pending requests can be accepted");
        }

        req.setStatus(RequestStatus.APPROVED);
        DonationRequest saved = requestRepository.save(req);

        if (req.isNeedsVolunteer() && assignmentRepository.findByRequestId(req.getId()).isEmpty()) {
            VolunteerAssignment va = new VolunteerAssignment();
            va.setRequest(saved);
            va.setStatus(AssignmentStatus.OPEN);
            va = assignmentRepository.save(va);

            Delivery delivery = new Delivery();
            delivery.setAssignment(va);
            delivery.setStatus(DeliveryStatus.OPEN);
            delivery.setPickupAddress(req.getDonation().getPickupAddress());
            delivery.setDropoffAddress(req.getDropoffAddress());
            delivery.setCity(req.getDonation().getCity());
            FoodScienceDatasetService.GeoPoint pickupPt = datasetService.resolveCoordinates(
                    req.getDonation().getLatitude(), req.getDonation().getLongitude(),
                    req.getDonation().getPickupAddress(), req.getDonation().getCity());
            FoodScienceDatasetService.GeoPoint dropoffPt = datasetService.resolveCoordinates(
                    null, null, req.getDropoffAddress(), req.getDropoffCity());
            delivery.setEstimatedDistanceKm(datasetService.haversineKm(pickupPt, dropoffPt));
            delivery.setQrVerificationToken("FB-REQ-" + saved.getId() + "-" + saved.getHandoverCode());
            deliveryRepository.save(delivery);
        }

        notificationService.notifyUser(
                req.getNgo().getUser(),
                "Food Request Accepted!",
                "Your request for \"" + req.getDonation().getTitle() + "\" was accepted. Handover PIN: "
                        + req.getHandoverCode() + (req.isNeedsVolunteer() ? ". A volunteer assignment is now live." : ". Ready for self-pickup."),
                "SUCCESS"
        );
        notificationService.logActivity(actor, "REQUEST_ACCEPTED",
                "Accepted request #" + req.getId() + " for \"" + req.getDonation().getTitle() + "\"");

        return FoodRequestResponse.from(saved);
    }

    @Transactional
    public FoodRequestResponse rejectRequest(Long requestId, User actor) {
        DonationRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Donation request not found"));

        if (!req.getDonation().getDonor().getUser().getId().equals(actor.getId()) && actor.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the food donor or admin can reject this request");
        }
        if (req.getStatus() != RequestStatus.PENDING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only pending requests can be rejected");
        }

        req.setStatus(RequestStatus.REJECTED);
        DonationRequest saved = requestRepository.save(req);
        restoreServingsLocked(req.getDonation().getId(), req.getRequestedServings());

        notificationService.notifyUser(
                req.getNgo().getUser(),
                "Food Request Declined",
                "The donor could not fulfill your request for \"" + req.getDonation().getTitle() + "\".",
                "WARNING"
        );
        notificationService.logActivity(actor, "REQUEST_REJECTED",
                "Rejected request #" + req.getId() + " for \"" + req.getDonation().getTitle() + "\"");

        return FoodRequestResponse.from(saved);
    }

    @Transactional
    public FoodRequestResponse cancelRequest(Long requestId, User actor) {
        DonationRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Donation request not found"));

        if (!req.getNgo().getUser().getId().equals(actor.getId()) && actor.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the requesting NGO can cancel this request");
        }
        if (req.getStatus() == RequestStatus.DELIVERED || req.getStatus() == RequestStatus.COMPLETED || req.getStatus() == RequestStatus.PICKED_UP) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot cancel a request already picked up or delivered");
        }

        req.setStatus(RequestStatus.CANCELLED);
        DonationRequest saved = requestRepository.save(req);
        restoreServingsLocked(req.getDonation().getId(), req.getRequestedServings());

        assignmentRepository.findByRequestId(req.getId()).ifPresent(va -> {
            va.setStatus(AssignmentStatus.CANCELLED);
            assignmentRepository.save(va);
            deliveryRepository.findByAssignmentId(va.getId()).ifPresent(del -> {
                del.setStatus(DeliveryStatus.CANCELLED);
                deliveryRepository.save(del);
            });
        });

        notificationService.logActivity(actor, "REQUEST_CANCELLED",
                "Cancelled request #" + req.getId() + " for \"" + req.getDonation().getTitle() + "\"");
        return FoodRequestResponse.from(saved);
    }

    @Transactional
    public FoodRequestResponse confirmReceipt(Long requestId, User actor) {
        DonationRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Donation request not found"));

        boolean isNgoOwner = req.getNgo().getUser().getId().equals(actor.getId());
        boolean isDonorOwner = req.getDonation().getDonor().getUser().getId().equals(actor.getId());
        if (!isNgoOwner && !isDonorOwner && actor.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Not authorized to confirm receipt");
        }

        req.setStatus(req.getStatus() == RequestStatus.DELIVERED ? RequestStatus.COMPLETED : RequestStatus.DELIVERED);
        DonationRequest saved = requestRepository.save(req);

        deliveryRepository.findByAssignmentRequestId(req.getId()).ifPresent(del -> {
            del.setStatus(DeliveryStatus.DELIVERED);
            if (del.getDeliveredAt() == null) del.setDeliveredAt(LocalDateTime.now());
            del.setConfirmedAt(LocalDateTime.now());
            deliveryRepository.save(del);
            VolunteerAssignment va = del.getAssignment();
            va.setStatus(AssignmentStatus.COMPLETED);
            assignmentRepository.save(va);
        });

        checkAndCompleteDonation(req.getDonation());

        notificationService.notifyUser(
                req.getDonation().getDonor().getUser(),
                "Donation Delivered & Confirmed!",
                req.getRequestedServings() + " servings of \"" + req.getDonation().getTitle() + "\" reached "
                        + req.getNgo().getOrganizationName() + ".",
                "SUCCESS"
        );
        notificationService.logActivity(actor, "DELIVERY_CONFIRMED",
                "Confirmed receipt of " + req.getRequestedServings() + " servings of \"" + req.getDonation().getTitle() + "\"");

        return FoodRequestResponse.from(saved);
    }

    @Transactional
    public FoodRequestResponse submitFeedback(Long requestId, User actor, FeedbackRequest dto) {
        DonationRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Donation request not found"));
        if (!req.getNgo().getUser().getId().equals(actor.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the receiving NGO can rate this donation");
        }
        req.setRating(dto.rating());
        req.setFeedbackComment(dto.feedback());
        return FoodRequestResponse.from(requestRepository.save(req));
    }

    public List<FoodRequestResponse> getNgoRequests(User user) {
        NGO ngo = ngoRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NGO profile not found"));
        return requestRepository.findByNgoIdOrderByCreatedAtDesc(ngo.getId()).stream()
                .map(FoodRequestResponse::from)
                .toList();
    }

    public List<FoodRequestResponse> getDonorIncomingRequests(User user) {
        Donor donor = donorRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Donor profile not found"));
        return requestRepository.findByDonationDonorIdOrderByCreatedAtDesc(donor.getId()).stream()
                .map(FoodRequestResponse::from)
                .toList();
    }

    public List<FoodRequestResponse> getAllRequests() {
        return requestRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(FoodRequestResponse::from)
                .toList();
    }

    public List<FoodRequestResponse> getRequestsForDonation(Long donationId) {
        return requestRepository.findByDonationIdOrderByCreatedAtDesc(donationId).stream()
                .map(FoodRequestResponse::from)
                .toList();
    }

    private void restoreServingsLocked(Long donationId, int count) {
        FoodDonation donation = donationRepository.findByIdForUpdate(donationId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Food donation not found"));
        int restored = Math.min(donation.getTotalServings(), donation.getRemainingServings() + count);
        donation.setRemainingServings(restored);
        if (donation.getExpiresAt().isAfter(LocalDateTime.now()) && donation.getStatus() != ListingStatus.CANCELLED) {
            donation.setStatus(restored == donation.getTotalServings() ? ListingStatus.AVAILABLE : ListingStatus.PARTIALLY_CLAIMED);
        }
        donationRepository.save(donation);
    }

    public void checkAndCompleteDonation(FoodDonation donation) {
        if (donation.getRemainingServings() == 0) {
            List<DonationRequest> reqs = requestRepository.findByDonationIdOrderByCreatedAtDesc(donation.getId());
            boolean allDone = reqs.stream()
                    .filter(r -> r.getStatus() != RequestStatus.REJECTED && r.getStatus() != RequestStatus.CANCELLED)
                    .allMatch(r -> r.getStatus() == RequestStatus.DELIVERED || r.getStatus() == RequestStatus.COMPLETED);
            if (allDone && !reqs.isEmpty()) {
                donation.setStatus(ListingStatus.COMPLETED);
                donationRepository.save(donation);
            }
        }
    }
}

