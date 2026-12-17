package com.foodbridge.service;

import com.foodbridge.enums.*;

import com.foodbridge.dto.DashboardDtos.VolunteerLeaderboardEntry;
import com.foodbridge.dto.DeliveryDtos.*;
import com.foodbridge.entity.*;
import com.foodbridge.exception.ApiException;
import com.foodbridge.repository.*;
import com.foodbridge.security.AttemptLimiter;
import com.foodbridge.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
public class DeliveryService {

    private static final int MAX_HANDOVER_ATTEMPTS = 5;
    private static final Duration HANDOVER_WINDOW = Duration.ofMinutes(15);

    private final DeliveryRepository deliveryRepository;
    private final VolunteerAssignmentRepository assignmentRepository;
    private final DonationRequestRepository requestRepository;
    private final VolunteerRepository volunteerRepository;
    private final FoodRequestService requestService;
    private final NotificationService notificationService;
    private final JwtService jwtService;
    private final AttemptLimiter attemptLimiter;
    private final FoodScienceDatasetService datasetService;

    public DeliveryService(
            DeliveryRepository deliveryRepository,
            VolunteerAssignmentRepository assignmentRepository,
            DonationRequestRepository requestRepository,
            VolunteerRepository volunteerRepository,
            FoodRequestService requestService,
            NotificationService notificationService,
            JwtService jwtService,
            AttemptLimiter attemptLimiter,
            FoodScienceDatasetService datasetService
    ) {
        this.deliveryRepository = deliveryRepository;
        this.assignmentRepository = assignmentRepository;
        this.requestRepository = requestRepository;
        this.volunteerRepository = volunteerRepository;
        this.requestService = requestService;
        this.notificationService = notificationService;
        this.jwtService = jwtService;
        this.attemptLimiter = attemptLimiter;
        this.datasetService = datasetService;
    }

    private DeliveryResponse toResponse(Delivery d, boolean includeCode) {
        FoodDonation donation = d.getAssignment().getRequest().getDonation();
        FoodScienceDatasetService.GeoPoint pickup = datasetService.resolveCoordinates(
                donation.getLatitude(), donation.getLongitude(), d.getPickupAddress(), d.getCity());
        FoodScienceDatasetService.GeoPoint dropoff = datasetService.resolveCoordinates(
                null, null, d.getDropoffAddress(), d.getAssignment().getRequest().getDropoffCity());
        return DeliveryResponse.from(d, includeCode, pickup.lat(), pickup.lng(), dropoff.lat(), dropoff.lng());
    }

    public DeliveryResponse getById(Long deliveryId, User actor) {
        Delivery del = deliveryRepository.findByIdWithDetails(deliveryId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Delivery not found"));
        VolunteerAssignment va = del.getAssignment();
        boolean isAdmin = actor.getRole() == Role.ADMIN;
        boolean isAssignedVol = va.getVolunteer() != null && va.getVolunteer().getUser().getId().equals(actor.getId());
        boolean isNgoOwner = va.getRequest().getNgo().getUser().getId().equals(actor.getId());
        boolean isDonorOwner = va.getRequest().getDonation().getDonor().getUser().getId().equals(actor.getId());
        boolean isOpenForVolunteer = actor.getRole() == Role.VOLUNTEER && del.getStatus() == DeliveryStatus.OPEN;

        if (!isAdmin && !isAssignedVol && !isNgoOwner && !isDonorOwner && !isOpenForVolunteer) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You are not authorized to access this delivery record");
        }
        boolean showCode = isAdmin || isNgoOwner || isDonorOwner;
        return toResponse(del, showCode);
    }

    public List<DeliveryResponse> getOpenTasks(String city) {
        return deliveryRepository.findByStatusOrderByCreatedAtDesc(DeliveryStatus.OPEN).stream()
                .filter(d -> city == null || city.isBlank() || (d.getCity() != null && d.getCity().equalsIgnoreCase(city.trim())))
                .map(d -> toResponse(d, false))
                .toList();
    }

    public List<DeliveryResponse> getVolunteerTasks(User user) {
        Volunteer vol = volunteerRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Volunteer profile not found"));
        return deliveryRepository.findByAssignmentVolunteerIdOrderByUpdatedAtDesc(vol.getId()).stream()
                .map(d -> toResponse(d, false))
                .toList();
    }

    public List<DeliveryResponse> getAllTasks() {
        return deliveryRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(d -> toResponse(d, true))
                .toList();
    }

    /**
     * POST /api/assignments: Create or assign a VolunteerAssignment + Delivery for an accepted DonationRequest.
     */
    @Transactional
    public DeliveryResponse createAssignment(CreateAssignmentRequest dto, User actor) {
        if (dto.requestId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "requestId is required");
        }
        DonationRequest req = requestRepository.findById(dto.requestId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Donation request not found"));

        boolean isDonorOwner = req.getDonation().getDonor().getUser().getId().equals(actor.getId());
        if (actor.getRole() != Role.ADMIN && !isDonorOwner) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only administrators or the owning donor can assign a volunteer");
        }

        if (req.getStatus() == RequestStatus.PENDING || req.getStatus() == RequestStatus.REJECTED || req.getStatus() == RequestStatus.CANCELLED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only accepted/approved donation requests can be assigned a volunteer");
        }

        VolunteerAssignment va = assignmentRepository.findByRequestId(req.getId()).orElseGet(() -> {
            VolunteerAssignment created = new VolunteerAssignment();
            created.setRequest(req);
            created.setStatus(AssignmentStatus.OPEN);
            return assignmentRepository.save(created);
        });

        Delivery delivery = deliveryRepository.findByAssignmentId(va.getId()).orElseGet(() -> {
            Delivery d = new Delivery();
            d.setAssignment(va);
            d.setStatus(DeliveryStatus.OPEN);
            d.setPickupAddress(req.getDonation().getPickupAddress());
            d.setDropoffAddress(req.getDropoffAddress());
            d.setCity(req.getDonation().getCity());
            FoodScienceDatasetService.GeoPoint pickupPt = datasetService.resolveCoordinates(
                    req.getDonation().getLatitude(), req.getDonation().getLongitude(),
                    req.getDonation().getPickupAddress(), req.getDonation().getCity());
            FoodScienceDatasetService.GeoPoint dropoffPt = datasetService.resolveCoordinates(
                    null, null, req.getDropoffAddress(), req.getDropoffCity());
            d.setEstimatedDistanceKm(datasetService.haversineKm(pickupPt, dropoffPt));
            d.setQrVerificationToken("FB-REQ-" + req.getId() + "-" + req.getHandoverCode());
            return deliveryRepository.save(d);
        });

        if (dto.notes() != null && !dto.notes().isBlank()) {
            va.setNotes(dto.notes().trim());
        }

        Volunteer vol = resolveVolunteer(dto.volunteerId(), delivery.getCity());
        return assignInternal(delivery, vol, actor);
    }

    @Transactional
    public DeliveryResponse acceptAssignment(Long assignmentOrDeliveryId, User actor) {
        if (actor.getRole() != Role.VOLUNTEER && actor.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only volunteers can accept delivery assignments");
        }
        Volunteer vol = volunteerRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Volunteer profile required"));

        Delivery delivery = deliveryRepository.findByAssignmentId(assignmentOrDeliveryId)
                .or(() -> deliveryRepository.findById(assignmentOrDeliveryId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Delivery assignment not found"));

        if (delivery.getStatus() != DeliveryStatus.OPEN && delivery.getStatus() != DeliveryStatus.ASSIGNED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This assignment cannot be accepted in its current status");
        }
        return assignInternal(delivery, vol, actor);
    }

    @Transactional
    public DeliveryResponse assignVolunteer(Long deliveryId, Long volunteerUserOrProfileId, User actor) {
        Delivery delivery = deliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Delivery not found"));
        if (delivery.getStatus() == DeliveryStatus.DELIVERED || delivery.getStatus() == DeliveryStatus.CANCELLED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot assign a volunteer to a closed delivery");
        }
        Volunteer vol = resolveVolunteer(volunteerUserOrProfileId, delivery.getCity());
        return assignInternal(delivery, vol, actor);
    }

    private Volunteer resolveVolunteer(Long volunteerId, String city) {
        if (volunteerId != null) {
            return volunteerRepository.findById(volunteerId)
                    .or(() -> volunteerRepository.findByUserId(volunteerId))
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Selected volunteer not found"));
        }
        List<Volunteer> available = volunteerRepository.findByUserActiveTrueAndAvailabilityStatus(AvailabilityStatus.AVAILABLE);
        if (available.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "No volunteers are currently marked AVAILABLE");
        }
        return available.stream()
                .filter(v -> v.getUser().getCity() != null && city != null && v.getUser().getCity().equalsIgnoreCase(city))
                .findFirst()
                .orElse(available.get(0));
    }

    private DeliveryResponse assignInternal(Delivery delivery, Volunteer volunteer, User actor) {
        VolunteerAssignment va = delivery.getAssignment();
        va.setVolunteer(volunteer);
        va.setStatus(AssignmentStatus.ACCEPTED);
        if (va.getAssignedAt() == null) va.setAssignedAt(LocalDateTime.now());
        va.setAcceptedAt(LocalDateTime.now());
        assignmentRepository.save(va);

        delivery.setStatus(DeliveryStatus.ASSIGNED);
        Delivery saved = deliveryRepository.save(delivery);

        DonationRequest req = va.getRequest();
        req.setStatus(RequestStatus.VOLUNTEER_ASSIGNED);
        requestRepository.save(req);

        User volUser = volunteer.getUser();
        notificationService.notifyUser(
                volUser,
                "Delivery Assigned (#" + delivery.getId() + ")",
                "You are assigned to deliver " + req.getRequestedServings() + " servings of \""
                        + req.getDonation().getTitle() + "\" to " + req.getNgo().getOrganizationName() + ".",
                "ACTION"
        );
        notificationService.notifyUser(
                req.getDonation().getDonor().getUser(),
                "Volunteer Assigned for Pickup",
                volUser.getFullName() + " will collect \"" + req.getDonation().getTitle()
                        + "\". Share Handover PIN " + req.getHandoverCode() + " or QR code at pickup.",
                "INFO"
        );
        notificationService.notifyUser(
                req.getNgo().getUser(),
                "Volunteer On Board!",
                volUser.getFullName() + " will deliver \"" + req.getDonation().getTitle() + "\" to your center.",
                "INFO"
        );
        notificationService.logActivity(actor, "VOLUNTEER_ASSIGNED",
                "Assigned volunteer " + volUser.getFullName() + " to delivery #" + delivery.getId());

        return toResponse(saved, actor.getRole() != Role.VOLUNTEER);
    }

    @Transactional
    public DeliveryResponse markPickup(Long deliveryId, User actor, UpdateDeliveryStatusRequest dto) {
        UpdateDeliveryStatusRequest pickupReq = new UpdateDeliveryStatusRequest(
                DeliveryStatus.PICKED_UP,
                dto != null ? dto.handoverCode() : null,
                dto != null ? dto.qrToken() : null,
                dto != null ? dto.deliveryNotes() : null
        );
        return updateStatus(deliveryId, actor, pickupReq);
    }

    @Transactional
    public DeliveryResponse confirmDelivery(Long deliveryId, User actor, UpdateDeliveryStatusRequest dto) {
        UpdateDeliveryStatusRequest confirmReq = new UpdateDeliveryStatusRequest(
                DeliveryStatus.DELIVERED,
                dto != null ? dto.handoverCode() : null,
                dto != null ? dto.qrToken() : null,
                dto != null ? dto.deliveryNotes() : null
        );
        return updateStatus(deliveryId, actor, confirmReq);
    }

    @Transactional
    public DeliveryResponse updateStatus(Long deliveryId, User actor, UpdateDeliveryStatusRequest dto) {
        Delivery delivery = deliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Delivery not found"));
        VolunteerAssignment va = delivery.getAssignment();
        DonationRequest req = va.getRequest();

        boolean isAssignedVol = va.getVolunteer() != null && va.getVolunteer().getUser().getId().equals(actor.getId());
        boolean isNgoOwner = req.getNgo().getUser().getId().equals(actor.getId());
        if (!isAssignedVol && !isNgoOwner && actor.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the assigned volunteer, receiving NGO, or admin can update this delivery");
        }

        if (dto.deliveryNotes() != null && !dto.deliveryNotes().isBlank()) {
            delivery.setDeliveryNotes(dto.deliveryNotes().trim());
        }

        DeliveryStatus target = dto.status();
        if (target == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Target delivery status is required");
        }

        String expectedQrToken = delivery.getQrVerificationToken() != null
                ? delivery.getQrVerificationToken()
                : "FB-REQ-" + req.getId() + "-" + req.getHandoverCode();

        switch (target) {
            case EN_ROUTE_PICKUP -> {
                delivery.setStatus(DeliveryStatus.EN_ROUTE_PICKUP);
                notificationService.notifyUser(
                        req.getDonation().getDonor().getUser(),
                        "Volunteer En Route",
                        actor.getFullName() + " is on the way to collect \"" + req.getDonation().getTitle() + "\".",
                        "INFO"
                );
            }
            case PICKED_UP -> {
                validateHandoverVerification(dto, req, expectedQrToken, actor, actor.getRole() != Role.ADMIN);
                delivery.setStatus(DeliveryStatus.PICKED_UP);
                delivery.setPickedUpAt(LocalDateTime.now());
                req.setStatus(RequestStatus.PICKED_UP);
                requestRepository.save(req);

                notificationService.notifyUser(
                        req.getNgo().getUser(),
                        "Food Picked Up & In Transit",
                        actor.getFullName() + " collected " + req.getRequestedServings() + " servings of \""
                                + req.getDonation().getTitle() + "\" and is heading to you.",
                        "INFO"
                );
                notificationService.logActivity(actor, "FOOD_PICKED_UP",
                        "Verified pickup of \"" + req.getDonation().getTitle() + "\" for delivery #" + delivery.getId());
            }
            case DELIVERED -> {
                boolean requireOnDelivery = actor.getRole() != Role.ADMIN
                        && !isNgoOwner
                        && delivery.getStatus() != DeliveryStatus.PICKED_UP;
                validateHandoverVerification(dto, req, expectedQrToken, actor, requireOnDelivery);
                delivery.setStatus(DeliveryStatus.DELIVERED);
                delivery.setDeliveredAt(LocalDateTime.now());
                delivery.setConfirmedAt(LocalDateTime.now());
                if (delivery.getPickedUpAt() == null) delivery.setPickedUpAt(LocalDateTime.now());
                va.setStatus(AssignmentStatus.COMPLETED);
                assignmentRepository.save(va);

                req.setStatus(RequestStatus.DELIVERED);
                requestRepository.save(req);
                requestService.checkAndCompleteDonation(req.getDonation());

                notificationService.notifyUser(
                        req.getDonation().getDonor().getUser(),
                        "Donation Delivered!",
                        "Your " + req.getRequestedServings() + " servings of \"" + req.getDonation().getTitle()
                                + "\" were delivered to " + req.getNgo().getOrganizationName() + ".",
                        "SUCCESS"
                );
                notificationService.notifyUser(
                        req.getNgo().getUser(),
                        "Delivery Confirmed!",
                        actor.getFullName() + " delivered \"" + req.getDonation().getTitle() + "\".",
                        "SUCCESS"
                );
                notificationService.logActivity(actor, "DELIVERY_CONFIRMED",
                        "Delivered " + req.getRequestedServings() + " servings of \"" + req.getDonation().getTitle()
                                + "\" to " + req.getNgo().getOrganizationName());
            }
            case CANCELLED -> {
                delivery.setStatus(DeliveryStatus.OPEN);
                va.setStatus(AssignmentStatus.OPEN);
                va.setVolunteer(null);
                va.setAssignedAt(null);
                va.setAcceptedAt(null);
                assignmentRepository.save(va);
                req.setStatus(RequestStatus.APPROVED);
                requestRepository.save(req);
                notificationService.logActivity(actor, "DELIVERY_RELEASED",
                        "Released delivery #" + delivery.getId() + " back to open pool");
            }
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported delivery status transition");
        }

        Delivery saved = deliveryRepository.save(delivery);
        return toResponse(saved, actor.getRole() != Role.VOLUNTEER);
    }

    private void validateHandoverVerification(
            UpdateDeliveryStatusRequest dto,
            DonationRequest req,
            String expectedQrToken,
            User actor,
            boolean requireCredential
    ) {
        if (actor.getRole() == Role.ADMIN) {
            return;
        }
        boolean hasQr = dto.qrToken() != null && !dto.qrToken().isBlank();
        boolean hasPin = dto.handoverCode() != null && !dto.handoverCode().isBlank();

        if (!requireCredential && !hasQr && !hasPin) {
            return;
        }

        String attemptKey = "handover:" + req.getId();
        attemptLimiter.assertNotBlocked(
                attemptKey,
                MAX_HANDOVER_ATTEMPTS,
                HANDOVER_WINDOW,
                "Too many invalid handover verification attempts. Wait 15 minutes or ask the donor/admin."
        );

        if (requireCredential && !hasQr && !hasPin) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Handover verification is required: enter the 4-digit PIN or scan the handover QR code.");
        }

        if (hasQr) {
            String supplied = dto.qrToken().trim();
            String expectedHmac = jwtService.signQrPayload("REQ:" + req.getId() + ":" + req.getHandoverCode());
            boolean matchesToken = expectedQrToken != null && MessageDigest.isEqual(
                    supplied.toUpperCase().getBytes(StandardCharsets.UTF_8),
                    expectedQrToken.toUpperCase().getBytes(StandardCharsets.UTF_8)
            );
            boolean matchesHmac = MessageDigest.isEqual(
                    supplied.toUpperCase().getBytes(StandardCharsets.UTF_8),
                    expectedHmac.toUpperCase().getBytes(StandardCharsets.UTF_8)
            ) || supplied.toUpperCase().contains("SIG:" + expectedHmac.toUpperCase());
            if (!matchesToken && !matchesHmac) {
                attemptLimiter.recordFailure(attemptKey, HANDOVER_WINDOW);
                throw new ApiException(HttpStatus.BAD_REQUEST, "QR verification code does not match this donation.");
            }
        }
        if (hasPin && req.getHandoverCode() != null) {
            boolean matchesPin = MessageDigest.isEqual(
                    dto.handoverCode().trim().getBytes(StandardCharsets.UTF_8),
                    req.getHandoverCode().getBytes(StandardCharsets.UTF_8)
            );
            if (!matchesPin) {
                attemptLimiter.recordFailure(attemptKey, HANDOVER_WINDOW);
                throw new ApiException(HttpStatus.BAD_REQUEST, "Handover PIN does not match donor's 4-digit PIN.");
            }
        }
        attemptLimiter.reset(attemptKey);
    }

    public List<VolunteerLeaderboardEntry> getLeaderboard() {
        List<Volunteer> volunteers = volunteerRepository.findAllWithUser();
        List<Delivery> delivered = deliveryRepository.findByStatusOrderByCreatedAtDesc(DeliveryStatus.DELIVERED);
        java.util.Map<Long, List<Delivery>> byVol = new java.util.HashMap<>();
        for (Delivery d : delivered) {
            if (d.getAssignment() != null && d.getAssignment().getVolunteer() != null) {
                byVol.computeIfAbsent(d.getAssignment().getVolunteer().getId(), k -> new java.util.ArrayList<>()).add(d);
            }
        }
        return volunteers.stream()
                .map(v -> {
                    List<Delivery> completed = byVol.getOrDefault(v.getId(), List.of());
                    long meals = completed.stream()
                            .mapToLong(d -> d.getAssignment().getRequest().getRequestedServings())
                            .sum();
                    return new VolunteerLeaderboardEntry(
                            v.getUser().getId(),
                            v.getUser().getFullName(),
                            v.getUser().getCity(),
                            v.getAvailabilityStatus().name(),
                            v.getVehicleType(),
                            completed.size(),
                            meals
                    );
                })
                .sorted(Comparator.comparingLong(VolunteerLeaderboardEntry::mealsDelivered).reversed())
                .toList();
    }
}

